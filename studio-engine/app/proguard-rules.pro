# ⚠ R8 cannot see a call made from C. Every entry point below is reached only
# through JNI, so nothing in the bytecode references it and the shrinker is
# right, by its own rules, to delete it. The failure mode is a release-only
# UnsatisfiedLinkError or NoSuchMethodError that no debug build ever shows.
#
# ⚠⚠ The native side looks these up BY STRING (app/src/main/cpp/nmjs.c), so
# renaming is as fatal as removing. -keepclasseswithmembernames from
# proguard-android-optimize.txt already covers `native <methods>`; it does NOT
# cover a Kotlin method the C calls back into, nor a class the C constructs.

# hostCall: nmjs.c caches it with GetMethodID on the JsRuntime instance, and
# every ctx.host(...) a plugin makes arrives through it.
-keepclassmembers class com.geverna.studio.engine.JsRuntime {
    native <methods>;
    java.lang.String hostCall(java.lang.String, java.lang.String);
}

# JsException: found with FindClass("com/geverna/studio/engine/JsException") and
# raised with ThrowNew, which needs the (String) constructor.
-keep class com.geverna.studio.engine.JsException {
    <init>(java.lang.String);
}

# ⚠⚠ The NPU runner's JNI surface. `libnmqnn.so` exports
# `Java_com_geverna_studio_engine_npu_NativeQnn_<method>`, so BOTH the class name and
# the method names are part of the ABI -- renaming either is an
# UnsatisfiedLinkError that only a release build shows.
#
# ⚠ `-keepclasseswithmembernames` in proguard-android-optimize.txt already
# covers a class with `native <methods>`. It is restated here for the same
# reason the JsRuntime block above is: the rule that protects this lives in a
# file we do not own, and a release-only link error is expensive to diagnose.
-keepclassmembers class com.geverna.studio.engine.npu.NativeQnn {
    native <methods>;
}
-keep class com.geverna.studio.engine.npu.NativeQnn { *; }

# The MP3 encoder (nmmp3.cpp), bound by the same name convention.
-keep class com.geverna.studio.engine.music.Mp3Encoder { *; }

# ⚠⚠ ONNX Runtime (the segmenter, docs/SEGMENTER.md). Its native library calls
# back into these classes by name — the same R8 blind spot as nmjs.c above.
# DreamUI's rules, unchanged.
-keep class ai.onnxruntime.** { *; }
-keepclassmembers class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# The vision model's bridge (engines/vlm/nmvlm.cpp) calls Sink.onText from C, by name, which R8 cannot see.
-keep interface com.abrah.nightmare.vlm.VlmNative$Sink { *; }
-keep class com.abrah.nightmare.vlm.VlmNative { native <methods>; }

-keep class com.geverna.studio.engine.StudioBootstrap { *; }
