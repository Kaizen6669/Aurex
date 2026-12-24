package com.aurex.patcher.engine

import com.aurex.patcher.compat.ApkPackageMetadata
import com.aurex.patcher.compat.SupportedYoutubeBuild
import com.aurex.patcher.compat.YoutubeCompatibilityPolicy
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PatchEngineTest {
    private val build = SupportedYoutubeBuild("20.10.38", 2010380000L)
    private val metadata = ApkPackageMetadata("com.google.android.youtube", build.versionName, build.versionCode)

    @Test
    fun plansDependenciesInDeterministicOrder() = withWorkspace { apk, workspace ->
        val engine = engine(patch("base"), patch("feature", dependencies = setOf("base")))
        val result = engine.plan(request(apk, workspace, setOf("feature")))
        val plan = assertIs<PatchPlanResult.Ready>(result).plan
        assertEquals(listOf("base", "feature"), plan.orderedPatches.map { it.id })
    }

    @Test
    fun rejectsUnknownPatch() = withWorkspace { apk, workspace ->
        val result = engine().plan(request(apk, workspace, setOf("missing")))
        assertEquals(PatchPlanRejection.UNKNOWN_PATCH, assertIs<PatchPlanResult.Rejected>(result).reason)
    }

    @Test
    fun rejectsConflictingPatches() = withWorkspace { apk, workspace ->
        val engine = engine(patch("first", conflicts = setOf("second")), patch("second"))
        val result = engine.plan(request(apk, workspace, setOf("first", "second")))
        assertEquals(PatchPlanRejection.CONFLICTING_PATCHES, assertIs<PatchPlanResult.Rejected>(result).reason)
    }

    @Test
    fun rejectsPatchUnsupportedOnBuild() = withWorkspace { apk, workspace ->
        val otherBuild = SupportedYoutubeBuild("20.11.39", 2011390000L)
        val definition = PatchDefinition(
            id = "only-new-build",
            displayName = "Only new build",
            description = "Test patch.",
            supportedBuilds = setOf(otherBuild),
            operation = PatchOperation { PatchOperationResult.Applied },
        )
        val result = engine(definition).plan(request(apk, workspace, setOf(definition.id)))
        assertEquals(
            PatchPlanRejection.PATCH_NOT_SUPPORTED_ON_BUILD,
            assertIs<PatchPlanResult.Rejected>(result).reason,
        )
    }

    @Test
    fun doesNotRunDependentWhenPrerequisiteSkips() = withWorkspace { apk, workspace ->
        val dependentRan = mutableListOf<Boolean>()
        val engine = engine(
            patch("base", operation = PatchOperation { PatchOperationResult.Skipped("Not applicable.") }),
            patch("feature", dependencies = setOf("base"), operation = PatchOperation {
                dependentRan += true
                PatchOperationResult.Applied
            }),
        )
        val report = engine.execute(request(apk, workspace, setOf("feature")))
        assertFalse(report.succeeded)
        assertTrue(dependentRan.isEmpty())
        assertEquals(
            listOf(PatchOutcomeStatus.SKIPPED, PatchOutcomeStatus.NOT_RUN),
            report.outcomes.map { it.status },
        )
    }

    @Test
    fun haltsAfterPatchFailure() = withWorkspace { apk, workspace ->
        val laterRan = mutableListOf<Boolean>()
        val engine = engine(
            patch("first", operation = PatchOperation { PatchOperationResult.Failed("broken") }),
            patch("second", operation = PatchOperation {
                laterRan += true
                PatchOperationResult.Applied
            }),
        )
        val report = engine.execute(request(apk, workspace, setOf("first", "second")))
        assertFalse(report.succeeded)
        assertTrue(laterRan.isEmpty())
        assertEquals(PatchOutcomeStatus.FAILED, report.outcomes.first().status)
        assertEquals(PatchOutcomeStatus.NOT_RUN, report.outcomes.last().status)
    }

    private fun engine(vararg definitions: PatchDefinition) = PatchEngine(
        definitions = definitions.toList(),
        compatibilityPolicy = YoutubeCompatibilityPolicy(setOf(build)),
    )

    private fun patch(
        id: String,
        dependencies: Set<String> = emptySet(),
        conflicts: Set<String> = emptySet(),
        operation: PatchOperation = PatchOperation { PatchOperationResult.Applied },
    ) = PatchDefinition(
        id = id,
        displayName = id,
        description = "Test patch $id.",
        dependencies = dependencies,
        conflicts = conflicts,
        supportedBuilds = setOf(build),
        operation = operation,
    )

    private fun request(apk: java.nio.file.Path, workspace: java.nio.file.Path, ids: Set<String>) =
        PatchRequest(metadata, ids, apk, workspace)

    private inline fun withWorkspace(block: (java.nio.file.Path, java.nio.file.Path) -> Unit) {
        val root = Files.createTempDirectory("aurex-patcher-test")
        try {
            val apk = Files.write(root.resolve("input.apk"), byteArrayOf(1, 2, 3))
            val workspace = Files.createDirectory(root.resolve("workspace"))
            block(apk, workspace)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
