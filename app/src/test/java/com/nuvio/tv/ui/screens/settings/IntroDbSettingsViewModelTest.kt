package com.nuvio.tv.ui.screens.settings

import com.nuvio.tv.MainDispatcherRule
import com.nuvio.tv.data.local.IntroDbSettingsDataStore
import com.nuvio.tv.data.repository.SkipIntroRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IntroDbSettingsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private fun createViewModel(
        apiKey: String = "",
        submitEnabled: Boolean = false
    ): Triple<IntroDbSettingsViewModel, IntroDbSettingsDataStore, SkipIntroRepository> {
        val store = mockk<IntroDbSettingsDataStore>(relaxed = true)
        every { store.apiKey } returns MutableStateFlow(apiKey)
        every { store.submitEnabled } returns MutableStateFlow(submitEnabled)
        val repository = mockk<SkipIntroRepository>()
        return Triple(IntroDbSettingsViewModel(store, repository), store, repository)
    }

    @Test
    fun `blank key clears stored value and succeeds without API call`() = runTest {
        val (vm, store, repository) = createViewModel(apiKey = "stored-key")
        runCurrent()
        assertEquals("stored-key", vm.apiKey.value)

        var successes = 0
        vm.validateAndSaveApiKey("   ") { successes++ }
        runCurrent()

        assertEquals(1, successes)
        coVerify(exactly = 1) { store.setApiKey("") }
        coVerify(exactly = 0) { repository.verifyIntroDbApiKey(any()) }
    }

    @Test
    fun `invalid key emits validation error and does not save`() = runTest {
        val (vm, store, repository) = createViewModel()
        coEvery { repository.verifyIntroDbApiKey("bad-key") } returns false
        runCurrent()

        val errors = mutableListOf<Unit>()
        val collectJob = launch { vm.validationError.collect { errors.add(it) } }
        runCurrent()

        var successes = 0
        vm.validateAndSaveApiKey("bad-key") { successes++ }
        runCurrent()
        collectJob.cancel()

        assertEquals(0, successes)
        assertEquals(1, errors.size)
        assertFalse(vm.validating.value)
        coVerify(exactly = 1) { repository.verifyIntroDbApiKey("bad-key") }
        coVerify(exactly = 0) { store.setApiKey(any()) }
    }

    @Test
    fun `valid key saves trimmed value and calls onSuccess`() = runTest {
        val (vm, store, repository) = createViewModel()
        coEvery { repository.verifyIntroDbApiKey("good-key") } returns true
        runCurrent()

        var successes = 0
        vm.validateAndSaveApiKey("  good-key  ") { successes++ }
        runCurrent()

        assertEquals(1, successes)
        assertFalse(vm.validating.value)
        coVerify(exactly = 1) { repository.verifyIntroDbApiKey("good-key") }
        coVerify(exactly = 1) { store.setApiKey("good-key") }
    }

    @Test
    fun `toggle delegates to data store`() = runTest {
        val (vm, store, _) = createViewModel()
        runCurrent()
        assertFalse(vm.submitEnabled.value)

        vm.setSubmitEnabled(true)
        runCurrent()

        coVerify(exactly = 1) { store.setSubmitEnabled(true) }
    }
}
