# LI.6.2 — Native linkage error reporting fix (version code 107)

Apply over LI.6.2 implementation preview and the existing JNA license fix. No ADB, dependency, Gradle, signing, version, model storage or generation-policy changes. This patch makes the original generic error actionable; it does not claim to repair the underlying JNI failure.

Open Image Studio > Local preview > Models > Local safety models > Run installed classifiers. Use Copy runtime report or Save runtime report and select a TXT destination. Keep the installed models. If the run fails, the report includes the last recorded execution stage, recent stage history, exception type and message, bounded cause chain and stack traces, Android API/ABI/process architecture and selected native library filename inventory. Absence from the native directory is not conclusive because Android can load directly from the APK. Resource-check or cleanup errors can occur at a stage boundary; the stage is the last marker, not proof of root cause. The report is local and is not automatically uploaded. Review exception text for local paths before sharing. Only fixed benign smoke inputs are used. Generation remains blocked and content safety remains unvalidated. A process-level native crash may still terminate the app before a report can be saved.

Host JVM checks (requires kotlinc and Java):

    kotlinc app/src/main/kotlin/com/geverna/presentation/ui/studio/ClassifierRuntimeTrace.kt scripts/tests/ClassifierRuntimeTraceSmoke.kt -include-runtime -d /tmp/li62trace-test.jar
    java -jar /tmp/li62trace-test.jar

10 checks cover the trace markers, nested linkage error, retained exception text, bounded message/history and blocked-generation status. Full Android compilation and device JNI execution were not run locally.
