package com.simprints.feature.consent.screens.consent

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.google.common.truth.Truth.*
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.feature.consent.ConsentResult
import com.simprints.feature.consent.screens.consent.ConsentViewModel.Companion.GENERAL_CONSENT_TAB
import com.simprints.feature.consent.screens.consent.ConsentViewModel.Companion.PARENTAL_CONSENT_TAB
import com.simprints.feature.exitform.ExitFormResult
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ConsentConfiguration.ConsentLanguageTexts
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.events.event.domain.models.ConsentEvent
import com.simprints.infra.events.session.SessionEventRepository
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import com.simprints.testtools.common.livedata.getOrAwaitValue
import io.mockk.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ConsentViewModelTest {
    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    @MockK
    private lateinit var timeHelper: TimeHelper

    @MockK
    private lateinit var configRepository: ConfigRepository

    @MockK
    private lateinit var projectConfig: ProjectConfiguration

    @MockK
    private lateinit var eventRepository: SessionEventRepository

    private lateinit var vm: ConsentViewModel

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        coEvery { configRepository.getProjectConfiguration() } returns projectConfig
        every { projectConfig.consent } returns mockk()
        every { projectConfig.consent.texts } returns TEXTS
        every { projectConfig.general.defaultLanguage } returns "en"
        every { timeHelper.now() } returns TIMESTAMP

        vm = ConsentViewModel(
            timeHelper,
            configRepository,
            eventRepository,
            CoroutineScope(testCoroutineRule.testCoroutineDispatcher),
        )
    }

    @Test
    fun `loadConfiguration passes correct values from basic config to state`() = runTest {
        every { projectConfig.consent.displaySimprintsLogo } returns false
        every { projectConfig.consent.allowParentalConsent } returns true

        vm.loadConfiguration("fr")
        val state = vm.viewState.getOrAwaitValue()

        coVerify { configRepository.getProjectConfiguration() }

        assertThat(state.showLogo).isEqualTo(false)
        assertThat(state.generalText).isEqualTo("general fr")
        assertThat(state.showParentalConsent).isTrue()
        assertThat(state.parentalText).isEqualTo("parental fr")
        assertThat(state.selectedTab).isEqualTo(GENERAL_CONSENT_TAB)
    }

    @Test
    fun `loadConfiguration passes correct values from config without parental consent to state`() = runTest {
        every { projectConfig.consent.allowParentalConsent } returns false
        every { projectConfig.custom } returns mapOf("useParentalConsentAsDefault" to JsonPrimitive(true))

        vm.loadConfiguration("fr")
        val state = vm.viewState.getOrAwaitValue()

        assertThat(state.showParentalConsent).isFalse()
        assertThat(state.generalText).isEqualTo("general fr")
        assertThat(state.parentalText).isNull()
        assertThat(state.selectedTab).isEqualTo(GENERAL_CONSENT_TAB)
    }

    @Test
    fun `loadConfiguration passes correct values from config with parental consent as default to state`() = runTest {
        every { projectConfig.consent.allowParentalConsent } returns true
        every { projectConfig.custom } returns mapOf("useParentalConsentAsDefault" to JsonPrimitive(true))

        vm.loadConfiguration("fr")
        val state = vm.viewState.getOrAwaitValue()

        assertThat(state.showParentalConsent).isTrue()
        assertThat(state.selectedTab).isEqualTo(PARENTAL_CONSENT_TAB)
    }

    @Test
    fun `loadConfiguration shows an empty parental text when it is missing for the language`() = runTest {
        every { projectConfig.consent.allowParentalConsent } returns true
        vm.loadConfiguration("om")
        val state = vm.viewState.getOrAwaitValue()

        assertThat(state.generalText).isEqualTo("general om")
        assertThat(state.parentalText).isEmpty()
    }

    @Test
    fun `loadConfiguration falls back to the project default language`() = runTest {
        every { projectConfig.consent.allowParentalConsent } returns false
        vm.loadConfiguration("sw")
        val state = vm.viewState.getOrAwaitValue()

        assertThat(state.generalText).isEqualTo("general en")
    }

    @Test
    fun `loadConfiguration falls back to any language when the default one is missing`() = runTest {
        every { projectConfig.consent.allowParentalConsent } returns false
        every { projectConfig.consent.texts } returns mapOf("fr" to ConsentLanguageTexts("general fr", null))
        every { projectConfig.general.defaultLanguage } returns "en"
        vm.loadConfiguration("sw")
        val state = vm.viewState.getOrAwaitValue()

        assertThat(state.generalText).isEqualTo("general fr")
    }

    @Test
    fun `loadConfiguration shows empty text when there are no texts`() = runTest {
        every { projectConfig.consent.allowParentalConsent } returns true
        every { projectConfig.consent.texts } returns emptyMap()

        vm.loadConfiguration("fr")
        val state = vm.viewState.getOrAwaitValue()

        assertThat(state.generalText).isEmpty()
        assertThat(state.parentalText).isEmpty()
    }

    @Test
    fun `selected tab index is saved in the state`() = runTest {
        every { projectConfig.consent.allowParentalConsent } returns false

        val selectedTabIndex = 3
        vm.setSelectedTab(selectedTabIndex)
        vm.loadConfiguration("fr")
        val state = vm.viewState.getOrAwaitValue()

        assertThat(state.selectedTab).isEqualTo(selectedTabIndex)
    }

    @Test
    fun `acceptClicked saves event and triggers correct return result`() {
        vm.acceptClicked(ConsentTab.INDIVIDUAL)
        val result = vm.returnConsentResult.getOrAwaitValue()

        val event = slot<ConsentEvent>()
        coVerify { eventRepository.addOrUpdateEvent(capture(event)) }
        with(event.captured) {
            assertThat(payload.consentType).isEqualTo(ConsentEvent.ConsentPayload.Type.INDIVIDUAL)
            assertThat(payload.result).isEqualTo(ConsentEvent.ConsentPayload.Result.ACCEPTED)
        }

        assertThat(result.peekContent()).isInstanceOf(ConsentResult::class.java)
        assertThat(vm.showExitForm.value).isNull()
    }

    @Test
    fun `declineClicked saves event`() {
        vm.declineClicked(ConsentTab.PARENTAL)

        val event = slot<ConsentEvent>()
        coVerify { eventRepository.addOrUpdateEvent(capture(event)) }
        with(event.captured) {
            assertThat(payload.consentType).isEqualTo(ConsentEvent.ConsentPayload.Type.PARENTAL)
            assertThat(payload.result).isEqualTo(ConsentEvent.ConsentPayload.Result.DECLINED)
        }
    }

    @Test
    fun `handleExitFormResponse does nothing if exit form not submitted`() {
        vm.handleExitFormResponse(ExitFormResult(false))

        coVerify(exactly = 0) { eventRepository.removeLocationDataFromCurrentSession() }
        assertThat(vm.showExitForm.value).isNull()
    }

    @Test
    fun `handleExitFormResponse deletes location info if exit form submitted`() {
        vm.handleExitFormResponse(ExitFormResult(true))

        val result = vm.returnConsentResult.getOrAwaitValue()

        coVerify { eventRepository.removeLocationDataFromCurrentSession() }
        assertThat(result.getContentIfNotHandled()).isInstanceOf(ExitFormResult::class.java)
    }

    companion object {
        private val TIMESTAMP = Timestamp(1L)
        private val TEXTS = mapOf(
            "en" to ConsentLanguageTexts("general en", "parental en"),
            "fr" to ConsentLanguageTexts("general fr", "parental fr"),
            "om" to ConsentLanguageTexts("general om", null),
        )
    }
}
