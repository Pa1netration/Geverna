package com.geverna.data.localruntime

import com.geverna.data.catalog.CatalogEntry
import com.geverna.data.database.entity.LocalModel
import com.geverna.data.localmodel.ResolvedModelDownload
import com.geverna.data.localmodel.SocVariantResolver

data class LocalModelExecutionTarget(
    val accelerator: String,
    val download: ResolvedModelDownload
)

fun localModelExecutionTargets(
    entry: CatalogEntry,
    preference: String?,
    deviceSocModel: String,
    isNpuAvailable: Boolean
): List<LocalModelExecutionTarget> {
    val order = when (LocalAccelerators.normalize(preference)) {
        LocalAccelerators.AUTO -> listOf(LocalAccelerators.NPU, LocalAccelerators.GPU, LocalAccelerators.CPU)
        LocalAccelerators.NPU -> if (LocalAccelerators.usesNpuUpgradeFallback(preference, deviceSocModel)) {
            listOf(LocalAccelerators.GPU, LocalAccelerators.CPU)
        } else {
            listOf(LocalAccelerators.NPU)
        }
        LocalAccelerators.GPU -> listOf(LocalAccelerators.GPU, LocalAccelerators.CPU)
        else -> listOf(LocalAccelerators.CPU)
    }
    return order.mapNotNull { accelerator ->
        if (entry.supportedAccelerators.none { it.equals(accelerator, ignoreCase = true) }) return@mapNotNull null
        if (accelerator == LocalAccelerators.NPU && !isNpuAvailable) return@mapNotNull null
        SocVariantResolver.resolve(entry, deviceSocModel, accelerator)?.let { LocalModelExecutionTarget(accelerator, it) }
    }
}

fun ResolvedModelDownload.matches(model: LocalModel): Boolean = fileName == model.fileName && commitHash == model.commitHash
