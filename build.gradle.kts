// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
    val androidGradlePluginVersion = "9.3.1"
    val patchedBouncyCastleVersion = "1.87"
    val patchedNettyVersion = "4.2.22.Final"
    val patchedGuavaVersion = "33.8.0-jre"
    val bouncyCastleBuildscriptModules = setOf(
        "bcpkix-jdk18on",
        "bcprov-jdk18on",
        "bcutil-jdk18on"
    )

    dependencies {
        classpath("com.android.tools.build:gradle:$androidGradlePluginVersion") {
            exclude(group = "org.bouncycastle", module = "bcpkix-jdk18on")
            exclude(group = "org.bouncycastle", module = "bcprov-jdk18on")
            exclude(group = "org.bouncycastle", module = "bcutil-jdk18on")
        }
        classpath("org.bouncycastle:bcpkix-jdk18on:$patchedBouncyCastleVersion")
        classpath("org.bouncycastle:bcprov-jdk18on:$patchedBouncyCastleVersion")
        classpath("org.bouncycastle:bcutil-jdk18on:$patchedBouncyCastleVersion")
        classpath("com.google.gms:google-services:4.6.0")
        classpath("com.google.firebase:firebase-crashlytics-gradle:3.0.8")

        components {
            all {
                if (id.group != "org.bouncycastle") {
                    allVariants {
                        withDependencies {
                            if (any { it.group == "org.bouncycastle" && it.name in bouncyCastleBuildscriptModules }) {
                                removeAll { it.group == "org.bouncycastle" && it.name in bouncyCastleBuildscriptModules }
                                add("org.bouncycastle:bcpkix-jdk18on:$patchedBouncyCastleVersion")
                                add("org.bouncycastle:bcprov-jdk18on:$patchedBouncyCastleVersion")
                                add("org.bouncycastle:bcutil-jdk18on:$patchedBouncyCastleVersion")
                            }
                        }
                    }
                }
            }
        }
    }
    configurations.classpath {
        resolutionStrategy {
            force("org.bouncycastle:bcpkix-jdk18on:$patchedBouncyCastleVersion")
            force("org.bouncycastle:bcprov-jdk18on:$patchedBouncyCastleVersion")
            force("org.bouncycastle:bcutil-jdk18on:$patchedBouncyCastleVersion")
            force("com.google.guava:guava:$patchedGuavaVersion")
            force("io.netty:netty-buffer:$patchedNettyVersion")
            force("io.netty:netty-codec:$patchedNettyVersion")
            force("io.netty:netty-codec-compression:$patchedNettyVersion")
            force("io.netty:netty-codec-http:$patchedNettyVersion")
            force("io.netty:netty-codec-http2:$patchedNettyVersion")
            force("io.netty:netty-codec-socks:$patchedNettyVersion")
            force("io.netty:netty-common:$patchedNettyVersion")
            force("io.netty:netty-handler:$patchedNettyVersion")
            force("io.netty:netty-handler-proxy:$patchedNettyVersion")
            force("io.netty:netty-resolver:$patchedNettyVersion")
            force("io.netty:netty-transport:$patchedNettyVersion")
            force("io.netty:netty-transport-native-unix-common:$patchedNettyVersion")
        }
    }
}

plugins {
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

subprojects {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "io.netty") {
                useVersion("4.2.22.Final")
                because("Keep GitHub dependency graph and Gradle resolution on patched Netty versions")
            }
            if (requested.group == "com.google.guava" && requested.name == "guava") {
                // Build tools (lint, KSP, test platform) ask for -jre, the app for -android.
                useVersion(if (requested.version.orEmpty().endsWith("-android")) "33.8.0-android" else "33.8.0-jre")
                because("Keep build tool classpaths on patched Guava (CVE-2026-102554)")
            }
            if (requested.group == "org.bouncycastle") {
                useVersion("1.87")
                because("Keep androidLintTool and other tool classpaths on patched BouncyCastle (CVE-2025-14813)")
            }
            if (
                requested.group == "org.jetbrains.kotlinx" &&
                (requested.name == "kotlinx-coroutines-core" || requested.name == "kotlinx-coroutines-android")
            ) {
                useVersion("1.11.0")
                because("Align coroutines runtime UP to match kotlinx-coroutines-test 1.11.0 (never downgrade)")
            }
        }
    }

    plugins.withId("com.android.application") {
        dependencies {
            constraints {
                add("implementation", "com.google.protobuf:protobuf-java:4.37.1")
                add("implementation", "com.google.protobuf:protobuf-javalite:4.37.1")
                add("implementation", "com.google.protobuf:protobuf-kotlin:4.37.1")
                add("implementation", "com.google.protobuf:protobuf-kotlin-lite:4.37.1")
                add("implementation", "io.netty:netty-handler:4.2.22.Final")
                add("implementation", "io.netty:netty-codec-http2:4.2.22.Final")
                add("implementation", "io.netty:netty-codec-http:4.2.22.Final")
                add("implementation", "io.netty:netty-codec:4.2.22.Final")
                add("implementation", "io.netty:netty-common:4.2.22.Final")
                add("implementation", "org.jdom:jdom2:2.0.6.1")
                add("implementation", "org.bitbucket.b_c:jose4j:0.9.7")
                add("implementation", "org.apache.commons:commons-lang3:3.22.0")
                add("implementation", "org.apache.httpcomponents:httpclient:4.5.14")
                add("implementation", "com.google.guava:guava:33.8.0-android")
            }
        }
    }
}
