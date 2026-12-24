import java.io.FileInputStream
import java.io.FileOutputStream
import java.math.BigDecimal
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.gradle.internal.os.OperatingSystem
import java.util.Properties

plugins {
    id("com.android.application")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
    jacoco
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties()
if (versionPropsFile.exists()) {
    versionProps.load(FileInputStream(versionPropsFile))
} else {
    versionProps.setProperty("versionCode", "1")
    versionProps.setProperty("versionName", "1.0")
    versionProps.store(FileOutputStream(versionPropsFile), null)
}
val versionCodeValue = versionProps.getProperty("versionCode")?.toIntOrNull() ?: 1
val versionNameValue = versionProps.getProperty("versionName") ?: "1.0"
val playIntegrityCloudProjectNumber =
    (findProperty("playIntegrityCloudProjectNumber") as String?)
        ?.trim()
        ?.ifBlank { "0" }
        ?: "0"

val keystorePropsFile = rootProject.file("secrets/keystore.properties")
val keystoreProps = Properties()
if (keystorePropsFile.exists()) {
    keystoreProps.load(FileInputStream(keystorePropsFile))
}

android {
    namespace = "com.androidircx.nulvex"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.androidircx.nulvex"
        minSdk = 26
        targetSdk = 36
        versionCode = versionCodeValue
        versionName = versionNameValue
        buildConfigField("long", "PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER", "${playIntegrityCloudProjectNumber}L")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps["storeFile"] as String)
                storePassword = keystoreProps["storePassword"] as String
                keyAlias = keystoreProps["keyAlias"] as String
                keyPassword = keystoreProps["keyPassword"] as String
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                // Upload native debug symbols to Play Console for readable crash reports.
                // SYMBOL_TABLE = function names only (smaller); FULL = + line numbers.
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            if (keystoreProps.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/LICENSE-notice.md"
            excludes += "META-INF/NOTICE.md"
        }
    }
}

tasks.register("incrementVersionCode") {
    // `-PskipVersionBump` → don't touch version.properties at all (rebuild same version).
    onlyIf { !project.hasProperty("skipVersionBump") }
    doLast {
        // Bump versionCode (always increments: 7 → 8 → 9 …)
        val nextCode = (versionProps.getProperty("versionCode")?.toIntOrNull() ?: 1) + 1
        versionProps.setProperty("versionCode", nextCode.toString())

        // `-PskipVersionNameBump` → bump versionCode only, keep versionName unchanged.
        // Otherwise bump versionName patch segment (1.02 → 1.03, 1.09 → 1.10, 1.99 → 2.00).
        if (!project.hasProperty("skipVersionNameBump")) {
            val currentName = versionProps.getProperty("versionName") ?: "1.00"
            val parts = currentName.split(".")
            val major = parts.getOrNull(0)?.toIntOrNull() ?: 1
            val patch = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val nextPatch = patch + 1
            val nextName = if (nextPatch > 99) "${major + 1}.00" else "$major.${nextPatch.toString().padStart(2, '0')}"
            versionProps.setProperty("versionName", nextName)
        }

        versionProps.store(FileOutputStream(versionPropsFile), null)
    }
}

tasks.matching { it.name == "bundleRelease" }.configureEach {
    dependsOn("incrementVersionCode")
}

jacoco {
    toolVersion = "0.8.12"
}

val jacocoDebugExec = layout.buildDirectory.file("jacoco/testDebugUnitTest.exec")
val jacocoDebugAltExec = layout.buildDirectory.file(
    "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
)
val jacocoAndroidTestEcTree = layout.buildDirectory.dir("outputs/code_coverage").map { dir ->
    fileTree(dir) {
        include("**/*.ec")
    }
}
val debugKotlinClassesDir = layout.buildDirectory.dir(
    "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
)
val debugJavaClassesDir = layout.buildDirectory.dir(
    "intermediates/javac/debug/compileDebugJavaWithJavac/classes"
)

tasks.register<JacocoReport>("jacocoDebugUnitTestReport") {
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }

    val excludes = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "android/**/*.*",
        "**/*\$Lambda$*.*",
        "**/*Companion*.*"
    )

    classDirectories.setFrom(
        files(
            fileTree(debugKotlinClassesDir) { exclude(excludes) },
            fileTree(debugJavaClassesDir) { exclude(excludes) }
        )
    )
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(files(jacocoDebugExec, jacocoDebugAltExec))
}

