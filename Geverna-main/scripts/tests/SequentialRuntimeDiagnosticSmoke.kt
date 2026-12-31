package com.geverna.presentation.ui.studio

fun main() {
    val safe = SequentialRuntimeDiagnostic.Sample(4L shl 30, 100L, 0, true)
    val unsafe = safe.copy(safe = false)
    fun run(sample: () -> SequentialRuntimeDiagnostic.Sample = { safe }, cancel: () -> Boolean = { false },
            mnn: () -> String = { "PASS: mnn" }, ort: () -> String = { "PASS: ort" }, checkpoint: () -> Unit = {}) =
        SequentialRuntimeDiagnostic.run(sample, { 0L }, cancel, checkpoint, mnn, ort)
    val order = mutableListOf<String>()
    val good = run(mnn = { order += "M"; "PASS: mnn" }, ort = { order += "O"; "PASS: ort" })
    check(good.status == "PASS" && order == listOf("M", "O", "M", "O")); println("PASS order")
    check(good.steps.size == 4); println("PASS four steps")
    check(run(sample = { unsafe }, mnn = { error("must not run") }).status == "STOPPED"); println("PASS preflight")
    var samples = 0
    check(run(sample = { if (++samples == 1) safe else unsafe }).status == "STOPPED"); println("PASS postflight")
    check(run(cancel = { true }).steps.isEmpty()); println("PASS initial cancellation")
    var calls = 0
    check(run(cancel = { calls > 0 }, mnn = { calls++; "PASS:" }).status == "CANCELLED" && calls == 1); println("PASS boundary cancellation")
    check(run(mnn = { "FAIL:" }).steps.size == 1); println("PASS fail stops")
    check(run(ort = { throw UnsatisfiedLinkError() }).status == "FAIL"); println("PASS linkage failure")
    check(run(mnn = { error("failure") }).status == "FAIL"); println("PASS exception")
    check(run(mnn = { check(run().status == "BUSY"); "PASS:" }).status == "PASS"); println("PASS reentry rejected")
    try { run(checkpoint = { throw java.util.concurrent.CancellationException() }); error("expected cancellation") } catch (_: java.util.concurrent.CancellationException) {}
    check(run().status == "PASS"); println("PASS lock released after cancellation")
    check(good.text().contains("Generation: BLOCKED") && good.text().contains("not peak memory")); println("PASS report limitations")
}
