package com.geverna.presentation.ui.setting

import androidx.work.WorkInfo
import com.geverna.R
import com.geverna.data.catalog.CatalogEntry
import com.geverna.data.database.entity.LocalModel
import com.geverna.data.localmodel.DownloadFailureKind
import com.geverna.data.localmodel.DownloadProgress
import com.geverna.data.localmodel.LocalModelStatus
import com.geverna.data.localruntime.localModelExecutionTargets
import com.geverna.data.worker.LocalModelDownloadWorker

data class LocalModelsUiState(
    val items: List<LocalModelListItem> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val totalStorageBytes: Long = 0L,
    val checkingAccessEntryId: String? = null,
    val dialog: LocalModelsDialog = LocalModelsDialog.Hidden,
    val hasHuggingFaceToken: Boolean = false
)

data class LocalModelDownloadUiState(
    val checkingAccessEntryId: String? = null,
    val dialog: LocalModelsDialog = LocalModelsDialog.Hidden
)

data class LocalModelListItem(
    val entry: CatalogEntry,
    val status: LocalModelItemStatus,
    val receivedBytes: Long = 0L,
    val bytesPerSecond: Long = 0L,
    val remainingMs: Long = 0L,
    val diskBytes: Long = 0L,
    val downloadSizeBytes: Long = 0L,
    val errorMessage: String? = null,
    val failureKind: DownloadFailureKind = DownloadFailureKind.GENERIC
)

enum class LocalModelItemStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    READY,
    FAILED
}

sealed class LocalModelsDialog {
    data object Hidden : LocalModelsDialog()
    data class RamWarning(val entry: CatalogEntry) : LocalModelsDialog()
    data class MeteredConfirm(val entry: CatalogEntry) : LocalModelsDialog()
    data class DeleteConfirm(val entry: CatalogEntry) : LocalModelsDialog()
    data class SignIn(val entry: CatalogEntry, val isSessionExpired: Boolean) : LocalModelsDialog()
    data class License(val entry: CatalogEntry, val modelPageUrl: String) : LocalModelsDialog()
    data class OAuthNotConfigured(val isSessionExpired: Boolean = false) : LocalModelsDialog()
    data class EnterAccessToken(val isSessionExpired: Boolean = false) : LocalModelsDialog()
    data object ProbeError : LocalModelsDialog()
    data class DownloadError(
        val message: String? = null,
        val messageRes: Int = R.string.local_model_download_start_failed
    ) : LocalModelsDialog()
    data object SignInFailed : LocalModelsDialog()
}

fun catalogLocalModelItems(
    catalog: List<CatalogEntry>,
    records: List<LocalModel>,
    workInfos: List<WorkInfo>,
    partialBytesById: Map<String, Long> = emptyMap(),
    deviceSocModel: String = "",
    isNpuAvailable: Boolean = false
): List<LocalModelListItem> {
    val workById = workInfos.mapNotNull { info ->
        val id = info.tags.firstNotNullOfOrNull(LocalModelDownloadWorker::catalogEntryIdFromTag)
        id?.let { it to info }
    }.toMap()
    val modelsById = records.associateBy { it.catalogEntryId }
    return catalog.map { entry ->
        toLocalModelListItem(
            entry,
            modelsById[entry.id],
            workById[entry.id],
            diskPartialBytes = partialBytesById[entry.id] ?: 0L,
            downloadSizeBytes = localModelExecutionTargets(entry, "auto", deviceSocModel, isNpuAvailable)
                .firstOrNull()?.download?.sizeInBytes ?: entry.sizeInBytes
        )
    }
}

fun toLocalModelListItem(
    entry: CatalogEntry,
    record: LocalModel?,
    workInfo: WorkInfo?,
    diskPartialBytes: Long = 0L,
    downloadSizeBytes: Long = entry.sizeInBytes
): LocalModelListItem {
    val workReceived = workInfo?.progress?.getLong(LocalModelDownloadWorker.KEY_RECEIVED_BYTES, 0L) ?: 0L
    val receivedBytes = DownloadProgress.receivedBytes(workReceived, diskPartialBytes)
    val bytesPerSecond = workInfo?.progress?.getLong(LocalModelDownloadWorker.KEY_DOWNLOAD_RATE, 0L) ?: 0L
    val remainingMs = workInfo?.progress?.getLong(LocalModelDownloadWorker.KEY_REMAINING_MS, 0L) ?: 0L
    val errorMessage = workInfo?.outputData?.getString(LocalModelDownloadWorker.KEY_ERROR_MESSAGE)
    val failureKind = DownloadFailureKind.fromWorkOutput(
        workInfo?.outputData?.getString(LocalModelDownloadWorker.KEY_FAILURE_KIND)
    )
    val workState = workInfo?.state
    val isWorkActive = workState == WorkInfo.State.RUNNING ||
        workState == WorkInfo.State.ENQUEUED ||
        workState == WorkInfo.State.BLOCKED
    val workTotal = workInfo?.progress?.getLong(LocalModelDownloadWorker.KEY_TOTAL_BYTES, 0L) ?: 0L
    val resolvedDownloadSize = workTotal.takeIf { isWorkActive && it > 0L }
        ?: downloadSizeBytes.takeIf { it > 0L } ?: entry.sizeInBytes
    return when {
        record?.status == LocalModelStatus.DOWNLOADING || isWorkActive -> LocalModelListItem(
            entry = entry,
            status = LocalModelItemStatus.DOWNLOADING,
            receivedBytes = receivedBytes,
            bytesPerSecond = bytesPerSecond,
            remainingMs = remainingMs,
            diskBytes = resolvedDownloadSize,
            downloadSizeBytes = resolvedDownloadSize
        )

        record?.status == LocalModelStatus.READY -> LocalModelListItem(
            entry = entry,
            status = LocalModelItemStatus.READY,
            diskBytes = record.totalBytes,
            downloadSizeBytes = resolvedDownloadSize
        )

        record?.status == LocalModelStatus.FAILED || workState == WorkInfo.State.FAILED -> LocalModelListItem(
            entry = entry,
            status = LocalModelItemStatus.FAILED,
            downloadSizeBytes = resolvedDownloadSize,
            errorMessage = errorMessage,
            failureKind = failureKind
        )

        else -> LocalModelListItem(
            entry = entry,
            status = LocalModelItemStatus.NOT_DOWNLOADED,
            downloadSizeBytes = resolvedDownloadSize
        )
    }
}

