package tachiyomi.domain.release.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

@Inject
class GetApplicationRelease(
    private val service: ReleaseService,
) {
    suspend fun await(arguments: Arguments): Result {
        val release = service.latest(arguments) ?: return Result.NoNewUpdate

        // Check if latest version is different from current version
        val isNewVersion = isNewVersion(
            arguments.isNightly,
            arguments.commitCount,
            arguments.versionName,
            release.version,
        )
        return when {
            isNewVersion -> Result.NewUpdate(release)
            else -> Result.NoNewUpdate
        }
    }

    private fun isNewVersion(
        isNightly: Boolean,
        commitCount: Int,
        versionName: String,
        versionTag: String,
    ): Boolean {
        return if (isNightly) {
            // Nightly builds: based on releases in "mihonapp/mihon-preview" repo
            // tagged as something like "r1234"
            versionTag.replace("[^\\d]".toRegex(), "").toInt() > commitCount
        } else {
            // Release builds: based on releases in "mis0suppe/mihon-ds" repo
            // tagged as something like "v0.21.3-ds.1" (upstream version, then fork release)
            val newVersion = parseVersion(versionTag) ?: return false
            val oldVersion = parseVersion(versionName) ?: return false

            newVersion.zip(oldVersion)
                .firstOrNull { (new, old) -> new != old }
                ?.let { (new, old) -> new > old }
                ?: false
        }
    }

    private fun parseVersion(version: String): List<Int>? {
        return VERSION_REGEX.find(version)
            ?.groupValues
            ?.drop(1)
            ?.map { it.toIntOrNull() ?: 0 }
    }

    data class Arguments(
        val isFoss: Boolean,
        val isNightly: Boolean,
        val commitCount: Int,
        val versionName: String,
        val repository: String,
        val forceCheck: Boolean = false,
    )

    sealed interface Result {
        data class NewUpdate(val release: Release) : Result
        data object NoNewUpdate : Result
        data object OsTooOld : Result
    }

    companion object {
        private val VERSION_REGEX = """^v?(\d+)\.(\d+)\.(\d+)(?:-ds\.(\d+))?""".toRegex()
    }
}
