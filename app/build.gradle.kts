import com.android.build.api.variant.BuildConfigField
import java.io.File
import java.net.URI
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    alias(libs.plugins.aboutlibraries.android)
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val apiBaseUrl = providers.gradleProperty("kirakira.apiBaseUrl")
    .orElse("https://rosales.kirakira.moe/").get().trim().let { it.trimEnd('/') + "/" }
val apiUri = URI(apiBaseUrl)
require(apiUri.scheme == "https" && !apiUri.host.isNullOrBlank() && apiUri.userInfo == null &&
    apiUri.query == null && apiUri.fragment == null) {
    "kirakira.apiBaseUrl must be an HTTPS URL without credentials, query, or fragment"
}
val imageDeliveryBaseUrl = when (providers.gradleProperty("kirakira.imageProvider").orElse("cloudflare-prod").get()) {
    "cloudflare-prod" -> "https://kirafile.com/cdn-cgi/imagedelivery/Gyz90amG54C4b_dtJiRpYg/"
    "cloudflare-stg" -> "https://kirakira-image.starcitizen.rip/cdn-cgi/imagedelivery/nLUFLrrgVwzQdEx8eL5BaA/"
    else -> error("kirakira.imageProvider must be cloudflare-prod or cloudflare-stg")
}

val appVersionName = "0.6"
val distributionVersionCode = providers.gradleProperty("kirakira.distributionVersionCode").map { it.toInt() }
val ciRunNumber = providers.gradleProperty("kirakira.ciRunNumber").map { it.toInt() }
val releaseVersionName = providers.gradleProperty("kirakira.releaseVersionName")
// Builds for stores that forbid self-updating (Google Play) pass false to drop the updater and its permission.
val selfUpdate = providers.gradleProperty("kirakira.selfUpdate").orElse("true").map { it.toBooleanStrict() }

android {
    namespace = "moe.kirakira"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "moe.kirakira"
        minSdk = 27
        targetSdk = 37
        versionCode = 3
        versionName = appVersionName
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "IMAGE_DELIVERY_BASE_URL", "\"$imageDeliveryBaseUrl\"")
        buildConfigField("boolean", "SYSTEM_CREDENTIALS_ENABLED", (apiBaseUrl == "https://rosales.kirakira.moe/").toString())
        // Only signed distribution builds can update in place; see onVariants below.
        buildConfigField("String", "UPDATE_CHANNEL", "\"none\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
        create("performance") {
            initWith(getByName("release"))
            isDebuggable = false
            isProfileable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            optimization {
                enable = true
            }
            buildConfigField("boolean", "SYSTEM_CREDENTIALS_ENABLED", "false")
        }
        // Baseline Profile generation installs these plugin-created variants; release stays unsigned.
        matching { it.name.startsWith("nonMinified") || it.name.startsWith("benchmark") }.configureEach {
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    // Vendored Number Flow sources; see third_party/number-flow/README.md.
    sourceSets.getByName("main").kotlin.directories.add(rootProject.file("third_party/number-flow/src").path)
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

androidComponents {
    // The Baseline Profile plugin copies release's optimization block into the build types it records
    // with; profiles must be recorded against unobfuscated names, so turn R8 off after it runs.
    finalizeDsl { android ->
        android.buildTypes.matching { it.name.startsWith("nonMinified") }.configureEach {
            optimization {
                enable = false
            }
        }
    }
    onVariants(selector().withBuildType("release")) { variant ->
        val output = variant.outputs.single()
        require(!(ciRunNumber.isPresent && releaseVersionName.isPresent)) {
            "kirakira.ciRunNumber and kirakira.releaseVersionName cannot be used together"
        }
        distributionVersionCode.orNull?.let { output.versionCode.set(it) }
        ciRunNumber.orNull?.let { output.versionName.set("$appVersionName-ci.$it") }
        releaseVersionName.orNull?.let {
            require(Regex("""\d+\.\d+(\.\d+)?""").matches(it)) { "kirakira.releaseVersionName must be a numeric version" }
            output.versionName.set(it)
        }
        output.outputFileName.set(output.versionName.map { "KIRAKIRA-$it-release.apk" })
        val updateChannel = when {
            !selfUpdate.get() -> null
            releaseVersionName.isPresent -> "stable"
            ciRunNumber.isPresent -> "ci"
            else -> null
        }
        if (updateChannel != null) {
            variant.buildConfigFields?.put("UPDATE_CHANNEL", BuildConfigField("String", "\"$updateChannel\"", null))
            variant.sources.manifests.addStaticManifestFile("src/updater/AndroidManifest.xml")
        }
    }
    onVariants { variant ->
        val generateGalleryIcons = tasks.register(
            "generate${variant.name.replaceFirstChar(Char::uppercase)}GalleryIcons",
            GenerateGalleryIconsTask::class.java,
        ) {
            drawableFiles.from(
                fileTree("src/main/res/drawable") {
                    include("ic_icon_*.xml", "ic_custom_*.xml", "ic_symbol_*.xml")
                },
            )
            kotlinSourceFiles.from(
                fileTree("src/main/kotlin") {
                    include("**/*.kt")
                    exclude("moe/kirakira/feature/gallery/**")
                },
            )
            xmlSourceFiles.from(
                fileTree("src/main/res") {
                    include("**/*.xml")
                },
                file("src/main/AndroidManifest.xml"),
                fileTree("src/updater") {
                    include("**/*.xml")
                },
            )
        }
        checkNotNull(variant.sources.kotlin) {
            "Kotlin source directories unavailable for variant ${variant.name}"
        }.addGeneratedSourceDirectory(
            generateGalleryIcons,
            GenerateGalleryIconsTask::outputDir,
        )
    }
}

dependencies {
    // Compose and Material
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.adaptive.core)
    implementation(libs.androidx.compose.material)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // AndroidX platform, lifecycle and navigation
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    // Network and serialization
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    // Media playback
    implementation(libs.media3.database)
    implementation(libs.media3.datasource)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.ui.compose)

    // Images
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.image.cropper)
    implementation(libs.telephoto.coil3)

    // UI utilities
    implementation(libs.aboutlibraries.compose.m3)
    implementation(libs.compose.colorpicker)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.material.kolor)
    implementation(libs.zxing.core)

    // Local JVM tests (src/test)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // Instrumented tests (src/androidTest)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

