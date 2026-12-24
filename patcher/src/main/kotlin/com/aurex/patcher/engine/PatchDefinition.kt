package com.aurex.patcher.engine

import com.aurex.patcher.compat.ApkPackageMetadata
import com.aurex.patcher.compat.SupportedYoutubeBuild
import java.nio.file.Path

/** A version-scoped patch. Implementations may modify only the supplied private workspace. */
data class PatchDefinition(
    val id: String,
    val displayName: String,
    val description: String,
    val dependencies: Set<String> = emptySet(),
    val conflicts: Set<String> = emptySet(),
    val supportedBuilds: Set<SupportedYoutubeBuild>,
    val operation: PatchOperation,
) {
    init {
        require(ID_PATTERN.matches(id)) { "Invalid patch id: $id" }
        require(displayName.isNotBlank()) { "Patch display name must not be blank." }
        require(description.isNotBlank()) { "Patch description must not be blank." }
        require(id !in dependencies) { "A patch cannot depend on itself." }
        require(id !in conflicts) { "A patch cannot conflict with itself." }
    }

    companion object {
        private val ID_PATTERN = Regex("[a-z][a-z0-9-]{0,63}")
    }
}

fun interface PatchOperation {
    fun apply(context: PatchContext): PatchOperationResult
}

data class PatchContext(
    val inputApk: Path,
    val workspace: Path,
    val metadata: ApkPackageMetadata,
    val build: SupportedYoutubeBuild,
)

sealed interface PatchOperationResult {
    data object Applied : PatchOperationResult
    data class Skipped(val reason: String) : PatchOperationResult
    data class Failed(val reason: String) : PatchOperationResult
}
