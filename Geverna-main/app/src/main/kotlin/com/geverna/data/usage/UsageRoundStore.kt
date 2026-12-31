package com.geverna.data.usage

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONArray
import org.json.JSONObject

/** App-private, excluded from Android backup; contains no chat text, URLs or credentials. */
internal object UsageRoundStore {
    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "api_usage_rounds_v1.json"))

    @Synchronized
    fun read(context: Context): List<UsageRound> {
        val bytes = try {
            file(context).openRead().use { input ->
                val buffer = ByteArray(8192)
                val output = java.io.ByteArrayOutputStream()
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= 4 * 1024 * 1024) { "Usage store exceeds size limit" }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } catch (_: FileNotFoundException) {
            return emptyList()
        }
        val array = JSONArray(bytes.toString(Charsets.UTF_8))
        require(array.length() <= USAGE_ROUND_LIMIT)
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            UsageRound(
                item.getLong("time"), item.getString("provider"), item.getString("model"),
                item.getLong("elapsed"), item.nullableLong("first"),
                item.nullableInt("input"), item.nullableInt("output"),
                item.nullableInt("cached"), item.nullableInt("written"), item.nullableInt("reasoning"), item.nullableInt("contextLimit")
            )
        }
    }

    @Synchronized
    fun append(context: Context, round: UsageRound) {
        val array = JSONArray()
        appendUsageRound(read(context), round).forEach { item ->
            array.put(JSONObject().apply {
                put("time", item.timestampMillis)
                put("provider", item.provider)
                put("model", item.model)
                put("elapsed", item.elapsedMillis)
                put("first", item.firstOutputMillis ?: JSONObject.NULL)
                put("input", item.inputTokens ?: JSONObject.NULL)
                put("output", item.outputTokens ?: JSONObject.NULL)
                put("cached", item.cachedTokens ?: JSONObject.NULL)
                put("written", item.cacheWriteTokens ?: JSONObject.NULL)
                put("reasoning", item.reasoningTokens ?: JSONObject.NULL)
                put("contextLimit", item.contextLimit ?: JSONObject.NULL)
            })
        }
        val atomic = file(context)
        val stream = atomic.startWrite()
        try {
            stream.write(array.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (error: Exception) {
            atomic.failWrite(stream)
            throw error
        }
    }

    @Synchronized
    fun clear(context: Context) { file(context).delete() }

    private fun JSONObject.nullableLong(key: String): Long? = if (isNull(key)) null else getLong(key)
    private fun JSONObject.nullableInt(key: String): Int? = if (isNull(key)) null else getInt(key)
}
