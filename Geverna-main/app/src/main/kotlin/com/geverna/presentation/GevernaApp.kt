package com.geverna.presentation

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.geverna.data.worker.LocalModelDownloadWorker
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.geverna.R
import com.geverna.data.backup.SanitizedChatBackup
import com.geverna.data.database.dao.AgentPersistenceDao
import com.geverna.data.database.dao.AgentRunDao
import com.geverna.data.localmodel.PendingLocalPlatformActivator
import com.geverna.data.localruntime.DeviceSocResolver
import com.geverna.data.localruntime.LocalRuntime
import com.geverna.data.localruntime.NpuRuntimeLibraries
import com.geverna.data.repository.LocalModelRepository
import com.geverna.data.repository.SecretMigrationError
import com.geverna.data.repository.SettingRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltAndroidApp
class GevernaApp :
    Application(),
    Configuration.Provider {
    // TODO Delete when https://github.com/google/dagger/issues/3601 is resolved.
    @Inject
    @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Volatile
    var secretMigrationErrors: List<SecretMigrationError> = emptyList()
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun isStudioProcess() = Application.getProcessName().orEmpty().substringAfter(':', "") in setOf("studio", "studio_vlm")

    override fun attachBaseContext(base: Context) {
        // Before ONNX providers or inference can initialize, in every process.
        android.system.Os.setenv("ORT_DISABLE_TELEMETRY", "1", true)
        super.attachBaseContext(base)
    }

    override fun onCreate() {
        if (isStudioProcess()) {
            super.onCreate()
            if (Application.getProcessName().orEmpty().endsWith(":studio")) {
                Class.forName("com.geverna.studio.engine.StudioBootstrap")
                    .getMethod("initialize", Context::class.java).invoke(null, this)
            }
            return
        }
        SanitizedChatBackup.restoreIfPresent(this)
        super.onCreate()
        registerActivityLifecycleCallbacks(AppForegroundTracker)
        StartupRecoveryGate.start(applicationScope) {
            runCatching {
                NpuRuntimeLibraries(this@GevernaApp).removeObsoleteDispatch(DeviceSocResolver.resolve(this@GevernaApp))
            }.onFailure { error ->
                Log.w(TAG, "Unable to clean retired NPU dispatch files.", error)
            }
            val startup = startupDependencies()
            startup.pendingLocalPlatformActivator().start()
            secretMigrationErrors = runStartupMaintenance(
                interruptPersistedWork = {
                    val interruptedAt = System.currentTimeMillis() / 1000
                    startup.agentRunDao().interruptActiveRuns(interruptedAt)
                    startup.agentPersistenceDao().cancelInterruptedToolEvents(interruptedAt)
                },
                migrateSecrets = startup.settingRepository()::migrateSecrets
            )
            if (secretMigrationErrors.isNotEmpty()) {
                runCatching {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@GevernaApp,
                            R.string.credential_migration_warning,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }.onFailure { error ->
                    Log.e(TAG, "Unable to show credential migration warning.", error)
                }
            }
            startup.localModelRepository().reconcile()
            startup.localModelRepository().awaitActiveDownloadScheduling()
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (isStudioProcess()) return
        if (level < ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) return
        applicationScope.launch {
            trimLocalRuntimeForMemory(level, startupDependencies().localRuntime())
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters
                ): ListenableWorker? {
                    // WorkManager persists class names across application updates.
                    val resolvedName = if (workerClassName == LEGACY_DOWNLOAD_WORKER) {
                        LocalModelDownloadWorker::class.java.name
                    } else workerClassName
                    return workerFactory.createWorker(appContext, resolvedName, workerParameters)
                }
            })
            .build()

    private fun startupDependencies(): StartupDependencies = EntryPointAccessors.fromApplication(
        this,
        StartupDependencies::class.java
    )

    private companion object {
        const val TAG = "GevernaApp"
        const val LEGACY_DOWNLOAD_WORKER = "dev.chungjungsoo.gptmobile.data.worker.LocalModelDownloadWorker"
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StartupDependencies {
    fun pendingLocalPlatformActivator(): PendingLocalPlatformActivator
    fun localModelRepository(): LocalModelRepository
    fun settingRepository(): SettingRepository
    fun agentRunDao(): AgentRunDao
    fun agentPersistenceDao(): AgentPersistenceDao
    fun localRuntime(): LocalRuntime
}

object StartupRecoveryGate {
    @Volatile
    private var job: Job? = null

    fun start(scope: CoroutineScope, block: suspend () -> Unit) {
        job = scope.launch { block() }
    }

    suspend fun await() {
        job?.join()
    }
}

@Suppress("DEPRECATION")
internal suspend fun trimLocalRuntimeForMemory(level: Int, runtime: LocalRuntime) {
    if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
        runtime.trimIdleEngine()
    }
}

internal suspend fun runStartupMaintenance(
    interruptPersistedWork: suspend () -> Unit,
    migrateSecrets: suspend () -> List<SecretMigrationError>
): List<SecretMigrationError> {
    interruptPersistedWork()
    return try {
        migrateSecrets()
    } catch (error: Exception) {
        listOf(SecretMigrationError("startup", error.message ?: "Credential migration failed."))
    }
}
