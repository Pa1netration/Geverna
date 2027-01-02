package com.geverna.presentation.ui.studio

import com.geverna.data.update.UpdateRelease
import com.geverna.data.update.UpdatePolicy

fun main() {
    var count = 0
    fun verify(ok: Boolean) { check(ok); count++ }
    val first = CloudImageChargePolicy()
    verify(first.needsConfirmation)
    // Cancel/dismiss deliberately do not call proceed or mutate state.
    verify(!first.acknowledged && !first.remembered)
    val session = first.proceed(false)
    verify(!session.needsConfirmation)
    verify(session.acknowledged)
    verify(!session.remembered)
    verify(CloudImageChargePolicy(remembered = session.remembered).needsConfirmation)
    val remembered = first.proceed(true)
    verify(!remembered.needsConfirmation)
    verify(remembered.acknowledged)
    verify(remembered.remembered)
    verify(!CloudImageChargePolicy(remembered = remembered.remembered).needsConfirmation)
    verify(remembered.proceed(false).remembered)
    verify(remembered.reset().needsConfirmation)
    verify(session.reset() == first)
    verify(!remembered.reset().remembered)
    val release = UpdateRelease("1.10.2", 144, 123456, "a".repeat(64))
    verify(UpdatePolicy.newer(release, 143))
    verify(!UpdatePolicy.newer(release, 144))
    verify(release.tag == "geverna-app-v1.10.2-144")
    verify(release.asset == "Geverna-1.10.2-studio-arm64.apk")
    verify(runCatching { release.copy(versionName = "1.10.2.1") }.isFailure)
    println("$count charge acknowledgement and update policy checks passed")
}
