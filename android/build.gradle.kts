plugins {
    id("com.android.application")
}

// The source archive has no .git directory; its manifest supplies these values.
val sourceRevision = providers.gradleProperty("ravenSourceRevision").orElse(providers.exec {
    commandLine("git", "rev-parse", "HEAD")
}.standardOutput.asText.map { it.trim() }).map {
    require(it.matches(Regex("[a-fA-F0-9]{40}"))) { "Invalid source revision" }
    it
}
val sourceModified = providers.gradleProperty("ravenSourceModified").map {
    it.toBooleanStrict()
}.orElse(providers.exec {
    commandLine("git", "diff", "--quiet", "HEAD", "--")
    isIgnoreExitValue = true
}.result.map { it.exitValue != 0 })

// The app's one version, x.y.z, set in gradle.properties: the Release tag
// vX.Y.Z must equal it. Its code orders the updates, major·10000 + minor·100
// + patch, so the minor and the patch stay below 100.
val appVersion = providers.gradleProperty("ravenemuVersion").get().also {
    require(Regex("""(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)""").matches(it)) {
        "ravenemuVersion must be x.y.z, minor and patch below 100: $it"
    }
}
val appVersionCode = appVersion.split('.').map(String::toInt).let { (major, minor, patch) ->
    major * 10000 + minor * 100 + patch
}

// The Google Drive choice of the cloud saves, shown once RavenEmu's Google
// project declares the app (GOOGLE_DRIVE.md): without it, Google refuses.
val googleDrive = providers.gradleProperty("ravenemuGoogleDrive").map { it.toBooleanStrict() }.orElse(false)

// Resolve the test SDK through Gradle, also on read-only CI user homes.
val robolectricSdks by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
val prepareRobolectricSdks by tasks.registering(Sync::class) {
    from(robolectricSdks)
    into(layout.buildDirectory.dir("robolectric-sdk"))
}
tasks.withType<Test>().configureEach {
    dependsOn(prepareRobolectricSdks)
    inputs.files(robolectricSdks).withPropertyName("robolectricSdks")
    // A failing test shows its whole stack trace in the CI log.
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir",
        layout.buildDirectory.dir("robolectric-sdk").get().asFile.absolutePath)
}

android {
    namespace = "com.ravenemu.app"
    compileSdk = 37

    defaultConfig {
        // The published app, "RavenEmu". The Debug build is com.ravenemu.dev,
        // "RavenEmu Dev", installed beside it. Neither replaces the retired
        // beta com.ravenemu.preview, nor reads its data.
        applicationId = "com.ravenemu"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersion
        manifestPlaceholders["appLabel"] = "RavenEmu"
        buildConfigField("String", "SOURCE_REVISION", "\"${sourceRevision.get()}\"")
        buildConfigField("boolean", "SOURCE_MODIFIED", sourceModified.get().toString())
        buildConfigField("boolean", "GOOGLE_DRIVE", googleDrive.get().toString())

        ndk {
            abiFilters += listOf("arm64-v8a")
        }
        externalNativeBuild {
            cmake {
                providers.gradleProperty("ravenCoreSource").orNull?.let {
                    arguments += "-DFETCHCONTENT_SOURCE_DIR_RAVENCORE=${rootProject.file(it).absolutePath}"
                }
                providers.gradleProperty("ravenRcheevosSource").orNull?.let {
                    arguments += "-DFETCHCONTENT_SOURCE_DIR_RCHEEVOS=${rootProject.file(it).absolutePath}"
                }
                // RavenCore's four Libretro cores: the Game Boy Color, which
                // runs the Game Boy's games too, the Game Boy Advance, the
                // Nintendo DS and the Nintendo 64.
                targets += listOf("raven_android", "ravenemu_gbc_libretro", "ravenemu_gba_libretro",
                    "ravenemu_nds_libretro", "ravenemu_n64_libretro")
            }
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            manifestPlaceholders["appLabel"] = "RavenEmu Dev"
        }
    }
    // The shared cores need to be unpacked as files for dlopen(path).
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// Settings → À propos reads the repository's own TERMS.md and PRIVACY.md,
// copied into the APK's assets (legal/) at build time as the beta embeds
// them: one source of truth, never a hand-kept copy that could drift from
// what GitHub publishes.
abstract class LegalDocuments : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val documents: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = outputDirectory.get().asFile.resolve("legal")
        target.deleteRecursively()
        target.mkdirs()
        for (document in documents.files) document.copyTo(target.resolve(document.name), overwrite = true)
    }
}
val legalDocuments by tasks.registering(LegalDocuments::class) {
    documents.from(rootProject.file("TERMS.md"), rootProject.file("PRIVACY.md"))
}
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(legalDocuments, LegalDocuments::outputDirectory)
    }
}

dependencies {
    implementation(libs.material)
    implementation(libs.play.services.auth)
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric.core)
    robolectricSdks(libs.robolectric.sdk)
}

// Include the published sources, metadata and unmodified resource containers
// of the actual runtime libraries beside the native preview's source bundle.
// Google Play services (com.google.android.gms) are published by Google
// without sources, under the Android SDK License: their POM and binary are
// kept, and DEPENDENCIES.tsv says "-" for their sources
// (legal/attributions/google-play-services.md).
tasks.register("collectDebugCorrespondingSources") {
    val destination = layout.buildDirectory.dir("corresponding-sources")
    inputs.files(configurations.named("debugRuntimeClasspath"))
    outputs.dir(destination)
    doLast {
        val directory = destination.get().asFile
        directory.mkdirs()
        val modules = configurations.getByName("debugRuntimeClasspath")
            .resolvedConfiguration.resolvedArtifacts
            .distinctBy { it.moduleVersion.id }
            .sortedBy { it.moduleVersion.id.toString() }
        val rows = mutableListOf("coordinate\tsources\tpom\tbinary")
        for (artifact in modules) {
            val id = artifact.moduleVersion.id
            val coordinate = "${id.group}:${id.name}:${id.version}"
            val prefix = "${id.group}_${id.name}_${id.version}"
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
            fun resolve(suffix: String): java.io.File {
                val dependency = dependencies.create("$coordinate$suffix")
                val configuration = configurations.detachedConfiguration(dependency)
                configuration.isTransitive = false
                return configuration.singleFile
            }
            val binaryOnly = id.group == "com.google.android.gms"
            val pom = resolve("@pom")
            val sourceName = if (binaryOnly) "-" else "$prefix-sources.jar"
            val pomName = "$prefix.pom"
            val binaryName = "$prefix.${artifact.file.extension}"
            if (!binaryOnly) resolve(":sources@jar").copyTo(directory.resolve(sourceName), overwrite = true)
            pom.copyTo(directory.resolve(pomName), overwrite = true)
            artifact.file.copyTo(directory.resolve(binaryName), overwrite = true)
            rows.add("$coordinate\t$sourceName\t$pomName\t$binaryName")
        }
        directory.resolve("DEPENDENCIES.tsv").writeText(rows.joinToString("\n", postfix = "\n"))
        logger.lifecycle("Collected source artifacts for ${modules.size} runtime libraries")
    }
}
