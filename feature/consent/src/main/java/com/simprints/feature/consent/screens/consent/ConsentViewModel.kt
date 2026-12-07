package com.simprints.feature.consent.screens.consent

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simprints.core.SessionCoroutineScope
import com.simprints.core.livedata.LiveDataEvent
import com.simprints.core.livedata.LiveDataEventWithContent
import com.simprints.core.livedata.send
import com.simprints.core.tools.time.TimeHelper
import com.simprints.feature.consent.ConsentResult
import com.simprints.feature.exitform.ExitFormResult
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ConsentConfiguration
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.experimental
import com.simprints.infra.events.event.domain.models.ConsentEvent
import com.simprints.infra.events.session.SessionEventRepository
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.ORCHESTRATION
import com.simprints.infra.logging.Simber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.Serializable
import javax.inject.Inject

@HiltViewModel
internal class ConsentViewModel @Inject constructor(
    private val timeHelper: TimeHelper,
    private val configRepository: ConfigRepository,
    private val eventRepository: SessionEventRepository,
    @param:SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
) : ViewModel() {
    private val startConsentEventTime = timeHelper.now()
    private var selectedTab: Int = TAB_NOT_SELECTED

    val viewState: LiveData<ConsentViewState>
        field = MutableLiveData(ConsentViewState())

    val showExitForm: LiveData<LiveDataEvent>
        field = MutableLiveData<LiveDataEvent>()
    val returnConsentResult: LiveData<LiveDataEventWithContent<Serializable>>
        field = MutableLiveData<LiveDataEventWithContent<Serializable>>()

    fun loadConfiguration(displayLanguage: String) {
        viewModelScope.launch {
            val projectConfig = configRepository.getProjectConfiguration()
            viewState.postValue(
                mapConfigToViewState(
                    projectConfig = projectConfig,
                    language = displayLanguage,
                    selectedTabIndex = selectedTab,
                ),
            )
        }
    }

    fun acceptClicked(currentConsentTab: ConsentTab) {
        saveConsentEvent(currentConsentTab, ConsentEvent.ConsentPayload.Result.ACCEPTED)
        returnConsentResult.send(ConsentResult(true))
    }

    fun declineClicked(currentConsentTab: ConsentTab) {
        saveConsentEvent(currentConsentTab, ConsentEvent.ConsentPayload.Result.DECLINED)
        showExitForm.send()
    }

    fun handleExitFormResponse(exitResult: ExitFormResult) {
        if (exitResult.wasSubmitted) {
            deleteLocationInfoFromSession()
            returnConsentResult.send(exitResult)
        }
    }

    private fun mapConfigToViewState(
        projectConfig: ProjectConfiguration,
        language: String,
        selectedTabIndex: Int,
    ): ConsentViewState {
        val allowParentalConsent = projectConfig.consent.allowParentalConsent
        val texts = getConsentTexts(projectConfig, language)

        return ConsentViewState(
            showLogo = projectConfig.consent.displaySimprintsLogo,
            showParentalConsent = allowParentalConsent,
            generalText = texts?.general.orEmpty(),
            parentalText = if (allowParentalConsent) texts?.parental.orEmpty() else null,
            selectedTab = if (selectedTabIndex == TAB_NOT_SELECTED) {
                if (allowParentalConsent && projectConfig.experimental().useParentalConsentAsDefault) {
                    PARENTAL_CONSENT_TAB
                } else {
                    GENERAL_CONSENT_TAB
                }
            } else {
                selectedTabIndex
            },
        )
    }

    /**
     * Texts are looked up by the language tag selected on the device (e.g. "am-rET"), not by the Android locale.
     * Vulcan and BFSID guarantee texts for every project language, but the device language may be outdated
     * if the project languages changed, so fall back to the project default language and then any language.
     */
    private fun getConsentTexts(
        projectConfig: ProjectConfiguration,
        language: String,
    ): ConsentConfiguration.ConsentLanguageTexts? {
        val texts = projectConfig.consent.texts
        return texts[language]
            ?: (texts[projectConfig.general.defaultLanguage] ?: texts.values.firstOrNull()).also {
                Simber.i("No consent texts for language $language, using fallback", tag = ORCHESTRATION)
            }
    }

    private fun saveConsentEvent(
        currentConsentTab: ConsentTab,
        result: ConsentEvent.ConsentPayload.Result,
    ) = sessionCoroutineScope.launch {
        eventRepository.addOrUpdateEvent(
            ConsentEvent(
                startConsentEventTime,
                timeHelper.now(),
                currentConsentTab.asEventPayload(),
                result,
            ),
        )
    }

    private fun deleteLocationInfoFromSession() = sessionCoroutineScope.launch {
        eventRepository.removeLocationDataFromCurrentSession()
    }

    fun setSelectedTab(index: Int) {
        selectedTab = index
    }

    companion object {
        const val TAB_NOT_SELECTED = -1
        const val GENERAL_CONSENT_TAB = 0
        const val PARENTAL_CONSENT_TAB = 1
    }
}
