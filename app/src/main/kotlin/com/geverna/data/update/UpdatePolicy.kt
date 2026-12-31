package com.geverna.data.update

import java.net.URI

internal data class UpdateRelease(val versionName: String, val versionCode: Long, val size: Long, val sha256: String) {
    init {
        require(versionName.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")))
        require(versionCode in 1..Int.MAX_VALUE.toLong())
        require(size in 1..2_000_000_000L)
        require(sha256.matches(Regex("[0-9a-f]{64}")))
    }
    val tag get() = "geverna-app-v$versionName-$versionCode"
    val asset get() = "Geverna-$versionName-studio-arm64.apk"
}

internal object UpdatePolicy {
    fun validRepository(repo: String) = repo.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) &&
        repo.split('/').none { it == "." || it == ".." }

    fun allowedUrl(uri: URI): Boolean = uri.scheme == "https" && uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) && uri.host in setOf(
            "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com"
        )

    fun newer(release: UpdateRelease, installed: Long) = release.versionCode > installed
}
