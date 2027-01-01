package com.geverna.studio.engine

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager

/** Android's live resource signals. No invented device compatibility or GPU estimates. */
internal object LocalMediaResources {
    data class Snapshot(
        val availableBytes: Long?,
        val totalBytes: Long?,
        val lowMemory: Boolean?,
        val thermalStatus: Int?,
        val storageBytes: Long?,
    ) {
        val refusal get() = LocalMediaPolicy.admission(lowMemory, thermalStatus)
    }

    fun thermalStatus(context: Context): Int? = runCatching {
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus
    }.getOrNull()?.takeIf { it in 0..6 }

    fun read(context: Context): Snapshot {
        val memory = runCatching {
            context.getSystemService(ActivityManager::class.java)?.let { manager ->
                ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
            }
        }.getOrNull()?.takeIf { it.totalMem > 0 }
        val thermal = thermalStatus(context)
        val storage = runCatching { context.filesDir.usableSpace }.getOrNull()?.takeIf { it >= 0 }
        return Snapshot(memory?.availMem, memory?.totalMem, memory?.lowMemory, thermal, storage)
    }

    fun refusalMessage(context: Context, snapshot: Snapshot = read(context)): String? = when (snapshot.refusal) {
        LocalMediaPolicy.Refusal.LOW_MEMORY -> context.getString(R.string.local_media_low_memory)
        LocalMediaPolicy.Refusal.THERMAL -> context.getString(R.string.local_media_thermal)
        null -> null
    }
}
