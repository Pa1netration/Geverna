package com.geverna.data.localruntime

import com.geverna.data.catalog.CatalogEntry
import com.geverna.data.localmodel.SocVariantResolver

/** Application safety ceiling, not a claim about every model's native capacity. */
const val LOCAL_CONTEXT_CEILING = 32768

fun localContextLimit(accelerator: String, entry: CatalogEntry?, deviceSocModel: String): Int {
    if (entry == null) return LOCAL_CONTEXT_CEILING
    val variantLimit = if (LocalAccelerators.normalize(accelerator) == LocalAccelerators.NPU) {
        SocVariantResolver.resolve(entry, deviceSocModel).contextSize.takeIf { it > 0 }
    } else null
    // The bundled Qwen2.5 artifact explicitly names its 4096-token KV cache.
    val artifactLimit = if (entry.id == "qwen2.5-1.5b-instruct" &&
        entry.downloadUrl.contains("_ekv4096.litertlm")) 4096 else null
    return minOf(LOCAL_CONTEXT_CEILING, variantLimit ?: LOCAL_CONTEXT_CEILING,
        artifactLimit ?: LOCAL_CONTEXT_CEILING,
        entry.contextLimit.takeIf { it > 0 } ?: LOCAL_CONTEXT_CEILING)
}

fun resolvedEngineMaxTokens(
    requestedMaxTokens: Int,
    accelerator: String,
    entry: CatalogEntry?,
    deviceSocModel: String
): Int = requestedMaxTokens.coerceIn(1, localContextLimit(accelerator, entry, deviceSocModel))
