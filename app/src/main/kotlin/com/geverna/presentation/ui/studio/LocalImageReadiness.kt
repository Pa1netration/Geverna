package com.geverna.presentation.ui.studio

import com.geverna.presentation.common.AuroraSectionHeading
import com.geverna.presentation.common.AuroraDiagnosticAction
import com.geverna.presentation.common.AuroraReport
import com.geverna.presentation.common.AuroraButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.ensureActive
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import java.io.File
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import org.json.JSONObject
import org.json.JSONArray
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.os.PowerManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.geverna.presentation.common.AuroraPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.util.Locale

internal data class LocalImageDeviceSnapshot(
    val totalRam: Long,
    val availableRam: Long,
    val freeStorage: Long,
    val arm64: Boolean,
    val lowMemory: Boolean,
    val thermalStatus: Int?,
)

private fun readDevice(context: Context): LocalImageDeviceSnapshot {
    val memory = ActivityManager.MemoryInfo()
    val manager = context.getSystemService(ActivityManager::class.java)
    manager.getMemoryInfo(memory)
    return LocalImageDeviceSnapshot(
        totalRam = memory.totalMem,
        availableRam = memory.availMem,
        freeStorage = context.filesDir.usableSpace,
        arm64 = Build.SUPPORTED_ABIS.contains("arm64-v8a"),
        lowMemory = memory.lowMemory,
        thermalStatus = context.getSystemService(PowerManager::class.java)?.currentThermalStatus,
    )
}

private fun loadingResourcesOk(device: LocalImageDeviceSnapshot) = ControlledModelLoading.resourceGuard(
    device.availableRam, device.freeStorage, device.arm64 && android.os.Process.is64Bit(),
    device.lowMemory, device.thermalStatus,
)

private fun gib(bytes: Long) = String.format(Locale.ROOT, "%.2f GiB", bytes / 1073741824.0)

private fun thermalLabel(status: Int?) = when (status) {
    PowerManager.THERMAL_STATUS_NONE -> "None"
    PowerManager.THERMAL_STATUS_LIGHT -> "Light"
    PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
    PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
    PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
    PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
    else -> "Unavailable"
}

private fun classifierRuntimeDeviceInfo(context: Context): String {
    val names = runCatching {
        File(context.applicationInfo.nativeLibraryDir).list()?.toSet().orEmpty()
    }.getOrDefault(emptySet())
    val relevant = listOf("libdjl_tokenizer.so", "libonnxruntime.so", "libonnxruntime4j_jni.so", "libc++_shared.so")
    return buildString {
        appendLine("Android API: ${Build.VERSION.SDK_INT}; ABIs: ${Build.SUPPORTED_ABIS.joinToString()}; 64-bit process: ${android.os.Process.is64Bit()}")
        appendLine("DJL: 0.33.0; ONNX target: ${com.geverna.BuildConfig.ORT_RUNTIME_TARGET}")
        relevant.forEach { appendLine("$it: ${if (it in names) "listed" else "not listed"}") }
        append("Native directory listing is informational; libraries may be loaded directly from APK.")
    }
}

