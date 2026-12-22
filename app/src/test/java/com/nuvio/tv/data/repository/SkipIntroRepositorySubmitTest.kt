package com.nuvio.tv.data.repository

import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.local.AnimeSkipSettingsDataStore
import com.nuvio.tv.data.local.IntroDbSettingsDataStore
import com.nuvio.tv.data.remote.api.AniSkipApi
import com.nuvio.tv.data.remote.api.AnimeSkipApi
import com.nuvio.tv.data.remote.api.IntroDbApi
import com.nuvio.tv.data.remote.api.IntroDbEmptyRequest
import com.nuvio.tv.data.remote.api.IntroDbSegment
import com.nuvio.tv.data.remote.api.IntroDbSegmentsResponse
import com.nuvio.tv.data.remote.api.SubmitIntroRequest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class SkipIntroRepositorySubmitTest {

    private val introDbApi = mockk<IntroDbApi>(relaxed = true)
    private val settingsDataStore = mockk<IntroDbSettingsDataStore>(relaxed = true)
    private val simklResolver = mockk<SimklIdResolver>(relaxed = true)

    private fun repository(
        configured: Boolean = true,
        submitEnabled: Boolean = true,
        apiKey: String = "test-key"
    ): SkipIntroRepository {
        every { settingsDataStore.submitEnabled } returns flowOf(submitEnabled)
        every { settingsDataStore.apiKey } returns flowOf(apiKey)
        return SkipIntroRepository(
            introDbApi = introDbApi,
            aniSkipApi = mockk<AniSkipApi>(relaxed = true),
            animeSkipApi = mockk<AnimeSkipApi>(relaxed = true),
            simklResolver = simklResolver,
            animeSkipSettingsDataStore = mockk<AnimeSkipSettingsDataStore>(relaxed = true),
            introDbSettingsDataStore = settingsDataStore,
            tmdbService = mockk<TmdbService>(relaxed = true),
            introDbConfigured = configured
        )
    }

    private fun errorResponse(code: Int): Response<Unit> =
        Response.error(code, "{}".toResponseBody())

    @Test
    fun `disabled submission returns false without calling the API`() = runTest {
        val repository = repository(submitEnabled = false)

        assertFalse(repository.submitIntro("tt1234567", 1, 2, 10.0, 30.0, "intro"))
        coVerify(exactly = 0) { introDbApi.submitSegments(any(), any()) }
    }

    @Test
    fun `blank api key returns false without calling the API`() = runTest {
        val repository = repository(apiKey = "   ")

        assertFalse(repository.submitIntro("tt1234567", 1, 2, 10.0, 30.0, "intro"))
        coVerify(exactly = 0) { introDbApi.submitSegments(any(), any()) }
    }

    @Test
    fun `unconfigured IntroDB returns false without calling the API`() = runTest {
        val repository = repository(configured = false)

        assertFalse(repository.submitIntro("tt1234567", 1, 2, 10.0, 30.0, "intro"))
        coVerify(exactly = 0) { introDbApi.submitSegments(any(), any()) }
    }

    @Test
    fun `submit sends the bearer key and the mapped request`() = runTest {
        val repository = repository(apiKey = "  test-key  ")
        coEvery { introDbApi.submitSegments(any(), any()) } returns Response.success(Unit)

        assertTrue(repository.submitIntro("tt1234567", 1, 2, 10.5, 35.25, "intro"))

        coVerify(exactly = 1) {
            introDbApi.submitSegments(
                authorization = "Bearer test-key",
                request = SubmitIntroRequest(
                    imdbId = "tt1234567",
                    season = 1,
                    episode = 2,
                    startSec = 10.5,
                    endSec = 35.25,
                    startMs = 10500L,
                    endMs = 35250L,
                    segmentType = "intro"
                )
            )
        }
    }

    @Test
    fun `accepted submission returns true for 200 and 201`() = runTest {
        val repository = repository()
        coEvery { introDbApi.submitSegments(any(), any()) } returns Response.success(Unit)
        assertTrue(repository.submitIntro("tt1234567", 1, 1, 0.0, 60.0, "intro"))

        coEvery { introDbApi.submitSegments(any(), any()) } returns Response.success(201, Unit)
        assertTrue(repository.submitIntro("tt1234567", 1, 1, 0.0, 60.0, "outro"))
    }

    @Test
    fun `rejected responses return false`() = runTest {
        val repository = repository()
        for (code in listOf(400, 401, 429)) {
            coEvery { introDbApi.submitSegments(any(), any()) } returns errorResponse(code)
            assertFalse(repository.submitIntro("tt1234567", 1, 1, 0.0, 60.0, "intro"))
        }
    }

    @Test
    fun `api exceptions return false`() = runTest {
        val repository = repository()
        coEvery { introDbApi.submitSegments(any(), any()) } throws RuntimeException("boom")

        assertFalse(repository.submitIntro("tt1234567", 1, 1, 0.0, 60.0, "intro"))
    }

    @Test
    fun `cancellation is rethrown instead of swallowed`() {
        val repository = repository()
        coEvery { introDbApi.submitSegments(any(), any()) } throws CancellationException()

        assertThrows(CancellationException::class.java) {
            runBlocking { repository.submitIntro("tt1234567", 1, 1, 0.0, 60.0, "intro") }
        }
    }

    @Test
    fun `key verification accepts the 400 payload rejection`() = runTest {
        val repository = repository()
        coEvery { introDbApi.verifyApiKey(any(), any()) } returns errorResponse(400)

        assertTrue(repository.verifyIntroDbApiKey("test-key"))
        coVerify(exactly = 1) {
            introDbApi.verifyApiKey("Bearer test-key", any<IntroDbEmptyRequest>())
        }
    }

    @Test
    fun `key verification accepts an unexpected success`() = runTest {
        val repository = repository()
        coEvery { introDbApi.verifyApiKey(any(), any()) } returns Response.success(Unit)

        assertTrue(repository.verifyIntroDbApiKey("test-key"))

        coEvery { introDbApi.verifyApiKey(any(), any()) } returns Response.success(201, Unit)
        assertTrue(repository.verifyIntroDbApiKey("test-key"))
    }

    @Test
    fun `key verification rejects unauthorized and forbidden`() = runTest {
        val repository = repository()
        coEvery { introDbApi.verifyApiKey(any(), any()) } returns errorResponse(401)
        assertFalse(repository.verifyIntroDbApiKey("bad-key"))

        coEvery { introDbApi.verifyApiKey(any(), any()) } returns errorResponse(403)
        assertFalse(repository.verifyIntroDbApiKey("bad-key"))
    }

    @Test
    fun `key verification returns false on errors`() = runTest {
        val repository = repository()
        coEvery { introDbApi.verifyApiKey(any(), any()) } throws RuntimeException("boom")

        assertFalse(repository.verifyIntroDbApiKey("test-key"))
    }

    @Test
    fun `invalidating an episode makes the next fetch reach the API again`() = runTest {
        coEvery { simklResolver.resolveIdsForImdbEpisode(any(), any(), any()) } returns null
        coEvery { introDbApi.getSegments("tt1234567", 1, 2, null) } returns Response.success(
            IntroDbSegmentsResponse(intro = IntroDbSegment(startSec = 5.0, endSec = 45.0))
        )
        val repository = repository()

        assertEquals(1, repository.getSkipIntervals("tt1234567", 1, 2).size)
        // Still cached: the repeat fetch must not reach the API.
        assertEquals(1, repository.getSkipIntervals("tt1234567", 1, 2).size)
        coVerify(exactly = 1) { introDbApi.getSegments("tt1234567", 1, 2, null) }

        repository.invalidateImdbEpisode("tt1234567", 1, 2)

        assertEquals(1, repository.getSkipIntervals("tt1234567", 1, 2).size)
        coVerify(exactly = 2) { introDbApi.getSegments("tt1234567", 1, 2, null) }
    }
}
