package com.geverna.data.update

import java.net.URI

fun main() {
    val r = UpdateRelease("1.8.5", 129, 123456, "a".repeat(64))
    check(r.tag == "geverna-app-v1.8.5-129")
    check(r.asset == "Geverna-1.8.5-studio-arm64.apk")
    check(UpdatePolicy.newer(r, 128))
    check(!UpdatePolicy.newer(r, 129))
    check(!UpdatePolicy.newer(r, 130))
    check(UpdatePolicy.validRepository("owner/Geverna"))
    check(!UpdatePolicy.validRepository("owner/.."))
    check(!UpdatePolicy.validRepository("https://github.com/owner/repo"))
    check(UpdatePolicy.allowedUrl(URI("https://github.com/owner/repo")))
    check(UpdatePolicy.allowedUrl(URI("https://release-assets.githubusercontent.com/foo")))
    check(!UpdatePolicy.allowedUrl(URI("http://github.com/foo")))
    check(!UpdatePolicy.allowedUrl(URI("https://github.com.evil.example/foo")))
    check(!UpdatePolicy.allowedUrl(URI("https://user@github.com/foo")))
    check(!UpdatePolicy.allowedUrl(URI("https://github.com:444/foo")))
    check(runCatching { r.copy(sha256 = "bad") }.isFailure)
    check(runCatching { r.copy(size = 0) }.isFailure)
    check(runCatching { r.copy(size = 2_000_000_001L) }.isFailure)
    check(runCatching { r.copy(versionName = "../bad") }.isFailure)
    check(runCatching { r.copy(versionCode = 0) }.isFailure)
    println("19 update policy checks passed")
}
