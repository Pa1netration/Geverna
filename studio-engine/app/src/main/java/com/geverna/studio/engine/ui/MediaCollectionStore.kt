package com.geverna.studio.engine.ui

import android.content.Context
import android.util.AtomicFile
import com.geverna.studio.engine.studioNoBackupFilesDir
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException

/** One private, bounded JSON index. The existing ResultsStore is the sole media store. */
internal class MediaCollectionStore(context: Context) {
    private val file = AtomicFile(File(context.studioNoBackupFilesDir, "media-collections-v1.json"))

    fun read(): CollectionCatalog = synchronized(lock) { readLocked() }

    private fun readLocked(): CollectionCatalog {
        val bytes = try {
            file.openRead().use { stream ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= MAX_BYTES)
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } catch (e: FileNotFoundException) {
            if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) throw e
            return CollectionCatalog()
        }
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        require(root.getInt("version") == 1)
        val entries = root.getJSONArray("collections")
        require(entries.length() <= CollectionCatalog.MAX_COLLECTIONS)
        return CollectionCatalog(List(entries.length()) { i ->
            val entry = entries.getJSONObject(i)
            val members = entry.getJSONArray("members")
            require(members.length() <= CollectionCatalog.MAX_MEMBERSHIPS)
            val ids = List(members.length()) { members.getString(it) }
            require(ids.distinct().size == ids.size)
            MediaCollection(entry.getString("id"), entry.getString("name"), ids.toSet())
        })
    }

    /** Reject a stale edit or unreadable file rather than overwriting the user's collections. */
    fun save(expected: CollectionCatalog, updated: CollectionCatalog) = synchronized(lock) {
        check(readLocked() == expected) { "Collections changed; reopen Library." }
        val entries = JSONArray()
        updated.collections.forEach { c ->
            val members = JSONArray()
            c.members.sorted().forEach { members.put(it) }
            entries.put(JSONObject().put("id", c.id).put("name", c.name).put("members", members))
        }
        val bytes = JSONObject().put("version", 1).put("collections", entries).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES)
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
        check(readLocked() == updated) { "Collections could not be verified." }
    }

    private companion object {
        val lock = Any()
        const val MAX_BYTES = 1024 * 1024
    }
}
