# Preserve ONNX Runtime and DJL tokenizer JNI bindings.
-keep class ai.onnxruntime.** { *; }
-keep class ai.djl.huggingface.tokenizers.** { *; }
