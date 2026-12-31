package com.geverna.data.backup

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.geverna.data.database.ChatDatabaseV2
import com.geverna.data.security.SecretVault
import com.geverna.data.image.StudioModel
import com.geverna.data.huggingface.HuggingFaceTokenStore
import com.geverna.presentation.StartupRecoveryGate
import com.geverna.util.readBoundedBytes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Logical, versioned export; never copies a database, keystore or a private filesystem path. */
@Singleton
class PortableBackupStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val room: ChatDatabaseV2,
    private val vault: SecretVault
) {
    private val mutex = Mutex()

    suspend fun export(uri: Uri, password: CharArray) = withContext(Dispatchers.IO) {
        mutex.withLock {
            StartupRecoveryGate.await()
            val payload = room.withTransaction {
                val db = room.openHelper.writableDatabase
                val tables = JSONObject()
                var budget = 0L
                for (table in TABLES) {
                    val rows = JSONArray()
                    db.query("SELECT * FROM `$table`").use { cursor ->
                        while (cursor.moveToNext()) {
                            val row = JSONObject()
                            for (i in 0 until cursor.columnCount) {
                                val value: Any = when (cursor.getType(i)) {
                                    Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                                    Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                                    Cursor.FIELD_TYPE_STRING -> cursor.getString(i)
                                    else -> error("Unsupported database field")
                                }
                                row.put(cursor.getColumnName(i), value)
                            }
                            // Files and provider upload references are device-specific. Do not copy paths.
                            if (table == "messages_v2") row.put("attachments", "[]")
                            if (table == "platform_v2" || table == "tool_connections") {
                                val ref = row.optString("secret_ref", "").takeUnless { it == "null" || it.isEmpty() }
                                val oauth = table == "tool_connections" && row.optString("auth_type") == "OAUTH"
                                if (!oauth && ref != null) {
                                    val bytes = vault.read(ref) ?: error("A configured credential is unavailable")
                                    try { row.put("credential", Base64.encodeToString(bytes, Base64.NO_WRAP)) }
                                    finally { bytes.fill(0) }
                                } else if (table == "platform_v2" && !row.isNull("token")) {
                                    val bytes = row.getString("token").encodeToByteArray()
                                    try { row.put("credential", Base64.encodeToString(bytes, Base64.NO_WRAP)) }
                                    finally { bytes.fill(0) }
                                }
                                row.put("secret_ref", JSONObject.NULL)
                                if (table == "platform_v2") row.put("token", JSONObject.NULL)
                            }
                            val encodedRow = row.toString().encodeToByteArray()
                            budget += encodedRow.size.toLong() + 1
                            encodedRow.fill(0)
                            require(budget <= PortableBackupCrypto.MAX_PAYLOAD) { "Backup exceeds size limit" }
                            rows.put(row)
                        }
                    }
                    tables.put(table, rows)
                }
                val fixed = JSONObject()
                for (ref in FIXED_REFS) {
                    val bytes = vault.read(ref) ?: continue
                    try { fixed.put(ref, Base64.encodeToString(bytes, Base64.NO_WRAP)) }
                    finally { bytes.fill(0) }
                }
                JSONObject().put("schema", SCHEMA).put("tables", tables)
                    .put("fixed_credentials", fixed).toString().encodeToByteArray()
            }
            val sealed = try { PortableBackupCrypto.seal(payload, password) } finally { payload.fill(0) }
            try {
                requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(sealed) }
            } finally { sealed.fill(0) }
        }
    }

    /** Import only to an empty destination. All DB inserts are one transaction. */
    suspend fun restore(uri: Uri, password: CharArray) = withContext(Dispatchers.IO) {
        mutex.withLock {
            StartupRecoveryGate.await()
            val encrypted = requireNotNull(context.contentResolver.openInputStream(uri)).use {
                it.readBoundedBytes(PortableBackupCrypto.MAX_FILE)
            }
            val plain = try { PortableBackupCrypto.open(encrypted, password) } finally { encrypted.fill(0) }
            val root = try { JSONObject(plain.decodeToString(throwOnInvalidSequence = true)) } finally { plain.fill(0) }
            require(root.getInt("schema") == SCHEMA)
            val tables = root.getJSONObject("tables")
            require(tables.keys().asSequence().toSet() == TABLES.toSet())
            val fixed = root.getJSONObject("fixed_credentials")
            require(fixed.keys().asSequence().all { it in FIXED_REFS })
            val written = mutableListOf<String>()
            var committed = false
            try {
                // Once mutation begins, finish the transaction or roll back even if UI is destroyed.
                withContext(NonCancellable) {
                    room.withTransaction {
                        val db = room.openHelper.writableDatabase
                        for (table in TABLES) {
                            db.query("SELECT COUNT(*) FROM `$table`").use {
                                check(it.moveToFirst() && it.getLong(0) == 0L) { "Destination is not empty" }
                            }
                        }
                        // Do not replace a Studio or Hugging Face credential already on this device.
                        for (ref in FIXED_REFS) {
                            val existing = vault.read(ref)
                            if (existing != null) {
                                existing.fill(0)
                                error("Destination has existing credentials")
                            }
                        }
                        for (table in TABLES) {
                            val rows = tables.getJSONArray(table)
                            val columns = db.query("SELECT * FROM `$table` LIMIT 0").use { it.columnNames.toList() }
                            val credentialTable = table == "platform_v2" || table == "tool_connections"
                            for (i in 0 until rows.length()) {
                                val row = rows.getJSONObject(i)
                                val keys = row.keys().asSequence().toSet()
                                require(keys - "credential" == columns.toSet() && (credentialTable || "credential" !in keys))
                                if (credentialTable) {
                                    require(row.isNull("secret_ref"))
                                    if (table == "platform_v2") require(row.isNull("token"))
                                    if (table == "tool_connections") {
                                        // Device-local consent is not carried across devices.
                                        row.put("allow_cleartext", 0)
                                        require(row.optString("auth_type") != "OAUTH" || !row.has("credential"))
                                    }
                                    if (row.has("credential")) {
                                        val newRef = "portable_${UUID.randomUUID()}"
                                        restoreCredential(newRef, row.getString("credential"), written)
                                        row.put("secret_ref", newRef)
                                    }
                                }
                                if (table == "messages_v2") row.put("attachments", "[]")
                                if (table == "agent_runs" && row.optString("status") in setOf("QUEUED", "RUNNING")) {
                                    row.put("status", "INTERRUPTED")
                                    row.put("completed_at", System.currentTimeMillis() / 1000)
                                }
                                if (table == "tool_events" && row.optString("status") in setOf("PENDING", "RUNNING")) {
                                    row.put("status", "CANCELED")
                                    row.put("completed_at", System.currentTimeMillis() / 1000)
                                }
                                insert(db, table, columns, row)
                            }
                        }
                        for (ref in FIXED_REFS) {
                            if (fixed.has(ref)) {
                                if (ref == com.geverna.data.memory.MemoryPolicy.NOTES_REF) {
                                    val bytes = Base64.decode(fixed.getString(ref), Base64.NO_WRAP)
                                    try { com.geverna.data.memory.MemoryPolicy.normalize(bytes.decodeToString(throwOnInvalidSequence = true)) }
                                    finally { bytes.fill(0) }
                                }
                                restoreCredential(ref, fixed.getString(ref), written)
                            }
                        }
                    }
                    committed = true
                }
            } finally {
                if (!committed) withContext(NonCancellable) {
                    written.forEach { ref -> runCatching { vault.delete(ref) } }
                }
            }
        }
    }

    private suspend fun restoreCredential(ref: String, encoded: String, written: MutableList<String>) {
        require(encoded.length <= 88_000)
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        try {
            require(bytes.size <= 64 * 1024)
            written += ref
            vault.put(ref, bytes)
            val verified = vault.read(ref) ?: error("Credential could not be restored")
            try { check(verified.contentEquals(bytes)) } finally { verified.fill(0) }
        } finally { bytes.fill(0) }
    }

    private fun insert(db: SupportSQLiteDatabase, table: String, columns: List<String>, row: JSONObject) {
        val values = columns.map { name ->
            when (val value = row.get(name)) {
                JSONObject.NULL -> null
                is String -> value
                is Int -> value
                is Long -> value
                is Double -> value.also { require(it.isFinite()) }
                else -> error("Unsupported backup field")
            }
        }.toTypedArray<Any?>()
        val names = columns.joinToString(",") { "`$it`" }
        val placeholders = columns.joinToString(",") { "?" }
        db.execSQL("INSERT INTO `$table` ($names) VALUES ($placeholders)", values)
    }

    private companion object {
        const val SCHEMA = 1
        val FIXED_REFS = (StudioModel.entries.map { it.secretRef } +
            "image_studio_cloudflare_account" + HuggingFaceTokenStore.SECRET_REF +
            com.geverna.data.memory.MemoryPolicy.NOTES_REF).toSet()
        // Parent tables first; caches, local files, global permissions and pending OAuth are excluded.
        val TABLES = listOf("platform_v2", "tool_connections", "chats_v2", "messages_v2",
            "chat_platform_model_v2", "agent_tool_bindings", "agent_runs", "tool_events", "model_capacities")
    }
}