baselineProfile {
    // One committed profile serves release and performance; normal builds never start generation.
    mergeIntoMain = true
    automaticGenerationDuringBuild = false
}

aboutLibraries {
    collect {
        configPath = rootProject.file("third_party/aboutlibraries")
        includePlatform = false
        fetchRemoteLicense = false
        fetchRemoteFunding = false
    }
}

@CacheableTask
abstract class GenerateGalleryIconsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val drawableFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val kotlinSourceFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val xmlSourceFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val available = drawableFiles.files
            .asSequence()
            .filter(File::isFile)
            .mapTo(linkedSetOf()) { it.nameWithoutExtension }

        val referenced = linkedSetOf<String>()
        kotlinSourceFiles.files
            .asSequence()
            .filter(File::isFile)
            .forEach { file ->
                val text = file.readText()
                KotlinIconReferencePattern.findAll(text).forEach { match ->
                    val name = match.groupValues[1]
                    if (name.isNotEmpty()) referenced += name
                }
            }
        xmlSourceFiles.files
            .asSequence()
            .filter(File::isFile)
            .forEach { file ->
                val text = file.readText()
                XmlIconReferencePattern.findAll(text).forEach { match ->
                    val name = match.groupValues[1]
                    if (name.isNotEmpty()) referenced += name
                }
            }

        val icons = (referenced intersect available).sorted()
        val outputFile = outputDir.file("moe/kirakira/feature/gallery/GeneratedGalleryIcons.kt").get().asFile
        outputFile.parentFile.mkdirs()
        outputFile.writeText(
            buildString {
                appendLine("package moe.kirakira.feature.gallery")
                appendLine()
                if (icons.isEmpty()) {
                    appendLine("internal val GalleryIconResIds: IntArray = intArrayOf()")
                } else {
                    appendLine("import moe.kirakira.R")
                    appendLine()
                    appendLine("internal val GalleryIconResIds: IntArray = intArrayOf(")
                    icons.forEach { name ->
                        appendLine("    R.drawable.$name,")
                    }
                    appendLine(")")
                }
            },
        )
    }

    private companion object {
        private val KotlinIconReferencePattern = Regex(
            "\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\])*\"|/\\*[\\s\\S]*?\\*/|//[^\\n]*|\\bR\\.drawable\\.(ic_(?:icon|custom|symbol)_[a-z0-9_]+)\\b",
        )
        private val XmlIconReferencePattern = Regex(
            "<!--[\\s\\S]*?-->|@drawable/(ic_(?:icon|custom|symbol)_[a-z0-9_]+)\\b",
        )
    }
}
