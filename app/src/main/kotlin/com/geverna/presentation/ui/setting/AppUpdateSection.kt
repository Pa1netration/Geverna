package com.geverna.presentation.ui.setting

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.geverna.data.update.AppUpdater
import com.geverna.data.update.UpdateRelease
import com.geverna.presentation.common.SettingsSection
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun AppUpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<UpdateRelease?>(null) }
    var downloaded by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Check for a new Geverna release.") }
    suspend fun checkForUpdate() {
        busy = true
        release = null
        downloaded = null
        status = "Checking for updates…"
        try {
            release = AppUpdater.check()
            status = release?.let { "Geverna ${it.versionName} is available (${it.size / (1024 * 1024)} MiB)." }
                ?: "Geverna is up to date."
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { status = "Could not check for updates. Check your connection or release availability." }
        finally { busy = false }
    }
    LaunchedEffect(Unit) { checkForUpdate() }
    SettingsSection(title = "Software update") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(status)
            OutlinedButton(onClick = { scope.launch { checkForUpdate() } }, enabled = !busy) { Text("Check for update") }
            val available = release
            if (available != null && downloaded == null) {
                Button(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            status = "Downloading update…"
                            downloaded = AppUpdater.download(context.applicationContext, available) { status = "Downloading update… $it%" }
                            status = "APK verified. Ready to install."
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { status = "Update download or verification failed. Please retry." }
                        finally { busy = false }
                    }
                }) { Text("Download update") }
            }
            val apk = downloaded
            if (apk != null) {
                Button(enabled = !busy, onClick = {
                    try {
                        if (context.packageManager.canRequestPackageInstalls()) {
                            AppUpdater.install(context, apk)
                        } else {
                            status = "Android requires permission to install updates from Geverna. If permitted by your device, allow it and return here."
                            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                        }
                    } catch (e: Exception) { status = "Android could not open the installer." }
                }) { Text("Install update") }
            }
            Text("Updates require Android installer confirmation. Back up chats and settings before installing an update.")
        }
    }
}
