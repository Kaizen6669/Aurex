package com.aurex.patcher.engine

import com.aurex.patcher.compat.ApkPackageMetadata
import com.aurex.patcher.compat.CompatibilityResult
import com.aurex.patcher.compat.CompatibilityRejection
import com.aurex.patcher.compat.SupportedYoutubeBuild
import com.aurex.patcher.compat.YoutubeCompatibilityPolicy
import java.nio.file.Files
import java.nio.file.Path

class PatchEngine(
    definitions: Collection<PatchDefinition>,
    private val compatibilityPolicy: YoutubeCompatibilityPolicy,
) {
    private val registry = definitions.associateBy(PatchDefinition::id)

    init {
        require(registry.size == definitions.size) { "Patch ids must be unique." }
    }

    fun plan(request: PatchRequest): PatchPlanResult {
        if (request.selectedPatchIds.isEmpty()) {
            return PatchPlanResult.Rejected(PatchPlanRejection.EMPTY_SELECTION)
        }
        if (!Files.isRegularFile(request.inputApk) || !Files.isReadable(request.inputApk)) {
            return PatchPlanResult.Rejected(PatchPlanRejection.INVALID_INPUT_APK)
        }
        if (!Files.isDirectory(request.workspace) || !Files.isWritable(request.workspace)) {
            return PatchPlanResult.Rejected(PatchPlanRejection.INVALID_WORKSPACE)
        }

        val build = when (val compatibility = compatibilityPolicy.evaluate(request.metadata)) {
            is CompatibilityResult.Supported -> compatibility.build
            is CompatibilityResult.Rejected -> {
                val reason = when (compatibility.reason) {
                    CompatibilityRejection.WRONG_PACKAGE -> PatchPlanRejection.WRONG_PACKAGE
                    CompatibilityRejection.INVALID_VERSION_METADATA -> PatchPlanRejection.INVALID_VERSION_METADATA
                    CompatibilityRejection.UNSUPPORTED_VERSION -> PatchPlanRejection.UNSUPPORTED_YOUTUBE_BUILD
                }
                return PatchPlanResult.Rejected(reason)
            }
        }

        val selected = linkedSetOf<String>()
        fun include(id: String): PatchPlanRejection? {
            val definition = registry[id] ?: return PatchPlanRejection.UNKNOWN_PATCH
            if (!selected.add(id)) return null
            for (dependency in definition.dependencies.sorted()) {
                val rejection = include(dependency)
                if (rejection != null) return rejection
            }
            return null
        }

        for (id in request.selectedPatchIds.sorted()) {
            val rejection = include(id)
            if (rejection != null) return PatchPlanResult.Rejected(rejection)
        }

        for (id in selected.sorted()) {
            val definition = registry.getValue(id)
            if (definition.supportedBuilds.isEmpty() || build !in definition.supportedBuilds) {
                return PatchPlanResult.Rejected(PatchPlanRejection.PATCH_NOT_SUPPORTED_ON_BUILD)
            }
            if (definition.conflicts.any { it in selected }) {
                return PatchPlanResult.Rejected(PatchPlanRejection.CONFLICTING_PATCHES)
            }
        }

        val ordered = mutableListOf<PatchDefinition>()
        val visiting = mutableSetOf<String>()
        val visited = mutableSetOf<String>()

        fun visit(id: String): Boolean {
            if (id in visited) return true
            if (!visiting.add(id)) return false
            for (dependency in registry.getValue(id).dependencies.sorted()) {
                if (!visit(dependency)) return false
            }
            visiting.remove(id)
            visited.add(id)
            ordered += registry.getValue(id)
            return true
        }

        for (id in selected.sorted()) {
            if (!visit(id)) return PatchPlanResult.Rejected(PatchPlanRejection.DEPENDENCY_CYCLE)
        }

        return PatchPlanResult.Ready(
            PatchPlan(build, ordered, request.inputApk, request.workspace, request.metadata)
        )
    }

    fun execute(request: PatchRequest): PatchRunReport {
        val plan = when (val result = plan(request)) {
            is PatchPlanResult.Rejected -> return PatchRunReport(result.reason, emptyList())
            is PatchPlanResult.Ready -> result.plan
        }

        val context = PatchContext(plan.inputApk, plan.workspace, plan.metadata, plan.build)
        val applied = mutableSetOf<String>()
        val outcomes = mutableListOf<PatchOutcome>()
        var halted = false

        for (patch in plan.orderedPatches) {
            if (halted || !patch.dependencies.all { it in applied }) {
                outcomes += PatchOutcome(patch.id, PatchOutcomeStatus.NOT_RUN, "A required patch did not complete.")
                continue
            }

            val result = try {
                patch.operation.apply(context)
            } catch (error: Exception) {
                PatchOperationResult.Failed(
                    error.message?.takeIf(String::isNotBlank) ?: "Patch operation failed unexpectedly."
                )
            }

            when (result) {
                PatchOperationResult.Applied -> {
                    applied += patch.id
                    outcomes += PatchOutcome(patch.id, PatchOutcomeStatus.APPLIED, null)
                }
                is PatchOperationResult.Skipped ->
                    outcomes += PatchOutcome(patch.id, PatchOutcomeStatus.SKIPPED, result.reason)
                is PatchOperationResult.Failed -> {
                    outcomes += PatchOutcome(patch.id, PatchOutcomeStatus.FAILED, result.reason)
                    halted = true
                }
            }
        }
        return PatchRunReport(null, outcomes)
    }
}

data class PatchRequest(
    val metadata: ApkPackageMetadata,
    val selectedPatchIds: Set<String>,
    val inputApk: Path,
    val workspace: Path,
)

data class PatchPlan(
    val build: SupportedYoutubeBuild,
    val orderedPatches: List<PatchDefinition>,
    val inputApk: Path,
    val workspace: Path,
    val metadata: ApkPackageMetadata,
)

sealed interface PatchPlanResult {
    data class Ready(val plan: PatchPlan) : PatchPlanResult
    data class Rejected(val reason: PatchPlanRejection) : PatchPlanResult
}

enum class PatchPlanRejection {
    EMPTY_SELECTION,
    INVALID_INPUT_APK,
    INVALID_WORKSPACE,
    WRONG_PACKAGE,
    INVALID_VERSION_METADATA,
    UNSUPPORTED_YOUTUBE_BUILD,
    UNKNOWN_PATCH,
    PATCH_NOT_SUPPORTED_ON_BUILD,
    CONFLICTING_PATCHES,
    DEPENDENCY_CYCLE,
}

data class PatchOutcome(
    val patchId: String,
    val status: PatchOutcomeStatus,
    val message: String?,
)

enum class PatchOutcomeStatus {
    APPLIED,
    SKIPPED,
    FAILED,
    NOT_RUN,
}

data class PatchRunReport(
    val rejection: PatchPlanRejection?,
    val outcomes: List<PatchOutcome>,
) {
    val succeeded: Boolean
        get() = rejection == null && outcomes.isNotEmpty() &&
            outcomes.all { it.status == PatchOutcomeStatus.APPLIED }
}
