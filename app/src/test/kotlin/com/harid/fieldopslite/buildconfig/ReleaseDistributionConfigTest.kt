package com.harid.fieldopslite.buildconfig

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Contract verification tests for Feature 011 release hardening, R8 optimization,
 * and secret-free externalized signing configuration (`FR-001`, `FR-003`, `FR-004`, `SC-003`).
 */
class ReleaseDistributionConfigTest {
    private val repoRoot: File by lazy {
        val workingDir = System.getProperty("user.dir") ?: "."
        generateSequence(File(workingDir).absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: error("Could not locate repository root from user.dir")
    }

    @Test
    fun `FR-003 SC-003 gitignore excludes release keystores and firebase config`() {
        val gitignore = File(repoRoot, ".gitignore").readText()
        val requiredPatterns =
            listOf(
                "google-services.json",
                "keystore.properties",
                "*.jks",
                "*.keystore",
                "*.p12",
            )
        requiredPatterns.forEach { pattern ->
            assertTrue(
                gitignore.lines().any { it.trim() == pattern || it.contains(pattern) },
                "Expected .gitignore to exclude $pattern",
            )
        }
    }

    @Test
    fun `FR-001 app build enables R8 code and resource optimization without disabling shrinking`() {
        val appGradle = File(repoRoot, "app/build.gradle.kts").readText()
        assertTrue(
            appGradle.contains("optimization") && appGradle.contains("enable = true"),
            "Expected release buildType to enable AGP optimization { enable = true }",
        )
        assertTrue(
            appGradle.contains("proguard-rules.pro"),
            "Expected release buildType to reference proguard-rules.pro",
        )
        assertFalse(
            appGradle.contains("isMinifyEnabled = false"),
            "Release buildType must no longer disable R8 minification",
        )
        assertTrue(
            appGradle.contains("versionCode = 1") && appGradle.contains("versionName = \"1.0\""),
            "Expected v1.0 baseline versionCode = 1 and versionName = \"1.0\"",
        )
    }

    @Test
    fun `FR-003 FR-004 app build resolves externalized signing safely with unsigned fallback`() {
        val appGradle = File(repoRoot, "app/build.gradle.kts").readText()
        val expectedEnvVars =
            listOf(
                "FIELDOPS_KEYSTORE_PATH",
                "FIELDOPS_KEYSTORE_PASSWORD",
                "FIELDOPS_KEY_ALIAS",
                "FIELDOPS_KEY_PASSWORD",
            )
        expectedEnvVars.forEach { envVar ->
            assertTrue(
                appGradle.contains(envVar),
                "Expected app/build.gradle.kts to read optional signing env var $envVar",
            )
        }
        assertTrue(
            appGradle.contains("keystore.properties"),
            "Expected app/build.gradle.kts to support optional untracked keystore.properties",
        )
    }

    @Test
    fun `FR-001 SC-004 proguard rules contain no blanket disables or package wildcards`() {
        val rules = File(repoRoot, "app/proguard-rules.pro").readText()
        val forbiddenDirectives =
            listOf(
                "-dontshrink",
                "-dontobfuscate",
                "-dontoptimize",
                "-keep class com.harid.fieldopslite.**",
                "-keep class androidx.**",
                "-keep class kotlinx.**",
                "-keep class kotlin.**",
            )
        forbiddenDirectives.forEach { forbidden ->
            assertFalse(
                rules.contains(forbidden),
                "Forbidden broad/disable ProGuard directive present: $forbidden",
            )
        }
    }
}
