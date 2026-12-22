package com.harid.fieldopslite.buildconfig

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Contract tests for CI workflow runtime currency and `AGENTS.md` §4 stable-dependency policy
 * (`FR-001`–`FR-003`, `SC-001`, `SC-002`).
 */
class CiWorkflowToolingTest {
    private val repoRoot: File by lazy {
        val workingDir = System.getProperty("user.dir") ?: "."
        generateSequence(File(workingDir).absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: error("Could not locate repository root from user.dir")
    }

    @Test
    fun `FR-003 SC-002 android CI workflow uses Node 24 setup-node v6 with no Node 20 deprecation`() {
        val workflow = File(repoRoot, ".github/workflows/android-ci.yml").readText()
        assertTrue(
            workflow.contains("uses: actions/setup-node@v6"),
            "Expected CI workflow to upgrade actions/setup-node to @v6",
        )
        assertTrue(
            workflow.contains("node-version: '24'"),
            "Expected CI workflow to target Node.js 24",
        )
        assertFalse(
            workflow.contains("actions/setup-node@v4"),
            "Legacy actions/setup-node@v4 triggers Node 20 deprecation warnings",
        )
    }

    @Test
    fun `FR-002 CI workflow runs all required Android, release, UI, and Firestore rules checks`() {
        val workflow = File(repoRoot, ".github/workflows/android-ci.yml").readText()
        listOf(
            "assembleDebug",
            "assembleRelease",
            "bundleRelease",
            ":app:analyzeReleaseR8Config",
            "testDebugUnitTest",
            "lintDebug",
            "spotlessCheck",
            "connectedDebugAndroidTest",
            "firebase emulators:exec --only firestore",
        ).forEach { command ->
            assertTrue(workflow.contains(command), "Missing CI check: $command")
        }
    }

    @Test
    fun `FR-001 SC-001 version catalog defines only stable dependency and plugin versions`() {
        val tomlLines = File(repoRoot, "gradle/libs.versions.toml").readLines()
        val versionSectionLines = tomlLines.dropWhile { !it.trim().startsWith("[versions]") }
            .drop(1)
            .takeWhile { !it.trim().startsWith("[") }

        versionSectionLines.forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                val lower = trimmed.lowercase()
                assertFalse(
                    lower.contains("-alpha") || lower.contains("-beta") || lower.contains("-rc"),
                    "Pre-release version forbidden by AGENTS.md §4 found in catalog: $trimmed",
                )
            }
        }
    }
}