tasks.register<JacocoCoverageVerification>("jacocoDebugUnitTestCoverageVerification") {
    dependsOn("testDebugUnitTest")
    dependsOn("jacocoDebugUnitTestReport")

    val excludes = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "android/**/*.*",
        "**/*\$Lambda$*.*",
        "**/*Companion*.*"
    )

    classDirectories.setFrom(
        files(
            fileTree(debugKotlinClassesDir) { exclude(excludes) },
            fileTree(debugJavaClassesDir) { exclude(excludes) }
        )
    )
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(files(jacocoDebugExec, jacocoDebugAltExec))

    val minimumLineCoverage = (findProperty("coverage.minimum.line") as String?) ?: "0.10"

    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = BigDecimal(minimumLineCoverage)
            }
        }
    }
}

tasks.register<JacocoCoverageVerification>("jacocoCore100CoverageVerification") {
    dependsOn("testDebugUnitTest")
    dependsOn("jacocoDebugUnitTestReport")

    val excludes = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "android/**/*.*",
        "**/*\$Lambda$*.*",
        "**/*Companion*.*"
    )

    val coreIncludes = listOf(
        "**/com/androidircx/nulvex/crypto/XChaCha20Poly1305NoteCrypto.class",
        "**/com/androidircx/nulvex/security/Hkdf.class",
        "**/com/androidircx/nulvex/security/VaultKeyManager.class",
        "**/com/androidircx/nulvex/data/Note.class",
        "**/com/androidircx/nulvex/data/NotePayloadCodec.class",
        "**/com/androidircx/nulvex/data/SelfDestructService.class",
        "**/com/androidircx/nulvex/billing/PlayBillingProducts.class",
        "**/com/androidircx/nulvex/i18n/AppLocaleResolverKt.class"
    )

    classDirectories.setFrom(
        files(
            fileTree(debugKotlinClassesDir) {
                exclude(excludes)
                include(coreIncludes)
            },
            fileTree(debugJavaClassesDir) {
                exclude(excludes)
                include(coreIncludes)
            }
        )
    )
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(files(jacocoDebugExec, jacocoDebugAltExec))

    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = BigDecimal("1.00")
            }
        }
    }
}

tasks.register<JacocoReport>("jacocoDebugCombinedReport") {
    // Run both unit tests and instrumented tests before building merged report.
    // Requires a connected emulator/device for connectedDebugAndroidTest.
    dependsOn("testDebugUnitTest")
    dependsOn("connectedDebugAndroidTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }

    val excludes = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "android/**/*.*",
        "**/*\$Lambda$*.*",
        "**/*Companion*.*"
    )

    classDirectories.setFrom(
        files(
            fileTree(debugKotlinClassesDir) { exclude(excludes) },
            fileTree(debugJavaClassesDir) { exclude(excludes) }
        )
    )
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(
        files(
            jacocoDebugExec,
            jacocoDebugAltExec,
            jacocoAndroidTestEcTree
        )
    )
}

tasks.named("check") {
    dependsOn("jacocoDebugUnitTestCoverageVerification")
}

val txPullOnBuild = (findProperty("txPullOnBuild") as String?)?.toBoolean() ?: false

tasks.register<Exec>("transifexPushSources") {
    group = "localization"
    description = "Pushes source strings.xml to Transifex."
    if (OperatingSystem.current().isWindows) {
        commandLine(
            "powershell",
            "-NoProfile",
            "-ExecutionPolicy",
            "Bypass",
            "-File",
            "${rootProject.projectDir}/scripts/transifex/push_sources.ps1"
        )
    } else {
        commandLine("bash", "${rootProject.projectDir}/scripts/transifex/push_sources.sh")
    }
}

tasks.register<Exec>("transifexPullTranslations") {
    group = "localization"
    description = "Pulls translated strings.xml files from Transifex."
    if (OperatingSystem.current().isWindows) {
        commandLine(
            "powershell",
            "-NoProfile",
            "-ExecutionPolicy",
            "Bypass",
            "-File",
            "${rootProject.projectDir}/scripts/transifex/pull_translations.ps1"
        )
    } else {
        commandLine("bash", "${rootProject.projectDir}/scripts/transifex/pull_translations.sh")
    }
}

if (txPullOnBuild) {
    tasks.named("preBuild") {
        dependsOn("transifexPullTranslations")
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-analytics")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.sqlite)
    implementation(libs.sqlcipher)
    implementation(libs.argon2kt)
    implementation(libs.tink.android)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.security.crypto)
    implementation(libs.play.services.ads)
    implementation(libs.play.services.code.scanner)
    implementation(libs.play.integrity)
    implementation(libs.billing.ktx)
    implementation(libs.bouncycastle.bcprov)
    implementation(libs.bouncycastle.bcpg)
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation("org.json:json:20261213")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.work.testing)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
