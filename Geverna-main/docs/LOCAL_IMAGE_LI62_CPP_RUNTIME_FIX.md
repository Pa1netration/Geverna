# LI.6.2 C++ runtime packaging fix

The device report identifies a missing libc++_shared.so while loading libdjl_tokenizer.so. Select the shared STL in the existing NDK CMake build, using the existing C probe with a C++ linker, and package the NDK NOTICE. The APK audit requires a nonempty runtime in each ABI containing DJL and the notice. No arbitrary native names are accepted. Existing model storage, safety gates, signing, and version 107 remain unchanged.

Run `python -B -m unittest discover -s scripts/tests -p test_fdroid_djl_runtime.py -v` (8 new tests and 12 inherited ONNX tests). These use ZIP fixtures, not compiled Android libraries. Android build and on-device inference remain to be verified. Install the new signed APK over the old one and run installed classifiers, including offline; save the report if unsuccessful. No need to reinstall model files. NDK NOTICE inclusion is not a complete license compliance assessment.