fun downloadFailureMessageRes(kind: DownloadFailureKind): Int = when (kind) {
    DownloadFailureKind.SESSION_EXPIRED -> R.string.local_model_session_expired
    DownloadFailureKind.AUTH_REQUIRED -> R.string.local_model_auth_required
    DownloadFailureKind.LICENSE_REQUIRED -> R.string.local_model_license_message
    DownloadFailureKind.GENERIC -> R.string.local_model_failed
}

// Recommendations, not measured benchmarks. Preserve existing catalog IDs and downloads.
fun localModelCategory(id: String): String = when (id) {
    "smollm2-135m-instruct" -> "Lightweight smartphones"
    "smollm3-3b-int4", "qwen3-1.7b", "qwen3-4b-instruct-2507" -> "General & multilingual"
    "smollm2-360m-instruct" -> "Lightweight smartphones"
    "qwen3-0.6b-int4-nothink" -> "Lightweight smartphones"
    "qwen3-0.6b-int4" -> "Coding & reasoning"
    "qwen2-1.5b-instruct" -> "General & multilingual"
    "smollm2-1.7b-instruct" -> "General & multilingual"
    "tinyswallow-1.5b-instruct" -> "General & multilingual"
    "qwen2.5-coder-1.5b-instruct" -> "Coding & reasoning"
    "qwen2.5-coder-3b-instruct" -> "Coding & reasoning"

    "gemma-4-e2b-it", "gemma-4-e4b-it", "qwen3.5-4b-int4" -> "Plugins & sports information"
    "qwen2.5-1.5b-instruct", "deepseek-r1-distill-qwen-1.5b" -> "Coding & reasoning"
    "gemma3-1b-it", "qwen2-0.5b-instruct" -> "Lightweight smartphones"
    "gemma-3n-e2b-it" -> "Multimodal & general"
    else -> "Other models"
}

fun localModelRecommendation(id: String): String = when (id) {
    "smollm2-135m-instruct" -> "Compact text chat; CPU candidate."
    "qwen3-1.7b" -> "Pinned earlier INT8 artifact; CPU validation required."
    "smollm3-3b-int4" -> "Multilingual INT4; CPU validation required."
    "qwen3-4b-instruct-2507" -> "Larger instruct model; experimental CPU candidate."
    "smollm2-360m-instruct" -> "Compact English chat; test on CPU."
    "qwen3-0.6b-int4-nothink" -> "Fixed no-think artifact for short replies; 1280-token cache."
    "qwen3-0.6b-int4" -> "Reasoning variant; may emit thinking text. No native tool support claimed."
    "qwen2-1.5b-instruct" -> "General text and multilingual chat; conservative context."
    "smollm2-1.7b-instruct" -> "General English conversation; conservative context."
    "tinyswallow-1.5b-instruct" -> "Japanese and English text; conservative context."
    "qwen2.5-coder-1.5b-instruct" -> "Pinned older INT4 artifact for coding; CPU validation required."
    "qwen2.5-coder-3b-instruct" -> "Larger code model; high memory requirement, conservative context."

    "qwen3.5-4b-int4" -> "Experimental CPU-only candidate; read-only plugin fallback; Android validation required."
    "gemma-4-e4b-it" -> "Experimental CPU candidate; native tool calling requires Android validation; 12 GB RAM estimate."
    "gemma-4-e2b-it" -> "Native tools; Daash integration passed user testing in v0.14.0."
    "qwen2.5-1.5b-instruct" -> "Compact general model for basic coding and structured text."
    "deepseek-r1-distill-qwen-1.5b" -> "Reasoning and coding exercises; no native tools."
    "gemma3-1b-it" -> "Smallest bundled download; everyday chat."
    "qwen2-0.5b-instruct" -> "Public compact CPU model; direct download and inference passed user testing."
    "gemma-3n-e2b-it" -> "General and image questions; no native tools."
    else -> "Check model capabilities and device requirements."
}