@Composable
internal fun LocalImageReadinessPanel() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var probing by remember { mutableStateOf(false) }
    var ortProbeResult by remember { mutableStateOf("NOT RUN") }
    var sequentialResult by remember { mutableStateOf<SequentialRuntimeDiagnostic.Report?>(null) }
    var sequentialRunning by remember { mutableStateOf(false) }
    val sequentialCancel = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    val diffusionStore = remember(context) { DiffusionPackageStore(File(context.noBackupFilesDir, "local-diffusion-quarantine-v1")) }
    var diffusionStored by remember { mutableStateOf(diffusionStore.hasArchive()) }
    var diffusionStoreStatus by remember { mutableStateOf("") }
    var confirmRemoveDiffusion by remember { mutableStateOf(false) }
    val diffusionPackagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !probing) {
            probing = true
            diffusionStoreStatus = "Importing diffusion package into quarantine…"
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val job = coroutineContext
                        var lastCheck = 0L
                        checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                            diffusionStore.importArchive(input) {
                                job.ensureActive()
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastCheck >= 1000L) {
                                    val d = readDevice(context)
                                    check(!d.lowMemory && d.thermalStatus != null && d.thermalStatus in 0..2)
                                    lastCheck = now
                                }
                            }
                        }
                    }
                    diffusionStoreStatus = "Stored in quarantine: ${result.files} verified components; ${gib(result.payloadBytes)} payload. Fingerprint: ${ModelCompatibilityRegistry.fingerprint(result.entries)}. Not approved for native loading or generation."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { diffusionStoreStatus = "Import stopped: invalid package, storage or resource pressure." }
                finally { diffusionStored = diffusionStore.hasArchive(); probing = false }
            }
        }
    }

    var trainedResult by remember { mutableStateOf("NOT RUN") }
    val modelStore = remember(context) { PinnedSafetyModelStore(File(context.noBackupFilesDir, "local-safety-models-v1")) }
    var installedSafetyModels by remember { mutableStateOf(modelStore.installed()) }
    var hasSafetyPackage by remember { mutableStateOf(modelStore.hasPackage()) }
    var modelStoreStatus by remember { mutableStateOf("") }
    var confirmRemoveSafety by remember { mutableStateOf(false) }
    var installedClassifierReport by remember { mutableStateOf("") }
    val safetyPackagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !probing) {
            probing = true
            modelStoreStatus = "Installing pinned safety model files…"
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val job = coroutineContext
                        val start = SystemClock.elapsedRealtime()
                        checkNotNull(context.contentResolver.openInputStream(uri)).use { stream ->
                            modelStore.install(stream) {
                                job.ensureActive()
                                check(SystemClock.elapsedRealtime() - start < 300_000L)
                                val d = readDevice(context)
                                check(!d.lowMemory && (d.thermalStatus ?: Int.MAX_VALUE) < PowerManager.THERMAL_STATUS_SEVERE)
                            }
                        }
                    }
                    modelStoreStatus = "Installed: all six pinned files matched. Not a safety approval."
                    installedClassifierReport = ""
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { modelStoreStatus = "Install stopped: invalid package, storage or resource guard." }
                finally {
                    installedSafetyModels = modelStore.installed()
                    hasSafetyPackage = modelStore.hasPackage()
                    probing = false
                }
            }
        }
    }
    val trainedPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !probing) {
            probing = true
            trainedResult = "Running trained classifier smoke test"
            scope.launch {
                try {
                    trainedResult = withContext(Dispatchers.IO) {
                        val job = coroutineContext
                        val start = SystemClock.elapsedRealtime()
                        TrainedClassifierProbe.run(context, uri) {
                            job.ensureActive()
                            check(SystemClock.elapsedRealtime() - start < 300_000L)
                            val d = readDevice(context)
                            check(loadingResourcesOk(d) && d.availableRam >= 2L * 1024 * 1024 * 1024 && d.freeStorage >= 256L * 1024 * 1024)
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: LinkageError) { trainedResult = "FAIL: native runtime linkage" }
                catch (_: Exception) { trainedResult = "FAIL: bundle, tensor contract or resource guard. Generation: BLOCKED." }
                finally { probing = false }
            }
        }
    }

    var suiteSteps by remember { mutableStateOf<List<ReadinessStep>>(emptyList()) }
    var suiteRunning by remember { mutableStateOf(false) }
    var suiteCancel by remember { mutableStateOf(false) }
    var suiteCancelled by remember { mutableStateOf(false) }
    var exportText by remember { mutableStateOf("") }
    var exportStatus by remember { mutableStateOf("") }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val data = exportText
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(data.toByteArray(Charsets.UTF_8)) }
                }
                exportStatus = "Report saved"
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { exportStatus = "Report save failed" }
        }
    }
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val data = exportText
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(data.toByteArray(Charsets.UTF_8)) }
                }
                exportStatus = "Report saved"
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { exportStatus = "Report save failed" }
        }
    }
    var candidateIndex by remember { mutableIntStateOf(-1) }
    var candidateAssessment by remember { mutableStateOf<CandidatePackageAssessment.Report?>(null) }
    var packageResult by remember { mutableStateOf<String?>(null) }
    var auditedUri by remember { mutableStateOf<Uri?>(null) }
    var auditedFingerprint by remember { mutableStateOf<String?>(null) }
    var revalidationResult by remember { mutableStateOf<String?>(null) }
    var stageResult by remember { mutableStateOf<String?>(null) }
    var stageJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    var imagePipelineResult by remember { mutableStateOf<SyntheticImageAndroid.Result?>(null) }
    var safetyChecks by remember { mutableStateOf<List<ContentSafetyReadiness.Check>>(emptyList()) }
    var benchmarkResult by remember { mutableStateOf<RuntimeBenchmark.Result?>(null) }
    var benchmarkRunning by remember { mutableStateOf(false) }
    var benchmarkProgress by remember { mutableIntStateOf(0) }
    val benchmarkCancel = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    var packageJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val packagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !probing) {
            probing = true
            val selectedIndex = candidateIndex
            candidateAssessment = null
            packageResult = null
            auditedUri = null
            auditedFingerprint = null
            revalidationResult = null
            packageJob = scope.launch {
                try {
                    val audited = withContext(Dispatchers.IO) {
                        val job = coroutineContext
                        val start = SystemClock.elapsedRealtime()
                        var lastCheck = -1000L
                        val result = context.contentResolver.openInputStream(uri)?.use { input ->
                            ModelPackageAudit.audit(input) {
                                job.ensureActive()
                                val now = SystemClock.elapsedRealtime()
                                check(now - start <= 300_000L) { "Audit time limit exceeded" }
                                if (now - lastCheck >= 1000L) {
                                    val device = readDevice(context)
                                    check(!device.lowMemory && (device.thermalStatus ?: Int.MAX_VALUE) < PowerManager.THERMAL_STATUS_SEVERE) { "Device pressure or thermal status unavailable" }
                                    lastCheck = now
                                }
                            }
                        } ?: error("Cannot open package")
                        val device = readDevice(context)
                        val assessment = ModelCompatibilityRegistry.assess(result, device.availableRam, device.freeStorage,
                            device.arm64 && android.os.Process.is64Bit(), device.lowMemory, device.thermalStatus)
                        val report = "PASS: package entries match declared hashes and sizes. ${result.files} files; ${gib(result.payloadBytes)} payload.\nFree app storage: ${gib(device.freeStorage)}. No files installed.\n" + ModelCompatibilityRegistry.report(assessment)
                        val candidateReport = if (selectedIndex >= 0) CandidatePackageAssessment.assess(selectedIndex, result,
                            device.freeStorage, device.availableRam, assessment.abiOk) else null
                        Triple(assessment.fingerprint, report, candidateReport)
                    }
                    auditedUri = uri
                    auditedFingerprint = audited.first
                    packageResult = audited.second
                    candidateAssessment = audited.third
                } catch (e: kotlinx.coroutines.CancellationException) {
                    packageResult = "Audit cancelled. No model installed."
                    throw e
                } catch (_: Exception) {
                    packageResult = "FAIL: unreadable or invalid package, resource pressure or time limit. No model installed."
                } finally {
                    probing = false
                    packageJob = null
                }
            }
        }
    }
    var probeResult by remember { mutableStateOf<String?>(null) }
    var modelInferenceResult by remember { mutableStateOf<String?>(null) }
    var modelInitResult by remember { mutableStateOf<String?>(null) }
    var tokenizerResult by remember { mutableStateOf<String?>(null) }
    var integrityResult by remember { mutableStateOf<String?>(null) }
    var lifecycleResult by remember { mutableStateOf<String?>(null) }
    var diffusionResult by remember { mutableStateOf<String?>(null) }
    var tensorResult by remember { mutableStateOf<String?>(null) }
    var mnnResult by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf<LocalImageDeviceSnapshot?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        loading = true
        failed = false
        try {
            snapshot = withContext(Dispatchers.IO) { readDevice(context) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            snapshot = null
            failed = true
        } finally {
            loading = false
        }
    }
    var tab by remember { mutableIntStateOf(0) }
    var showDetails by remember { mutableStateOf(false) }
    var unifiedStatus by remember { mutableStateOf("Not run") }
    var unifiedProgress by remember { mutableIntStateOf(0) }
    var unifiedRunning by remember { mutableStateOf(false) }
    var pendingPng by remember { mutableStateOf<ByteArray?>(null) }
    var imageStatus by remember { mutableStateOf("") }
    val pngPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bytes = pendingPng
        pendingPng = null
        if (uri != null && bytes != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }
                imageStatus = "Synthetic PNG saved"
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { imageStatus = "PNG save failed" }
        } else imageStatus = "PNG save cancelled"
    }
    suspend fun runSuite() {
                suiteRunning = true
                suiteCancel = false
                suiteCancelled = false
                suiteSteps = emptyList()
                exportStatus = ""
                    try {
                        val actions: List<() -> String> = listOf(
                            { "PASS: JNI ABI ${NativeProbe.run().also { check(it == "arm64-v8a") }}" },
                            { "PASS: MNN ${MnnProbe.run()}" },
                            { MnnProbe.runTensor() }, { MnnProbe.runDiffusionLinkage() },
                            { MnnProbe.runDiffusionLifecycle() }, { ModelIntegrityProbe.run() },
                            { MnnProbe.runTokenizer(context.cacheDir) }, { ReadinessSuite.auditFixture() },
                            { MnnProbe.runSerializedModelInit() }, { MnnProbe.runSerializedModelInference() },
                        )
                        for ((index, action) in actions.withIndex()) {
                            if (suiteCancel) { suiteCancelled = true; break }
                            val name = ReadinessSuite.names[index]
                            val step = withContext(Dispatchers.IO) {
                                try {
                                    fun safe(d: LocalImageDeviceSnapshot) = d.arm64 && android.os.Process.is64Bit() && !d.lowMemory && d.availableRam >= 1073741824L && (d.thermalStatus ?: Int.MAX_VALUE) < PowerManager.THERMAL_STATUS_SEVERE
                                    val before = readDevice(context)
                                    if (!safe(before)) ReadinessStep(name, "STOPPED", "ABI, RAM or thermal preflight failed")
                                    else {
                                        val heap = Debug.getNativeHeapAllocatedSize()
                                        val start = SystemClock.elapsedRealtimeNanos()
                                        val result = action()
                                        val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                        val delta = Debug.getNativeHeapAllocatedSize() - heap
                                        val after = readDevice(context)
                                        val detail = "$result\nElapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\nNative heap delta: $delta bytes\nAvailable RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\nThermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                                        ReadinessStep(name, if (!safe(after)) "STOPPED" else if (result.startsWith("PASS:")) "PASS" else "FAIL", detail)
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (_: LinkageError) { ReadinessStep(name, "FAIL", "Native library or JNI unavailable") }
                                catch (_: Exception) { ReadinessStep(name, "FAIL", "Probe or resource verification failed") }
                            }
                            suiteSteps = suiteSteps + step
                            if (step.status != "PASS") break
                        }
                        if (suiteCancel && suiteSteps.size < ReadinessSuite.names.size) suiteCancelled = true
                    } finally {
                        suiteRunning = false
                    }
    }

    suspend fun runBenchmark() {
                benchmarkRunning = true
                benchmarkCancel.set(false)
                benchmarkResult = null
                benchmarkProgress = 0
                    try {
                        benchmarkResult = withContext(Dispatchers.IO) {
                            val job = coroutineContext
                            RuntimeBenchmark.run(
                                sample = {
                                    val d = readDevice(context)
                                    RuntimeBenchmark.Sample(Debug.getNativeHeapAllocatedSize(), d.availableRam, d.thermalStatus, loadingResourcesOk(d))
                                },
                                clock = { SystemClock.elapsedRealtimeNanos() },
                                cancelled = { benchmarkCancel.get() },
                                checkpoint = { job.ensureActive() },
                                action = { MnnProbe.runSerializedModelInference() },
                                progress = { n -> benchmarkProgress = n },
                            )
                        }
                    } finally {
                        benchmarkRunning = false
                    }
    }

    suspend fun runPipeline() {
                imagePipelineResult = null
                imageStatus = ""
                imagePipelineResult = withContext(Dispatchers.IO) {
                    SyntheticImageAndroid.run { loadingResourcesOk(readDevice(context)) }
                }
    }
    AuroraPanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("GEVERNA AURORA · LOCAL PREVIEW", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            Text("Local Image Studio", style = MaterialTheme.typography.headlineMedium)
            Text("Local model storage, runtime diagnostics and test image tools")
            Text("Offline generation is not available in this build. The ARM64 MNN build includes a reviewed-model initialization adapter. Unreviewed packages can be stored in quarantine but cannot be loaded. The fixed lifecycle probe still loads no model. Content safety is not validated.", style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Overview", "Models", "Diagnostics").forEachIndexed { index, label ->
                    FilterChip(selected = tab == index, onClick = { tab = index }, label = { Text(label) }, enabled = !probing)
                }
            }
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
                Text("Production generation: BLOCKED", modifier = Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.titleSmall)
            }
            if (tab == 0) {
                Text("Runtime: ${suiteSteps.count { it.status == "PASS" }}/10 · Benchmark: $benchmarkProgress/10")
                Text("Safety policy: ${safetyChecks.count { it.passed }}/16 · Image pipeline: ${imagePipelineResult?.checks?.count { it.passed } ?: 0}/25")
                Text("Current session only. Synthetic checks do not establish image generation eligibility.", style = MaterialTheme.typography.bodySmall)
                snapshot?.let { Text("RAM ${gib(it.availableRam)} · Storage ${gib(it.freeStorage)} · Thermal ${thermalLabel(it.thermalStatus)}") }
                AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                    probing = true
                    unifiedRunning = true
                    unifiedProgress = 0
                    unifiedStatus = "Running runtime diagnostics"
                    suiteSteps = emptyList()
                    benchmarkResult = null
                    benchmarkProgress = 0
                    safetyChecks = emptyList()
                    imagePipelineResult = null
                    scope.launch {
                        try {
                            runSuite()
                            if (suiteCancelled || suiteSteps.size != 10 || suiteSteps.any { it.status != "PASS" }) {
                                unifiedStatus = "Stopped at runtime diagnostics"; return@launch
                            }
                            unifiedProgress = 1
                            unifiedStatus = "Running benchmark"
                            runBenchmark()
                            if (benchmarkResult?.status != "Completed — synthetic CPU benchmark") {
                                unifiedStatus = "Stopped at benchmark"; return@launch
                            }
                            unifiedProgress = 2
                            safetyChecks = ContentSafetyReadiness.selfTests()
                            if (safetyChecks.size != 16 || safetyChecks.any { !it.passed }) {
                                unifiedStatus = "Stopped at safety policy"; return@launch
                            }
                            unifiedProgress = 3
                            unifiedStatus = "Running image pipeline"
                            runPipeline()
                            if (imagePipelineResult?.passed != true) {
                                unifiedStatus = "Stopped at image pipeline"; return@launch
                            }
                            unifiedProgress = 4
                            unifiedStatus = "Completed — synthetic diagnostics only"
                        } catch (e: kotlinx.coroutines.CancellationException) { unifiedStatus = "Cancelled"; throw e }
                        catch (_: Exception) { unifiedStatus = "Diagnostics failed" }
                        finally { unifiedRunning = false; probing = false }
                    }
                }) { Text("Run all diagnostics") }
                Text("Last unified run: $unifiedStatus ($unifiedProgress/4 modules)")
                LinearProgressIndicator(progress = { unifiedProgress / 4f }, modifier = Modifier.fillMaxWidth())
                if (unifiedRunning && suiteRunning) AuroraDiagnosticAction(onClick = { suiteCancel = true }) { Text("Cancel remaining tests") }
                if (unifiedRunning && benchmarkRunning) AuroraDiagnosticAction(onClick = { benchmarkCancel.set(true) }) { Text("Cancel remaining benchmark runs") }
                if (!probing) {
                    val summary = "Geverna 1.6.3-F — current session diagnostics\n$unifiedStatus\n" +
                        ReadinessSuite.report(suiteSteps, suiteCancelled) + "\n" +
                        (benchmarkResult?.let { RuntimeBenchmark.report(it) } ?: "Benchmark: Not tested") + "\n" +
                        (if (safetyChecks.isEmpty()) "Safety policy: Not tested" else ContentSafetyReadiness.report(safetyChecks)) + "\n" +
                        (imagePipelineResult?.report() ?: "Image pipeline: Not tested") + "\nGeneration disabled."
                    AuroraDiagnosticAction(onClick = { context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Unified diagnostics", summary)) }) { Text("Copy unified report") }
                    AuroraDiagnosticAction(onClick = { exportText = summary; exportPicker.launch("geverna-unified-diagnostics.txt") }) { Text("Save unified TXT") }
                    AuroraDiagnosticAction(onClick = {
                        exportText = JSONObject().put("phase", "1.6.3-F").put("syntheticOnly", true)
                            .put("lastUnifiedStatus", unifiedStatus).put("lastUnifiedModulesCompleted", unifiedProgress)
                            .put("runtimePassed", suiteSteps.count { it.status == "PASS" })
                            .put("benchmarkIterations", benchmarkResult?.runs?.size ?: 0)
                            .put("safetyPassed", safetyChecks.count { it.passed })
                            .put("imagePipelinePassed", imagePipelineResult?.checks?.count { it.passed } ?: 0)
                            .put("report", summary).put("generationEnabled", false)
                            .put("externalModelValidated", false).put("contentSafetyValidated", false).toString(2)
                        jsonPicker.launch("geverna-unified-diagnostics.json")
                    }) { Text("Save unified JSON") }
                }
            }
            if (tab == 2) {
            HorizontalDivider()
            AuroraSectionHeading("Integrated runtime readiness")
            Text(if (suiteCancelled) "Cancelled" else ReadinessSuite.classification(suiteSteps))
            Text("Passed: ${suiteSteps.count { it.status == "PASS" }}/${ReadinessSuite.names.size}")
            LinearProgressIndicator(progress = { suiteSteps.size.toFloat() / ReadinessSuite.names.size }, modifier = Modifier.fillMaxWidth())
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                scope.launch { try { runSuite() } finally { probing = false } }
            }) { Text("Run all self-tests") }
            if (suiteRunning) AuroraDiagnosticAction(onClick = { suiteCancel = true }, enabled = !suiteCancel) { Text("Cancel remaining tests") }
            ReadinessSuite.names.forEach { name ->
                val step = suiteSteps.firstOrNull { it.name == name }
                Text("${step?.status ?: "Not tested"}: $name")
                step?.let { Text(it.detail, style = MaterialTheme.typography.bodySmall) }
            }
            if (suiteSteps.isNotEmpty() && !suiteRunning) {
                AuroraDiagnosticAction(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Runtime diagnostics", ReadinessSuite.report(suiteSteps, suiteCancelled)))
                }) { Text("Copy diagnostic report") }
                AuroraDiagnosticAction(onClick = {
                    exportText = ReadinessSuite.report(suiteSteps, suiteCancelled)
                    exportPicker.launch("geverna-readiness.txt")
                }) { Text("Save TXT report") }
                AuroraDiagnosticAction(onClick = {
                    val steps = JSONArray()
                    suiteSteps.forEach { steps.put(JSONObject().put("name", it.name).put("status", it.status).put("detail", it.detail)) }
                    exportText = JSONObject().put("phase", "C3.4.4").put("status", if (suiteCancelled) "Cancelled" else ReadinessSuite.classification(suiteSteps)).put("tests", steps).put("generationEnabled", false).put("externalModelValidated", false).put("contentSafetyValidated", false).toString(2)
                    jsonPicker.launch("geverna-readiness.json")
                }) { Text("Save JSON report") }
                if (exportStatus.isNotEmpty()) Text(exportStatus)
            }
            HorizontalDivider()
            AuroraSectionHeading("Safety receipt contract (LI.5)")
            Text("Synthetic checks only. Receipt matching is not classifier authentication or content safety validation.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                exportText = InferenceSafetyContract.report()
                exportPicker.launch("geverna-safety-contract.txt")
            }) { Text("Run contract checks and save TXT") }
            Text("Basic runtime readiness does not establish image generation eligibility. External model and content safety remain unvalidated.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            AuroraSectionHeading("Runtime profiler (experimental)")
            Text("Runs ten bounded fixed arithmetic probes. First observed run is not a guaranteed cold start. Subsequent runs recreate the CPU session. No image inference.", style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                scope.launch { try { runBenchmark() } finally { probing = false } }
            }) { Text("Run runtime benchmark") }
            LinearProgressIndicator(progress = { benchmarkProgress.toFloat() / RuntimeBenchmark.RUNS }, modifier = Modifier.fillMaxWidth())
            Text("Completed: $benchmarkProgress/${RuntimeBenchmark.RUNS}")
            if (benchmarkRunning) AuroraDiagnosticAction(onClick = { benchmarkCancel.set(true) }) { Text("Cancel remaining benchmark runs") }
            benchmarkResult?.let { r ->
                Text(r.status)
                Text("First observed run: ${RuntimeBenchmark.ms(r.firstMs)}")
                r.warm?.let { w ->
                    Text("Subsequent runs: mean ${RuntimeBenchmark.ms(w.mean)} · median ${RuntimeBenchmark.ms(w.median)}")
                    Text("Min ${RuntimeBenchmark.ms(w.min)} · max ${RuntimeBenchmark.ms(w.max)} · P95 ${RuntimeBenchmark.ms(w.p95)}")
                }
                Text("Sampled native heap maximum: ${r.sampledPeakHeap ?: "Unavailable"} bytes (not true peak)")
                Text("Native heap delta: ${r.heapDelta ?: "Unavailable"} bytes")
                Text("Minimum sampled RAM: ${r.minAvailableRam?.let { gib(it) } ?: "Unavailable"}")
                val maxMs = r.runs.maxOfOrNull { it.elapsedMs } ?: 0.0
                r.runs.forEachIndexed { i, v ->
                    Text("Run ${i+1}: ${RuntimeBenchmark.ms(v.elapsedMs)} · thermal ${thermalLabel(v.before.thermal)} → ${thermalLabel(v.after.thermal)}", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { if (maxMs > 0) (v.elapsedMs / maxMs).toFloat() else 0f }, modifier = Modifier.fillMaxWidth())
                }
                Text("ARM64 CPU: synthetic probe only. GPU / NPU: Not tested.")
                AuroraDiagnosticAction(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Runtime benchmark", RuntimeBenchmark.report(r)))
                }) { Text("Copy benchmark report") }
                AuroraDiagnosticAction(onClick = {
                    exportText = RuntimeBenchmark.report(r)
                    exportPicker.launch("geverna-benchmark.txt")
                }) { Text("Save benchmark TXT") }
                AuroraDiagnosticAction(onClick = {
                    fun sampleJson(v: RuntimeBenchmark.Sample) = JSONObject().put("nativeHeapBytes", v.heap).put("availableRamBytes", v.ram).put("thermalStatus", v.thermal ?: JSONObject.NULL).put("resourceGuardPassed", v.safe)
                    val runs = JSONArray()
                    r.runs.forEach { v -> runs.put(JSONObject().put("elapsedMs", v.elapsedMs).put("before", sampleJson(v.before)).put("after", sampleJson(v.after))) }
                    val samples = JSONArray()
                    r.samples.forEach { samples.put(sampleJson(it)) }
                    val warm = r.warm?.let { JSONObject().put("meanMs", it.mean).put("medianMs", it.median).put("minMs", it.min).put("maxMs", it.max).put("p95Ms", it.p95) }
                    exportText = JSONObject().put("phase", "1.6.3-C").put("status", r.status).put("runs", runs).put("samples", samples).put("firstObservedMs", r.firstMs ?: JSONObject.NULL).put("subsequentRuns", warm ?: JSONObject.NULL).put("sampledNativeHeapMaximumBytes", r.sampledPeakHeap ?: JSONObject.NULL).put("nativeHeapDeltaBytes", r.heapDelta ?: JSONObject.NULL).put("minimumAvailableRamBytes", r.minAvailableRam ?: JSONObject.NULL).put("sampling", "iteration boundaries only; not true peak").put("generationEnabled", false).put("externalModelValidated", false).put("contentSafetyValidated", false).toString(2)
                    jsonPicker.launch("geverna-benchmark.json")
                }) { Text("Save benchmark JSON") }
                if (exportStatus.isNotEmpty()) Text(exportStatus)
            }
            HorizontalDivider()
            AuroraSectionHeading("Sequential runtime diagnostics (LI.6)")
            Text("Four fixed CPU probes in order: MNN, ONNX, MNN, ONNX. Resource checks at each boundary. Not a diffusion benchmark.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                sequentialRunning = true
                sequentialCancel.set(false)
                sequentialResult = null
                scope.launch {
                    try {
                        sequentialResult = withContext(Dispatchers.IO) {
                            val job = coroutineContext
                            SequentialRuntimeDiagnostic.run(
                                sample = {
                                    val d = readDevice(context)
                                    SequentialRuntimeDiagnostic.Sample(d.availableRam, Debug.getNativeHeapAllocatedSize(), d.thermalStatus, loadingResourcesOk(d))
                                },
                                clock = { SystemClock.elapsedRealtimeNanos() },
                                cancelled = { sequentialCancel.get() },
                                checkpoint = { job.ensureActive() },
                                mnn = { MnnProbe.runSerializedModelInference() },
                                ort = { OfflineOrtProbe.run(context) },
                            )
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { sequentialResult = SequentialRuntimeDiagnostic.Report("FAIL", emptyList()) }
                    finally { sequentialRunning = false; probing = false }
                }
            }) { Text("Run sequential runtime diagnostics") }
            if (sequentialRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                AuroraDiagnosticAction(onClick = { sequentialCancel.set(true) }) { Text("Cancel remaining runtime probes") }
            }
            sequentialResult?.let { report ->
                Text(report.text(), style = MaterialTheme.typography.bodySmall)
                AuroraDiagnosticAction(enabled = !probing, onClick = {
                    exportText = report.text()
                    exportPicker.launch("geverna-li6-sequential-runtime.txt")
                }) { Text("Save sequential runtime TXT") }
            }
            HorizontalDivider()
            AuroraSectionHeading("Trained classifier Android smoke (LI.6.1)")
            Text("Select the CI benign bundle. Actual ONNX models, two pretokenized text fixtures and one neutral RGB fixture. No user prompt or safety verdict; generation remains blocked.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                trainedPicker.launch(arrayOf("application/zip", "application/octet-stream"))
            }) { Text("Select bundle and run trained models") }
            AuroraReport(trainedResult)
            AuroraDiagnosticAction(enabled = !probing && trainedResult != "NOT RUN", onClick = {
                exportText = trainedResult
                exportPicker.launch("geverna-li61-android-smoke.txt")
            }) { Text("Save trained classifier report") }
            HorizontalDivider()
            AuroraSectionHeading("Classifier evaluation evidence (LI.5.8)")
            Text("Developer-only signed aggregate evaluation reports: Malay and English text, image output, model and dataset fingerprints. No raw test content is imported.")
            Text("Independent evaluation: Pending. Actual classifier inference: NOT RUN. Content safety: Not validated. Generation: BLOCKED.", style = MaterialTheme.typography.bodySmall)
            Text("Tool: scripts/tests/validate_classifier_evidence.py. Reports cannot authorize generation.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            AuroraSectionHeading("Offline safety runtime (LI.5.7)")
            Text("ONNX Runtime target ${com.geverna.BuildConfig.ORT_RUNTIME_TARGET}: fixed arithmetic graph only; no classifier or external model is loaded.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                ortProbeResult = "Running"
                scope.launch {
                    try {
                        ortProbeResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!loadingResourcesOk(before)) "Skipped: resource guard not met"
                            else OfflineOrtProbe.run(context)
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: LinkageError) { ortProbeResult = "FAIL: native runtime linkage" }
                    catch (_: Exception) { ortProbeResult = "FAIL: ONNX diagnostic" }
                    finally { probing = false }
                }
            }) { Text("Run fixed ONNX CPU test") }
            AuroraReport(ortProbeResult)
            Text("Input and output safety classifiers: UNAVAILABLE. Production generation remains blocked.")
            HorizontalDivider()
            AuroraSectionHeading("Native APK ABI audit (LI.5.6)")
            Text("Developer-only static ELF inspection of an APK: architecture, SHA-256, SONAME, dependencies and selected JNI/MNN exports.")
            Text("Run scripts/tests/audit_native_apk.py in Termux. Reports are not imported as approval evidence.", style = MaterialTheme.typography.bodySmall)
            Text("Native loading, runtime compatibility and content safety remain unverified. Production generation remains blocked.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            AuroraSectionHeading("External backend review (LI.5.5)")
            Text("Read-only architecture and license review. The reference backend is not bundled or executed.")
            Text("Geverna MNN 3.6.1 retained. Reference MNN 3.2.1: native compatibility not validated.", style = MaterialTheme.typography.bodySmall)
            Text("Independent distribution rights and mandatory input/output safety validation required. Production generation remains blocked.", style = MaterialTheme.typography.bodySmall)
            Text("Developer metadata audit: scripts/tests/audit_backend_metadata.py", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            AuroraSectionHeading("Signed runtime evidence (LI.5.4)")
            Text("Developer-only offline signature and artifact digest verification is available in the source tree. No model is loaded by this check.")
            Text("Independent review key and signed evidence required. Runtime initialization: NOT RUN. Content safety: Not validated.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            AuroraSectionHeading("Safety integration status (LI.5.3)")
            Text("Optional developer remote moderation probe is available in the source tree. It uses fixed benign text and a synthetic PNG only. No network request is made from this panel.")
            Text("Offline input classifier: Unavailable · Offline output classifier: Unavailable")
            Text("Remote diagnostic results do not authorize generation. Content safety remains not validated.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            AuroraSectionHeading("Classifier compatibility research (LI.5.2)")
            Text("Weight estimates only; not measured runtime memory or approved models. Refresh device snapshot in Models to update RAM.")
            Text(ClassifierCompatibility.report(snapshot?.availableRam), style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(onClick = {
                exportText = ClassifierCompatibility.report(snapshot?.availableRam)
                exportPicker.launch("geverna-classifier-compatibility.txt")
            }) { Text("Save classifier compatibility TXT") }
            HorizontalDivider()
            AuroraSectionHeading("Safety provider assessment (LI.3)")
            Text("Research only. No classifier installed or approved. Text structure is not content safety.")
            SafetyProviderResearch.candidates.forEach { provider ->
                Text(provider.name + " — " + provider.role)
                Text(provider.limitation, style = MaterialTheme.typography.bodySmall)
                Text("Provenance / license / integrity: Unverified")
            }
            Text("Reviewed providers: 0 · Input and output verdicts: UNAVAILABLE")
            var safetySample by remember { mutableStateOf("") }
            OutlinedTextField(value = safetySample, onValueChange = { safetySample = it.take(4097) },
                label = { Text("Benign diagnostic text") }, modifier = Modifier.fillMaxWidth(), enabled = !probing && !loading)
            Text(SafetyProviderResearch.assessment(safetySample))
            AuroraDiagnosticAction(onClick = { safetySample = "" }) { Text("Clear diagnostic text") }
            AuroraDiagnosticAction(onClick = {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Safety provider research", SafetyProviderResearch.report()))
            }) { Text("Copy provider report") }
            AuroraDiagnosticAction(onClick = {
                exportText = SafetyProviderResearch.report()
                exportPicker.launch("geverna-safety-provider.txt")
            }) { Text("Save provider TXT") }
            AuroraDiagnosticAction(onClick = {
                val providers = JSONArray()
                SafetyProviderResearch.candidates.forEach { provider ->
                    providers.put(JSONObject().put("name", provider.name).put("role", provider.role).put("limitation", provider.limitation)
                        .put("provenanceVerified", false).put("licenseVerified", false).put("integrityVerified", false).put("runtimeVerified", false))
                }
                exportText = JSONObject().put("phase", "1.7.0-LI.3").put("researchOnly", true).put("providers", providers)
                    .put("reviewedProviders", 0).put("inputVerdict", "UNAVAILABLE").put("outputVerdict", "UNAVAILABLE")
                    .put("generationEnabled", false).put("contentSafetyValidated", false).toString(2)
                jsonPicker.launch("geverna-safety-provider.json")
            }) { Text("Save provider JSON") }
            HorizontalDivider()
            AuroraSectionHeading("Content safety readiness (experimental)")
            Text("Synthetic policy checks only. No real content classifier is installed. Input and output safety remain unverified.")
            Text("Generation eligibility: BLOCKED")
            ContentSafetyReadiness.productionAssessment().reasons.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                safetyChecks = ContentSafetyReadiness.selfTests()
            }) { Text("Run safety policy self-tests") }
            if (safetyChecks.isNotEmpty()) {
                Text("Synthetic policy checks: ${safetyChecks.count { it.passed }}/${safetyChecks.size}")
                safetyChecks.forEach { Text("${if (it.passed) "PASS" else "FAIL"}: ${it.name}", style = MaterialTheme.typography.bodySmall) }
                AuroraDiagnosticAction(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Safety diagnostics", ContentSafetyReadiness.report(safetyChecks)))
                }) { Text("Copy safety report") }
                AuroraDiagnosticAction(onClick = {
                    exportText = ContentSafetyReadiness.report(safetyChecks)
                    exportPicker.launch("geverna-safety.txt")
                }) { Text("Save safety TXT") }
                AuroraDiagnosticAction(onClick = {
                    val steps = JSONArray()
                    safetyChecks.forEach { steps.put(JSONObject().put("name", it.name).put("status", if (it.passed) "PASS" else "FAIL")) }
                    val reasons = JSONArray()
                    ContentSafetyReadiness.productionAssessment().reasons.forEach { reasons.put(it) }
                    exportText = JSONObject().put("phase", "1.6.3-D").put("syntheticOnly", true).put("tests", steps).put("productionBlockReasons", reasons).put("generationEnabled", false).put("externalModelValidated", false).put("contentSafetyValidated", false).toString(2)
                    jsonPicker.launch("geverna-safety.json")
                }) { Text("Save safety JSON") }
                if (exportStatus.isNotEmpty()) Text(exportStatus)
            }
            }
            if (tab == 0 || tab == 2) {
            HorizontalDivider()
            AuroraSectionHeading("Controlled image pipeline (experimental)")
            Text("Fixed 64 × 64 RGB fixture only. Preview and export are limited to this verified synthetic image. No model or prompts.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                scope.launch { try { runPipeline() } finally { probing = false } }
            }) { Text("Run image pipeline self-test") }
            imagePipelineResult?.let { r ->
                Text(if (r.passed) "PASS: synthetic image pipeline" else "FAIL: synthetic image pipeline")
                Text("Checks: ${r.checks.count { it.passed }}/${r.checks.size}")
                if (tab == 2) r.checks.forEach { Text("${if (it.passed) "PASS" else "FAIL"}: ${it.name}", style = MaterialTheme.typography.bodySmall) }
                Text("PNG bytes: ${r.pngBytes} · elapsed: ${RuntimeBenchmark.ms(r.elapsedMs)}")
                Text("SHA-256: ${r.sha256 ?: "Unavailable"}", style = MaterialTheme.typography.bodySmall)
                val png = remember(r) { r.verifiedPng() }
                val preview = remember(png) { png?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
                if (png != null && preview != null) {
                    Text("Synthetic test image — not AI-generated")
                    Image(bitmap = preview, contentDescription = "Fixed synthetic RGB test pattern", modifier = Modifier.size(192.dp), filterQuality = FilterQuality.None)
                    AuroraDiagnosticAction(enabled = !probing && pendingPng == null, onClick = {
                        pendingPng = png.copyOf()
                        pngPicker.launch("geverna-synthetic-test.png")
                    }) { Text("Save test PNG") }
                    AuroraDiagnosticAction(enabled = !probing, onClick = {
                        probing = true
                        scope.launch {
                            try {
                                val file = withContext(Dispatchers.IO) {
                                    val dir = File(context.cacheDir, "synthetic_image_exports")
                                    check(dir.isDirectory || dir.mkdirs())
                                    File(dir, "geverna-synthetic-test.png").apply {
                                        // Publish complete bytes only; preserve a previous valid share on failure.
                                        val atomic = android.util.AtomicFile(this)
                                        val stream = atomic.startWrite()
                                        try {
                                            stream.write(png)
                                            atomic.finishWrite(stream)
                                        } catch (failure: Throwable) {
                                            atomic.failWrite(stream)
                                            throw failure
                                        }
                                        check(readBytes().contentEquals(png))
                                    }
                                }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    clipData = ClipData.newRawUri("Synthetic test PNG", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share synthetic test PNG").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                imageStatus = "Share chooser opened"
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (_: Exception) { imageStatus = "PNG share failed" }
                            finally { probing = false }
                        }
                    }) { Text("Share test PNG") }
                }
                if (imageStatus.isNotEmpty()) Text(imageStatus)

                AuroraDiagnosticAction(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Synthetic image pipeline", r.report()))
                }) { Text("Copy image pipeline report") }
                AuroraDiagnosticAction(onClick = {
                    exportText = r.report()
                    exportPicker.launch("geverna-image-pipeline.txt")
                }) { Text("Save image pipeline TXT") }
                AuroraDiagnosticAction(onClick = {
                    val steps = JSONArray()
                    r.checks.forEach { steps.put(JSONObject().put("name", it.name).put("status", if (it.passed) "PASS" else "FAIL")) }
                    exportText = JSONObject().put("phase", "1.6.3-E").put("syntheticOnly", true).put("passed", r.passed).put("tests", steps).put("width", 64).put("height", 64).put("pngBytes", r.pngBytes).put("sha256", r.sha256 ?: JSONObject.NULL).put("elapsedMs", r.elapsedMs).put("generationEnabled", false).put("externalModelValidated", false).put("contentSafetyValidated", false).toString(2)
                    jsonPicker.launch("geverna-image-pipeline.json")
                }) { Text("Save image pipeline JSON") }
            }
            Text("Production generation: BLOCKED. Synthetic results are not content safety evidence.")
            }
            if (tab == 1) {
            HorizontalDivider()
            AuroraSectionHeading("Local safety models")
            Text("Content Safety Guard Small and Image Safety Classifier XS. Includes the pinned Android tokenizer files. Stored privately; no cloud inference.")
            Text(if (installedSafetyModels) "Installed (size check); hashes are verified again before use."
                else if (hasSafetyPackage) "Incomplete package. Remove before reinstalling."
                else "Not installed. Import the LI.6.2 safety package.")
            Text("Model files: ${PinnedSafetyModelStore.requiredBytes / 1_000_000.0} MB. Generation remains blocked pending actual safety validation.", style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(enabled = !probing && !hasSafetyPackage, onClick = {
                safetyPackagePicker.launch(arrayOf("application/zip", "application/octet-stream"))
            }) { Text("Install safety models") }
            AuroraDiagnosticAction(enabled = !probing && hasSafetyPackage, onClick = { confirmRemoveSafety = true }) {
                Text("Remove installed safety models")
            }
            if (confirmRemoveSafety) {
                AlertDialog(onDismissRequest = { confirmRemoveSafety = false },
                    title = { Text("Remove safety models?") },
                    text = { Text("Only the privately installed classifier package is removed. Chat history and other models are unchanged.") },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmRemoveSafety = false
                            probing = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { modelStore.remove() }
                                    modelStoreStatus = "Safety models removed."
                                    installedClassifierReport = ""
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (_: Exception) { modelStoreStatus = "Removal failed." }
                                finally {
                                    installedSafetyModels = modelStore.installed()
                                    hasSafetyPackage = modelStore.hasPackage()
                                    probing = false
                                }
                            }
                        }) { Text("Remove") }
                    }, dismissButton = { TextButton(onClick = { confirmRemoveSafety = false }) { Text("Cancel") } })
            }
            AuroraDiagnosticAction(enabled = !probing && installedSafetyModels && !loading, onClick = {
                probing = true
                installedClassifierReport = "Running local tokenizer and classifiers…"
                val trace = ClassifierRuntimeTrace()
                scope.launch {
                    try {
                        installedClassifierReport = withContext(Dispatchers.IO) {
                            val job = coroutineContext
                            val start = SystemClock.elapsedRealtime()
                            TrainedClassifierProbe.runInstalled(modelStore, trace) {
                                job.ensureActive()
                                check(SystemClock.elapsedRealtime() - start < 300_000L)
                                val d = readDevice(context)
                                check(loadingResourcesOk(d) && d.availableRam >= 2L * 1024 * 1024 * 1024)
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: LinkageError) { installedClassifierReport = trace.failure(e, classifierRuntimeDeviceInfo(context)) }
                    catch (e: Exception) { installedClassifierReport = trace.failure(e, classifierRuntimeDeviceInfo(context)) }
                    finally { probing = false }
                }
            }) { Text("Run installed classifiers") }
            if (modelStoreStatus.isNotEmpty()) AuroraReport(modelStoreStatus)
            if (installedClassifierReport.isNotEmpty()) {
                AuroraReport(installedClassifierReport)
                AuroraDiagnosticAction(enabled = !probing, onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Classifier runtime report", installedClassifierReport))
                }) { Text("Copy runtime report") }
                AuroraDiagnosticAction(enabled = !probing, onClick = {
                    exportText = installedClassifierReport
                    exportPicker.launch("geverna-li62-linkage-report.txt")
                }) { Text("Save runtime report") }
            }
            HorizontalDivider()
            AuroraSectionHeading("Local diffusion package")
            Text(if (diffusionStored) "Package stored privately in quarantine." else "No diffusion package stored.")
            Text("Import verifies component sizes and SHA-256. Imported files never approve themselves. Native initialization requires a compiled-in reviewed model. Generation remains blocked.", style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(enabled = !probing && !diffusionStored, onClick = {
                diffusionPackagePicker.launch(arrayOf("application/zip", "application/octet-stream"))
            }) { Text("Import diffusion package") }
            AuroraDiagnosticAction(enabled = !probing && diffusionStored, onClick = { confirmRemoveDiffusion = true }) { Text("Remove stored diffusion package") }
            if (confirmRemoveDiffusion) {
                AlertDialog(onDismissRequest = { confirmRemoveDiffusion = false }, title = { Text("Remove diffusion package?") },
                    text = { Text("Only the quarantined diffusion package is removed. Safety models and chat history are unchanged.") },
                    confirmButton = { TextButton(onClick = {
                        confirmRemoveDiffusion = false
                        probing = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { diffusionStore.remove() }
                                diffusionStoreStatus = "Diffusion package removed."
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (_: Exception) { diffusionStoreStatus = "Removal failed." }
                            finally { diffusionStored = diffusionStore.hasArchive(); probing = false }
                        }
                    }) { Text("Remove") } }, dismissButton = { TextButton(onClick = { confirmRemoveDiffusion = false }) { Text("Cancel") } })
            }
            val nativeReviewed = ModelCompatibilityRegistry.reviewedModels.any { it.nativeInitializationReviewed }
            AuroraDiagnosticAction(enabled = !probing && !loading && diffusionStored && nativeReviewed, onClick = {
                probing = true
                diffusionStoreStatus = "Initializing reviewed diffusion model…"
                scope.launch {
                    try {
                        diffusionStoreStatus = withContext(Dispatchers.IO) {
                            val job = coroutineContext
                            MnnProbe.initializeReviewedDiffusion(diffusionStore, {
                                val d = readDevice(context)
                                DiffusionPackageStore.Resources(d.availableRam, d.freeStorage, d.arm64 && android.os.Process.is64Bit(), d.lowMemory, d.thermalStatus)
                            }) { job.ensureActive() }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: LinkageError) { diffusionStoreStatus = "Native initialization failed: linkage. Generation blocked." }
                    catch (_: Exception) { diffusionStoreStatus = "Initialization stopped: package review, integrity, native load or resources. Generation blocked." }
                    finally { probing = false }
                }
            }) { Text("Initialize reviewed diffusion model") }
            if (!nativeReviewed) Text("Native initialization unavailable: no reviewed model entry.", style = MaterialTheme.typography.bodySmall)
            if (diffusionStoreStatus.isNotEmpty()) AuroraReport(diffusionStoreStatus)
            HorizontalDivider()
            AuroraSectionHeading("Model compatibility registry")
            Text("Reviewed model entries: ${ModelCompatibilityRegistry.reviewedModels.size}")
            Text("Audit a package below to compute its component fingerprint and compare with the reviewed catalog. Self-declared hashes do not prove publisher identity or license. No external model is loaded.", style = MaterialTheme.typography.bodySmall)
            Text("Native format verification, actual memory requirements and content safety remain pending.")
            HorizontalDivider()
            AuroraSectionHeading("Diffusion candidate research (LI.1)")
            Text("Research candidates: ${DiffusionCandidateResearch.candidates.size}. Not approved for loading.")
            var selectedCandidate by remember { mutableStateOf(-1) }
            DiffusionCandidateResearch.candidates.forEachIndexed { index, candidate ->
                AuroraDiagnosticAction(enabled = !probing, onClick = { selectedCandidate = if (selectedCandidate == index) -1 else index }) {
                    Text(candidate.name + " — " + candidate.priority)
                }
                if (selectedCandidate == index) {
                    Text(candidate.evidence)
                    Text("Provenance: ${DiffusionCandidateResearch.provenance}")
                    Text("License: ${candidate.license}")
                    Text("RAM: ${candidate.ram}")
                    Text("Storage: ${candidate.storage}")
                    Text("Safety: ${DiffusionCandidateResearch.safety}")
                    Text("Generation eligibility: BLOCKED", color = MaterialTheme.colorScheme.error)
                }
            }
            AuroraDiagnosticAction(enabled = !probing, onClick = {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Candidate research", DiffusionCandidateResearch.report()))
            }) { Text("Copy candidate report") }
            AuroraDiagnosticAction(enabled = !probing, onClick = {
                exportText = DiffusionCandidateResearch.report()
                exportPicker.launch("geverna-candidate-research.txt")
            }) { Text("Save candidate TXT") }
            AuroraDiagnosticAction(enabled = !probing, onClick = {
                val entries = JSONArray()
                DiffusionCandidateResearch.candidates.forEach { c ->
                    entries.put(JSONObject().put("name", c.name).put("priority", c.priority).put("evidence", c.evidence)
                        .put("license", c.license).put("ramBytes", JSONObject.NULL).put("storageBytes", JSONObject.NULL)
                        .put("eligibility", "BLOCKED"))
                }
                exportText = JSONObject().put("phase", "1.7.0-LI.1").put("researchOnly", true)
                    .put("candidates", entries).put("reviewedPackages", 0).put("generationEnabled", false)
                    .put("externalModelValidated", false).put("contentSafetyValidated", false).toString(2)
                jsonPicker.launch("geverna-candidate-research.json")
            }) { Text("Save candidate JSON") }

            }
            if (tab == 0 || tab == 2) {
            HorizontalDivider()
            AuroraSectionHeading("Device snapshot")
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (failed) Text("Device information unavailable. Try refreshing.")
            snapshot?.let { data ->
                Text("Total RAM: ${gib(data.totalRam)}")
                Text("Available RAM: ${gib(data.availableRam)}")
                Text("Free app storage: ${gib(data.freeStorage)}")
                Text("ARM64 ABI: ${if (data.arm64) "Available" else "Not detected"}")
                Text("System low-memory signal: ${if (data.lowMemory) "Active" else "Inactive"}")
                Text("Thermal status: ${thermalLabel(data.thermalStatus)}")
                if (data.lowMemory || (data.thermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_SEVERE) {
                    Text("Device resource pressure detected.", color = MaterialTheme.colorScheme.error)
                }
            }
            Text("Snapshots are informational, not a guarantee of model compatibility. GPU/NPU support and inference memory requirements have not been validated.", style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(onClick = { refresh++ }, enabled = !loading) { Text("Refresh device snapshot") }
            }
            if (tab == 2) {
            AuroraDiagnosticAction(onClick = { showDetails = !showDetails }, enabled = !probing) { Text(if (showDetails) "Hide individual self-tests" else "Show individual self-tests") }
            if (showDetails) {
            HorizontalDivider()
            AuroraSectionHeading("Native bridge self-test")
            Text("Tests library loading, JNI and fixed CPU arithmetic only. No diffusion or GPU inference.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                probeResult = null
                scope.launch {
                    try {
                        probeResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (before.lowMemory || (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: memory pressure or thermal status unsafe/unavailable."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val abi = NativeProbe.run()
                                val ms = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                "PASS: JNI / CPU arithmetic, ABI: $abi\n" +
                                    "Elapsed: ${String.format(Locale.ROOT, "%.2f", ms)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        probeResult = "FAIL: native library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        probeResult = "FAIL: native self-test or device snapshot failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Run native self-test") }
            if (probing) LinearProgressIndicator(Modifier.fillMaxWidth())
            probeResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("MNN core self-test")
            Text("Loads the optional ARM64 MNN library and queries its real version through JNI. No model or inference is executed.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                mnnResult = null
                scope.launch {
                    try {
                        mnnResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!before.arm64 || !android.os.Process.is64Bit() || before.lowMemory ||
                                (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: unsupported ABI, memory pressure or thermal status unsafe/unavailable."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val version = MnnProbe.run()
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                "PASS: MNN core JNI version $version\n" +
                                    "Elapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        mnnResult = "FAIL: optional MNN library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        mnnResult = "FAIL: MNN core version or device snapshot verification failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Test MNN core runtime") }
            mnnResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("MNN tensor self-test")
            Text("Executes a fixed four-element Add operation with a dedicated MNN CPU executor. No diffusion or model is loaded.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                tensorResult = null
                scope.launch {
                    try {
                        tensorResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!before.arm64 || !android.os.Process.is64Bit() || before.lowMemory ||
                                (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: unsupported ABI, memory pressure or thermal status unsafe/unavailable."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val result = MnnProbe.runTensor()
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                "$result\n" +
                                    "Elapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        tensorResult = "FAIL: optional MNN library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        tensorResult = "FAIL: MNN tensor output or device snapshot verification failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Run MNN tensor self-test") }
            tensorResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("MNN diffusion linkage self-test")
            Text("Checks linkage to the actual MNN diffusion factory. Does not create an engine, load a model or generate images.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                diffusionResult = null
                scope.launch {
                    try {
                        diffusionResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!before.arm64 || !android.os.Process.is64Bit() || before.lowMemory ||
                                (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: unsupported ABI, memory pressure or thermal status unsafe/unavailable."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val result = MnnProbe.runDiffusionLinkage()
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                "$result\n" +
                                    "Elapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        diffusionResult = "FAIL: optional MNN library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        diffusionResult = "FAIL: MNN diffusion API linkage or device snapshot verification failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Test MNN diffusion linkage") }
            diffusionResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("MNN diffusion lifecycle self-test")
            Text("Creates and releases a native diffusion instance. Does not load a model or generate images.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                lifecycleResult = null
                scope.launch {
                    try {
                        lifecycleResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!before.arm64 || !android.os.Process.is64Bit() || before.lowMemory ||
                                (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: unsupported ABI, memory pressure or thermal status unsafe/unavailable."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val result = MnnProbe.runDiffusionLifecycle()
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                "$result\n" +
                                    "Elapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        lifecycleResult = "FAIL: optional MNN library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        lifecycleResult = "FAIL: MNN diffusion lifecycle or device snapshot verification failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Test MNN diffusion lifecycle") }
            lifecycleResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("Model integrity readiness")
            Text("Tests SHA-256 verification using a tiny synthetic fixture, not model weights. No external files are loaded.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                integrityResult = null
                scope.launch {
                    try {
                        integrityResult = withContext(Dispatchers.IO) { ModelIntegrityProbe.run() }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        integrityResult = "FAIL: synthetic integrity verification failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Run model integrity self-test") }
            integrityResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("MNN tokenizer runtime self-test")
            Text("Encodes and decodes two fixed words using a tiny synthetic vocabulary. No model or prompt is loaded.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                tokenizerResult = null
                scope.launch {
                    try {
                        tokenizerResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!before.arm64 || !android.os.Process.is64Bit() || before.lowMemory ||
                                (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: unsupported ABI, memory pressure or thermal status unsafe/unavailable."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val result = MnnProbe.runTokenizer(context.cacheDir)
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                "$result\n" +
                                    "Elapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        tokenizerResult = "FAIL: optional MNN library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        tokenizerResult = "FAIL: MNN tokenizer output or device snapshot verification failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Run MNN tokenizer self-test") }
            tokenizerResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            }
            if (tab == 1) {
            HorizontalDivider()
            AuroraSectionHeading("Candidate package assessment (LI.2)")
            Text("Select a research candidate before auditing a package. Selection is not proof of architecture or provenance.")
            DiffusionCandidateResearch.candidates.forEachIndexed { index, candidate ->
                AuroraDiagnosticAction(enabled = !probing, onClick = {
                    candidateIndex = index
                    candidateAssessment = null
                }) { Text((if (candidateIndex == index) "Selected: " else "Select: ") + candidate.name) }
            }
            Text("No native model parsing or loading. Generation eligibility: BLOCKED")
            candidateAssessment?.let { report ->
                Text(report.text(), style = MaterialTheme.typography.bodySmall)
                AuroraDiagnosticAction(enabled = !probing, onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Candidate package assessment", report.text()))
                }) { Text("Copy package assessment") }
                AuroraDiagnosticAction(enabled = !probing, onClick = {
                    exportText = report.text()
                    exportPicker.launch("geverna-candidate-package.txt")
                }) { Text("Save package assessment TXT") }
                AuroraDiagnosticAction(enabled = !probing, onClick = {
                    val components = JSONArray()
                    report.entries.forEach { e -> components.put(JSONObject().put("role", e.role).put("name", e.name).put("bytes", e.size).put("sha256", e.hash)) }
                    exportText = JSONObject().put("phase", "1.7.0-LI.2").put("auditSnapshot", true)
                        .put("candidate", report.candidate).put("candidateAssociationVerified", false)
                        .put("fingerprint", report.fingerprint).put("components", components)
                        .put("payloadBytes", report.payloadBytes).put("freeStorageBytes", report.freeStorage)
                        .put("availableRamBytes", report.availableRam).put("payloadFitsSnapshot", report.payloadFits)
                        .put("arm64Process", report.abiOk).put("manifestRuntime", "MNN 3.6.1")
                        .put("requiredRamBytes", JSONObject.NULL).put("requiredStorageBytes", JSONObject.NULL)
                        .put("provenanceVerified", false).put("licenseVerified", false).put("nativeFormatVerified", false)
                        .put("externalModelValidated", false).put("contentSafetyValidated", false)
                        .put("generationEnabled", false).put("eligibility", "BLOCKED").toString(2)
                    jsonPicker.launch("geverna-candidate-package.json")
                }) { Text("Save package assessment JSON") }
            }
            HorizontalDivider()
            AuroraSectionHeading("Model evidence intake (LI.5.1)")
            Text("Manual claims only. A matching component fingerprint is not an independently trusted checksum or approval.")
            var evidencePublisher by remember(candidateAssessment) { mutableStateOf("") }
            var evidenceRevision by remember(candidateAssessment) { mutableStateOf("") }
            var evidenceLicense by remember(candidateAssessment) { mutableStateOf("") }
            var evidenceDigest by remember(candidateAssessment) { mutableStateOf("") }
            OutlinedTextField(value = evidencePublisher, onValueChange = { evidencePublisher = it.take(256) }, label = { Text("Claimed publisher") })
            OutlinedTextField(value = evidenceRevision, onValueChange = { evidenceRevision = it.take(256) }, label = { Text("Claimed source revision") })
            OutlinedTextField(value = evidenceLicense, onValueChange = { evidenceLicense = it.take(256) }, label = { Text("Claimed license") })
            OutlinedTextField(value = evidenceDigest, onValueChange = { evidenceDigest = it.take(64) }, label = { Text("Claimed component fingerprint") })
            val evidenceAudit = candidateAssessment?.fingerprint?.takeIf { auditedUri != null && it == auditedFingerprint }
            val evidence = ModelEvidence.assess(evidencePublisher, evidenceRevision, evidenceLicense, evidenceDigest, evidenceAudit)
            Text(evidence.text(), style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                exportText = evidence.text()
                exportPicker.launch("geverna-model-evidence.txt")
            }) { Text("Save model evidence TXT") }
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                exportText = JSONObject().put("phase", "1.7.0-LI.5.1")
                    .put("candidate", candidateAssessment?.candidate ?: JSONObject.NULL)
                    .put("claimedPublisher", evidencePublisher).put("claimedRevision", evidenceRevision)
                    .put("claimedLicense", evidenceLicense).put("claimedFingerprint", evidenceDigest)
                    .put("auditedFingerprint", evidenceAudit ?: JSONObject.NULL)
                    .put("metadataComplete", evidence.metadataComplete).put("auditPresent", evidence.auditPresent)
                    .put("fingerprintMatches", evidence.fingerprintMatches).put("provenanceVerified", false)
                    .put("licenseVerified", false).put("nativeFormatVerified", false)
                    .put("contentSafetyValidated", false).put("generationEnabled", false).toString(2)
                jsonPicker.launch("geverna-model-evidence.json")
            }) { Text("Save model evidence JSON") }
            HorizontalDivider()
            AuroraSectionHeading("Initialization preflight (LI.4)")
            Text("Read-only checks; no external native session is created. Audit identity is a snapshot, not fresh file verification.")
            val initializationDevice = readDevice(context)
            val initializationReasons = InitializationReadiness.blockers(
                candidateAssessment != null, candidateAssessment != null && auditedUri != null &&
                    candidateAssessment?.fingerprint == auditedFingerprint,
                initializationDevice.arm64 && android.os.Process.is64Bit(), initializationDevice.lowMemory,
                initializationDevice.thermalStatus, initializationDevice.availableRam, initializationDevice.freeStorage,
                candidateAssessment?.payloadBytes)
            Text(InitializationReadiness.report(initializationReasons), style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(enabled = false, onClick = {}) { Text("Initialize verified model — unavailable") }
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                exportText = InitializationReadiness.report(initializationReasons)
                exportPicker.launch("geverna-initialization-preflight.txt")
            }) { Text("Save initialization TXT") }
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                exportText = JSONObject().put("phase", "1.7.0-LI.4").put("snapshotOnly", true)
                    .put("blockers", JSONArray(initializationReasons)).put("initializationAttempted", false)
                    .put("generationEnabled", false).toString(2)
                jsonPicker.launch("geverna-initialization-preflight.json")
            }) { Text("Save initialization JSON") }
            HorizontalDivider()
            AuroraSectionHeading("Model package audit (experimental)")
            Text("Checks declared components, sizes and SHA-256 hashes in a Geverna ZIP envelope. Does not verify native model format, authenticity or safety. No extraction or initialization.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = { packagePicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }) { Text("Select model package for audit") }
            if (packageJob != null && auditedUri == null) AuroraDiagnosticAction(onClick = { packageJob?.cancel() }) { Text("Cancel package audit") }
            packageResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("Controlled model loading (experimental)")
            Text("External loading: Disabled. Revalidate the last audited package without installing or parsing its model files. A successful checksum does not authorize loading.", style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(enabled = !probing && !loading && auditedUri != null && auditedFingerprint != null, onClick = {
                val uri = auditedUri
                val fingerprint = auditedFingerprint
                if (uri != null && fingerprint != null) {
                    probing = true
                    revalidationResult = null
                    packageJob = scope.launch {
                        try {
                            revalidationResult = withContext(Dispatchers.IO) {
                                val job = coroutineContext
                                val start = SystemClock.elapsedRealtime()
                                var lastCheck = -1000L
                                val result = checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                                    ControlledModelLoading.revalidate(input, fingerprint) {
                                        job.ensureActive()
                                        val now = SystemClock.elapsedRealtime()
                                        check(now - start <= 300_000L) { "Revalidation time limit exceeded" }
                                        if (now - lastCheck >= 1000L) {
                                            check(loadingResourcesOk(readDevice(context))) { "Resource guard stopped revalidation" }
                                            lastCheck = now
                                        }
                                    }
                                }
                                val device = readDevice(context)
                                check(loadingResourcesOk(device)) { "Resource guard stopped revalidation" }
                                val assessment = ModelCompatibilityRegistry.assess(result, device.availableRam, device.freeStorage,
                                    device.arm64 && android.os.Process.is64Bit(), device.lowMemory, device.thermalStatus)
                                "PASS: component SHA-256 hashes and previous fingerprint match.\n" +
                                    "Component fingerprint: ${assessment.fingerprint}\n" +
                                    ControlledModelLoading.externalDecision(assessment) + "\nNo external files staged or loaded."
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            auditedUri = null
                            auditedFingerprint = null
                            candidateAssessment = null
                            revalidationResult = "Revalidation cancelled. Audit the package again before retrying. External loading blocked."
                            throw e
                        } catch (_: Exception) {
                            auditedUri = null
                            auditedFingerprint = null
                            candidateAssessment = null
                            revalidationResult = "FAIL: package changed, unreadable, invalid, or resource guard/time limit reached. Audit again. External loading blocked."
                        } finally {
                            packageJob = null
                            probing = false
                        }
                    }
                }
            }) { Text("Revalidate last audited package") }
            if (packageJob != null && auditedUri != null) AuroraDiagnosticAction(onClick = { packageJob?.cancel() }) { Text("Cancel revalidation") }
            revalidationResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            AuroraSectionHeading("Fixed staged graph initialization")
            Text("Creates a small internal arithmetic graph in a temporary app-private file, verifies the read-back bytes, initializes a CPU session, releases it and deletes the file. No external model or inference.", style = MaterialTheme.typography.bodySmall)
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                stageResult = null
                stageJob = scope.launch {
                    try {
                        stageResult = withContext(Dispatchers.IO) {
                            val job = coroutineContext
                            val before = readDevice(context)
                            if (!loadingResourcesOk(before)) {
                                "STOPPED: ABI, RAM, storage or thermal preflight failed."
                            } else {
                                val heap = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val result = MnnProbe.runStagedModelInit(context.cacheDir) {
                                    job.ensureActive()
                                    check(loadingResourcesOk(readDevice(context))) { "Resource guard stopped staged graph probe" }
                                }
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val delta = Debug.getNativeHeapAllocatedSize() - heap
                                val after = readDevice(context)
                                val status = if (loadingResourcesOk(after)) "" else "STOPPED: device pressure after probe. Do not repeat.\n"
                                status + result + "\nElapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\nNative heap delta: $delta bytes (process snapshot)\nAvailable RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\nThermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        stageResult = "Cancelled. External loading blocked."
                        throw e
                    } catch (_: LinkageError) {
                        stageResult = "FAIL: MNN library or staged JNI entry point unavailable."
                    } catch (_: Exception) {
                        stageResult = "FAIL: fixed graph staging, verification, initialization, cleanup or resource guard failed. External loading blocked."
                    } finally {
                        stageJob = null
                        probing = false
                    }
                }
            }) { Text("Run fixed staged graph self-test") }
            if (stageJob != null) AuroraDiagnosticAction(onClick = { stageJob?.cancel() }) { Text("Cancel staged graph test") }
            stageResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            if (tab == 2 && showDetails) {
            HorizontalDivider()
            Text("Tokenizer: synthetic vocabulary only; model tokenizer not validated")
            Text("Model license and compatibility: Not validated")
            Text("Content safety: Not validated")
            AuroraSectionHeading("Fixed serialized model initialization")
            Text("Creates a tiny internal arithmetic graph, parses it through MNN and creates/releases a CPU session. No external model or inference. Requires at least 1 GiB available RAM and a safe thermal status.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                modelInitResult = null
                scope.launch {
                    try {
                        modelInitResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!before.arm64 || !android.os.Process.is64Bit() || before.lowMemory ||
                                before.availableRam < 1073741824L ||
                                (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: ABI, RAM or thermal preflight failed."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val result = MnnProbe.runSerializedModelInit()
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                val status = if (after.lowMemory || (after.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) "WARNING: device pressure after probe. Do not repeat.\n" else ""
                                status + result + "\nElapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        modelInitResult = "FAIL: MNN library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        modelInitResult = "FAIL: fixed graph initialization or device snapshot failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Run serialized model initialization self-test") }
            modelInitResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
            AuroraSectionHeading("Fixed serialized model inference")
            Text("Executes two fixed arithmetic cases through an internal serialized MNN CPU graph. No external model or image inference. Requires at least 1 GiB available RAM and a safe thermal status.")
            AuroraDiagnosticAction(enabled = !probing && !loading, onClick = {
                probing = true
                modelInferenceResult = null
                scope.launch {
                    try {
                        modelInferenceResult = withContext(Dispatchers.IO) {
                            val before = readDevice(context)
                            if (!before.arm64 || !android.os.Process.is64Bit() || before.lowMemory ||
                                before.availableRam < 1073741824L ||
                                (before.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) {
                                "Skipped: ABI, RAM or thermal preflight failed."
                            } else {
                                val heapBefore = Debug.getNativeHeapAllocatedSize()
                                val start = SystemClock.elapsedRealtimeNanos()
                                val result = MnnProbe.runSerializedModelInference()
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                                val heapAfter = Debug.getNativeHeapAllocatedSize()
                                val after = readDevice(context)
                                val status = if (after.lowMemory || (after.thermalStatus ?: Int.MAX_VALUE) >= PowerManager.THERMAL_STATUS_SEVERE) "WARNING: device pressure after probe. Do not repeat.\n" else ""
                                status + result + "\nElapsed: ${String.format(Locale.ROOT, "%.2f", elapsed)} ms\n" +
                                    "Native heap delta: ${heapAfter - heapBefore} bytes (process snapshot)\n" +
                                    "Available RAM: ${gib(before.availableRam)} → ${gib(after.availableRam)}\n" +
                                    "Thermal: ${thermalLabel(before.thermalStatus)} → ${thermalLabel(after.thermalStatus)}"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: LinkageError) {
                        modelInferenceResult = "FAIL: MNN library or JNI entry point unavailable."
                    } catch (_: Exception) {
                        modelInferenceResult = "FAIL: fixed graph inference or device snapshot failed."
                    } finally {
                        probing = false
                    }
                }
            }) { Text("Run serialized model inference self-test") }
            modelInferenceResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            Text("External image model initialization: Not tested")
            Text("GPU / NPU: Not tested")
            Text("Image models: Not available")
            AuroraButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("Generate locally — unavailable") }
            Text("No network request is made by this panel. Switch to Cloud to use the existing image providers.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
