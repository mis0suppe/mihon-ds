package tachiyomi.domain.release.interactor

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

class GetApplicationReleaseTest {

    private lateinit var getApplicationRelease: GetApplicationRelease
    private lateinit var releaseService: ReleaseService

    @BeforeEach
    fun beforeEach() {
        releaseService = mockk()

        getApplicationRelease = GetApplicationRelease(releaseService)
    }

    @Test
    fun `When has update but is nightly expect new update`() = runTest {
        val release = Release(
            "r2000",
            "info",
            "http://example.com/release_link",
            "http://example.com/release_link.apk",
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isFoss = false,
                isNightly = true,
                commitCount = 1000,
                versionName = "",
                repository = "test",
            ),
        )

        (result as GetApplicationRelease.Result.NewUpdate).release shouldBe GetApplicationRelease.Result.NewUpdate(
            release,
        ).release
    }

    @Test
    fun `When has update expect new update`() = runTest {
        val release = Release(
            "v2.0.0",
            "info",
            "http://example.com/release_link",
            "http://example.com/release_link.apk",
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isFoss = false,
                isNightly = false,
                commitCount = 0,
                versionName = "v1.0.0",
                repository = "test",
            ),
        )

        (result as GetApplicationRelease.Result.NewUpdate).release shouldBe GetApplicationRelease.Result.NewUpdate(
            release,
        ).release
    }

    @Test
    fun `When has no update expect no new update`() = runTest {
        val release = Release(
            "v1.0.0",
            "info",
            "http://example.com/release_link",
            "http://example.com/release_link.apk",
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isFoss = false,
                isNightly = false,
                commitCount = 0,
                versionName = "v2.0.0",
                repository = "test",
            ),
        )

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `Compares upstream version first and fork release second`() = runTest {
        listOf(
            Triple("0.1.6", "v0.21.3-ds.1", true),
            Triple("0.21.3-ds.1", "v0.21.3-ds.2", true),
            Triple("0.21.3-ds.9", "v0.21.3-ds.10", true),
            Triple("0.21.3-ds.2", "v0.21.4-ds.1", true),
            Triple("0.21.3", "v0.21.3-ds.1", true),
            Triple("0.21.3-ds.1", "v0.21.3-ds.1", false),
            Triple("0.21.3-ds.2", "v0.21.3-ds.1", false),
            Triple("0.21.4-ds.1", "v0.21.3-ds.7", false),
            Triple("0.21.3-ds.1", "v0.1.6", false),
            Triple("0.21.3-ds.1", "v0.21.3", false),
            Triple("0.21.3-ds.1-7900", "v0.21.3-ds.1", false),
            Triple("0.21.3-ds.1", "unknown", false),
        ).forEach { (installed, latest, expected) ->
            withClue("$installed -> $latest") {
                coEvery { releaseService.latest(any()) } returns Release(
                    latest,
                    "info",
                    "http://example.com/release_link",
                    "http://example.com/release_link.apk",
                )

                val result = getApplicationRelease.await(
                    GetApplicationRelease.Arguments(
                        isFoss = false,
                        isNightly = false,
                        commitCount = 0,
                        versionName = installed,
                        repository = "test",
                    ),
                )

                (result is GetApplicationRelease.Result.NewUpdate) shouldBe expected
            }
        }
    }
}
