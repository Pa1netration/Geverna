package com.geverna.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.geverna.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.coroutines.coroutineContext

internal object AppUpdater {
    private const val MANIFEST_LIMIT = 8192
    private val repo get() = BuildConfig.UPDATE_REPOSITORY
    private val root get() = "https://github.com/$repo/releases"
    private fun checkRepo() = check(UpdatePolicy.validRepository(repo)) { "Update repository is not configured." }

    private fun connect(initial: String): HttpURLConnection {
        var url = URI(initial)
        repeat(6) {
            require(UpdatePolicy.allowedUrl(url)) { "Untrusted update URL." }
            val connection = url.toURL().openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.setRequestProperty("Accept-Encoding", "identity")
            try {
                val status = connection.responseCode
                if (status == 200) return connection
                if (status !in listOf(301, 302, 303, 307, 308)) throw IOException("Update server returned HTTP $status.")
                url = url.resolve(connection.getHeaderField("Location") ?: throw IOException("Missing redirect."))
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
            connection.disconnect()
        }
        throw IOException("Too many redirects.")
    }

    suspend fun check(): UpdateRelease? = withContext(Dispatchers.IO) {
        checkRepo()
        val connection = connect("$root/latest/download/geverna-update.json")
        try {
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(output.size() + n <= MANIFEST_LIMIT) { "Update manifest is too large." }
                    output.write(buffer, 0, n)
                }
                output.toByteArray()
            }
            require(bytes.size <= MANIFEST_LIMIT) { "Update manifest is too large." }
            val json = JSONObject(bytes.toString(Charsets.UTF_8))
            require(json.getInt("schema") == 1 && json.getString("packageName") == BuildConfig.APPLICATION_ID)
            val release = UpdateRelease(json.getString("versionName"), json.getLong("versionCode"), json.getLong("size"), json.getString("sha256"))
            release.takeIf { UpdatePolicy.newer(it, BuildConfig.VERSION_CODE.toLong()) }
        } finally { connection.disconnect() }
    }

    suspend fun download(context: Context, release: UpdateRelease, progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        checkRepo()
        require(UpdatePolicy.newer(release, BuildConfig.VERSION_CODE.toLong()))
        val dir = File(context.cacheDir, "app_updates").apply { mkdirs() }
        // Remove only our obsolete verified APKs, not any user data or other cache files.
        dir.listFiles()?.filter { it.isFile && it.name.matches(Regex("verified-[0-9]+\\.apk")) &&
            (it.name.removePrefix("verified-").removeSuffix(".apk").toLongOrNull() ?: Long.MAX_VALUE) <= BuildConfig.VERSION_CODE.toLong()
        }?.forEach { it.delete() }
        require(dir.usableSpace > release.size + 32L * 1024 * 1024) { "Not enough storage for update." }
        val temporary = File.createTempFile("update-", ".apk", dir)
        val apk = File(dir, "verified-${release.versionCode}.apk")
        try {
            val connection = connect("$root/download/${release.tag}/${release.asset}")
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var count = 0L
                var last = -1
                connection.inputStream.use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            count += n
                            require(count <= release.size) { "APK size exceeds manifest." }
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                            val percent = (count * 100 / release.size).toInt()
                            if (percent != last) { last = percent; withContext(Dispatchers.Main) { progress(percent) } }
                        }
                    }
                }
                require(count == release.size) { "Incomplete APK download." }
                require(digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) } == release.sha256) { "APK checksum mismatch." }
            } finally { connection.disconnect() }
            verify(context, temporary, release)
            coroutineContext.ensureActive()
            if (apk.exists()) check(apk.delete())
            check(temporary.renameTo(apk)) { "Could not prepare APK." }
            apk
        } finally { temporary.delete() }
    }

    @Suppress("DEPRECATION")
    private fun verify(context: Context, apk: File, release: UpdateRelease) {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = pm.getPackageInfo(context.packageName, flags)
        val candidate = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: error("Invalid APK.")
        require(candidate.packageName == context.packageName && candidate.longVersionCode == release.versionCode &&
            candidate.versionName == release.versionName && candidate.longVersionCode > installed.longVersionCode) { "APK identity or version mismatch." }
        val old = installed.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        val newSigners = candidate.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        require(old.isNotEmpty() && old == newSigners) { "APK signing certificate mismatch." }
    }

    fun install(context: Context, apk: File) {
        check(context.packageManager.canRequestPackageInstalls()) { "Installation permission is not available." }
        check(apk.isFile) { "Downloaded APK is missing." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
