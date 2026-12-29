package com.geverna.presentation.ui.studio

fun main() {
    val trace = ClassifierRuntimeTrace()
    trace.mark("Verify installed model integrity")
    trace.mark("DJL tokenizer construction / JNI load")
    val cause = UnsatisfiedLinkError("fixture: missing native symbol")
    val report = trace.failure(ExceptionInInitializerError(cause), "Android API: fixture")
    check("Last stage: DJL tokenizer construction / JNI load" in report)
    check("java.lang.ExceptionInInitializerError" in report)
    check("java.lang.UnsatisfiedLinkError" in report)
    check("fixture: missing native symbol" in report)
    check("Verify installed model integrity -> DJL" in report)
    check("Generation: BLOCKED" in report)
    check("Before diagnostic start" in ClassifierRuntimeTrace().failure(IllegalStateException(), ""))
    trace.mark("ONNX environment / JNI load")
    check("Last stage: ONNX environment / JNI load" in trace.failure(IllegalStateException("x".repeat(5000)), ""))
    check("x".repeat(1501) !in trace.failure(IllegalStateException("x".repeat(5000)), ""))
    repeat(40) { trace.mark("stage-$it") }
    val bounded = trace.failure(cause, "")
    check("Last stage: stage-39" in bounded && "stage-0 ->" !in bounded)
    println("10/10 ClassifierRuntimeTrace smoke checks PASS")
}
