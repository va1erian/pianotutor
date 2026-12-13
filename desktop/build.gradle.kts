import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Windows desktop app: window, Java Sound audio output, javax.sound.midi input, file storage, packaging.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":ui"))
    // Only the Skiko native library of the machine that builds (Windows x64 on a Windows runner).
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
}

// CI passes -PversionName=<tag without v>; installers need a plain MAJOR.MINOR.BUILD version.
val appVersion = ((findProperty("versionName") as String?) ?: "1.0.0")
    .takeIf { Regex("""\d+\.\d+\.\d+""").matches(it) } ?: "1.0.0"

compose.desktop {
    application {
        mainClass = "com.pianotutor.desktop.MainKt"
        buildTypes.release.proguard {
            // The plugin's default ProGuard cannot read JDK 25 class files.
            version.set("7.8.2")
            // Size: rename classes to short names and ship one jar instead of fifty.
            obfuscate.set(true)
            joinOutputJars.set(true)
        }
        // Skiko loads its native library; without this JDK 24+ prints a warning and later JDKs will refuse.
        jvmArgs += "--enable-native-access=ALL-UNNAMED"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "PianoTutor"
            packageVersion = appVersion
            description = "Piano Tutor"
            windows {
                menuGroup = "Piano Tutor"
                // Keeps upgrades in place across versions; do not change.
                upgradeUuid = "7c0f6f0e-5a41-4b0e-9d59-2f1f4f0c9a31"
            }
        }
    }
}

// Size, optional (-PcompressRuntime): the plugin runs jlink without compression, which leaves a 52 MB `modules`
// file. Re-linking with zip-9 makes the *installed* app about 30 MB smaller, but an already compressed runtime
// packs badly, so the installer gets bigger. Leave it off for the smallest download.
if (providers.gradleProperty("compressRuntime").isPresent) {
    val runtimeModules = listOf("java.base", "java.desktop", "java.logging")
    tasks.matching { it.name == "createRuntimeImage" }.configureEach {
        val runtimeDir = layout.buildDirectory.dir("compose/tmp/main/runtime")
        val jlink = File(System.getProperty("java.home"), "bin/jlink.exe")
        inputs.property("compressedRuntimeModules", runtimeModules)
        doLast {
            val out = runtimeDir.get().asFile
            check(out.deleteRecursively()) { "Could not replace $out" }
            val command = listOf(
                jlink.path, "--add-modules", runtimeModules.joinToString(","),
                "--compress", "zip-9", "--strip-debug", "--no-header-files", "--no-man-pages", "--strip-native-commands",
                "--output", out.path,
            )
            val exit = ProcessBuilder(command).inheritIO().start().waitFor()
            check(exit == 0) { "jlink failed with exit code $exit" }
        }
    }
}

// Smallest download: one setup .exe made by Inno Setup (LZMA2) from the release app image.
// The compiler is taken from -Piscc=<path>, the ISCC environment variable, or the usual install folders.
tasks.register("packageReleaseSetupExe") {
    group = "compose desktop"
    description = "Builds a single-file LZMA installer with Inno Setup."
    dependsOn("createReleaseDistributable")
    val appDir = layout.buildDirectory.dir("compose/binaries/main-release/app/PianoTutor")
    val outDir = layout.buildDirectory.dir("compose/binaries/main-release/setup")
    val script = layout.projectDirectory.file("installer.iss")
    val version = appVersion
    val configured = providers.gradleProperty("iscc").orElse(providers.environmentVariable("ISCC"))
    inputs.dir(appDir)
    inputs.file(script)
    outputs.dir(outDir)
    doLast {
        val candidates = listOfNotNull(configured.orNull) + listOf("ProgramFiles", "ProgramFiles(x86)")
            .mapNotNull { System.getenv(it) }
            .flatMap { root -> listOf("Inno Setup 7", "Inno Setup 6").map { "$root\\$it\\ISCC.exe" } }
        val iscc = candidates.map(::File).firstOrNull { it.isFile }
            ?: error("Inno Setup compiler (ISCC.exe) not found. Install Inno Setup or pass -Piscc=<path to ISCC.exe>.")
        val command = listOf(
            iscc.path, "/Qp", "/DAppVersion=$version", "/DAppDir=${appDir.get().asFile}", "/DOutDir=${outDir.get().asFile}",
            script.asFile.path,
        )
        val exit = ProcessBuilder(command).inheritIO().start().waitFor()
        check(exit == 0) { "ISCC failed with exit code $exit" }
    }
}
