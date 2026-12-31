plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.geverna.studio.engine"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    ndkVersion = "27.0.12077973"
    defaultConfig {
        minSdk = 31
        ndk { abiFilters += "arm64-v8a" }
        buildConfigField("boolean", "PLAY", "false")
        buildConfigField("boolean", "TRANSFER_JOB", "true")
        buildConfigField("String", "VERSION_NAME", "\"1.7.10\"")
        buildConfigField("int", "VERSION_CODE", "117")
        consumerProguardFiles("proguard-rules.pro")
        externalNativeBuild { cmake {
            arguments += listOf("-DANDROID_STL=c++_static", "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
        } }
    }
    externalNativeBuild { cmake {
        path = file("src/main/cpp/CMakeLists.txt")
        version = "3.22.1"
    } }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { disable += "MissingTranslation" }
    packaging {
        jniLibs.keepDebugSymbols += listOf("**/libstable_diffusion_core.so", "**/libace_*.so", "**/libyue_*.so", "**/libflash_*.so")
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    // Compose BOM 2026.11.01 gives material3 1.5.0, the first set here with Material 3
    // Expressive. The app shows it only with the "Material 3 style" switch on; with the
    // switch off the parts in ui/StudioControls.kt keep the violet look. A new BOM can
    // move either look: record every picture before and after it.
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    // ⭐ Prompt translation (Russian/Chinese → English) — Foxlet, built FROM SOURCE
    // into app/libs by tools/build_foxlet.sh and gitignored like jniLibs
    // (docs/TRANSLATE.md). A local AAR carries no dependency metadata, so its
    // coroutines dependency is declared here.
    compileOnly(files("libs/foxlet-classes.jar"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    // material3 brought these along until 1.4; 33 files draw with them.
    implementation("androidx.compose.material:material-icons-core")
    // Ã¢Å¡Â  material-icons-extended is deliberately ABSENT. It is thousands of
    // generated vector classes and costs ~55 MB of dex on its own (measured
    // above) whether or not a single icon is referenced. Add individual icons,
    // or the base `material-icons-core`, if one is actually needed.

    // â­ Tap to select (`docs/SEGMENTER.md`): SAM 2.1 on ORT's CPU build, as
    // DreamUI. NOT onnxruntime-android-qnn â€” QNN cannot create an HTP device on
    // this SoC through ORT, and the split graph costs 28 ms a tap on the CPU.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.29.0")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Ã¢Â­Â The inner loop of docs/UI.md: previews are the agent's cheap eyes, so
    // the tooling that renders them is a first-class dependency, not an extra.
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}

val verifyStudioInputs = tasks.register("verifyStudioInputs") {
    doLast {
        val kt = file("src/main/java/com/geverna/studio/engine")
        val jni = file("src/main/jniLibs/arm64-v8a")
        require(file("libs/foxlet-release.aar").isFile) { "Run scripts/ci/stage-studio-engine.sh first" }
        require(jni.resolve("libstable_diffusion_core.so").length() > 0) { "Studio native backend missing" }
        val root = projectDir.parentFile
        val fused = listOf("series", "series-gpu").flatMap { name ->
            val patches = com.geverna.studio.build.StagedLibs.listedPatches(root, File(root, "backend-patches/dit/$name"))
            com.geverna.studio.build.StagedLibs.fusedProblems(patches, File(kt, "BackendProcess.kt").readText()) +
                com.geverna.studio.build.StagedLibs.snapRefProblems(patches, com.geverna.studio.build.StagedLibs.kotlin(kt))
        }
        val problems = fused + com.geverna.studio.build.StagedLibs.ditProblems(File(kt, "DitEngine.kt").readText(), file("src/main/assets/ditlibs"), true) +
            com.geverna.studio.build.StagedLibs.musicProblems(File(kt, "music/MusicEngine.kt").readText(), jni)
        require(problems.isEmpty()) { problems.joinToString("\n") }
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(verifyStudioInputs) }
