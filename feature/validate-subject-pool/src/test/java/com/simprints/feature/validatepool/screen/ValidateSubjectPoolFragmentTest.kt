package com.simprints.feature.validatepool.screen

import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.navigation.testing.TestNavHostController
import androidx.test.espresso.Espresso.*
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.*
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.*
import com.google.common.truth.Truth.*
import com.simprints.core.livedata.LiveDataEventWithContent
import com.simprints.feature.moduleselector.ModuleSelectorContract
import com.simprints.feature.moduleselector.ModuleSelectorResult
import com.simprints.feature.validatepool.R
import com.simprints.feature.validatepool.ValidateSubjectPoolContract
import com.simprints.feature.validatepool.ValidateSubjectPoolFragmentParams.ValidationMode
import com.simprints.feature.validatepool.ValidateSubjectPoolResult
import com.simprints.infra.enrolment.records.repository.domain.models.EnrolmentRecordQuery
import com.simprints.infra.uibase.navigation.handleResultDirectly
import com.simprints.infra.uibase.navigation.toBundle
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.mockk.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import com.simprints.infra.resources.R as IDR

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
// Default Robolectric screen is too short to fully show the sync button, which espresso requires for clicks
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp")
internal class ValidateSubjectPoolFragmentTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val viewModel = mockk<ValidateSubjectPoolViewModel>(relaxed = true)

    private lateinit var navController: TestNavHostController

    private val query = EnrolmentRecordQuery(projectId = PROJECT_ID)

    @Before
    fun setUp() {
        navController = testNavController(R.navigation.graph_validate_subject_pool)
    }

    @Test
    fun `starts pool validation with params on launch`() {
        launchFragment(mode = ValidationMode.ENROL_PLUS)

        verify(exactly = 1) { viewModel.checkIdentificationPool(query, ValidationMode.ENROL_PLUS) }
    }

    @Test
    fun `shows only validating label when validating`() {
        launchFragment(state = ValidateSubjectPoolState.Validating)

        assertVisible(R.id.validationValidating)
        assertGone(R.id.validationMainCard)
        assertGone(R.id.validationActions)
    }

    @Test
    fun `returns valid result when state is success`() {
        val result = launchFragmentForResult(state = ValidateSubjectPoolState.Success)

        assertThat(result).isEqualTo(ValidateSubjectPoolResult(isValid = true))
    }

    @Test
    fun `shows attendant mismatch without sync or module actions`() {
        launchFragment(state = ValidateSubjectPoolState.AttendantMismatch)

        assertIssueScreenShown(IDR.string.id_pool_validation_user_mismatch_message)
        assertGone(R.id.validationIssueLastSynced)
        assertGone(R.id.validationLoadingBlock)
        assertGone(R.id.validationActionsSelectModules)
        assertGone(R.id.validationActionsSync)
        assertProgressGone()
    }

    @Test
    fun `shows module mismatch with select modules action`() {
        launchFragment(state = ValidateSubjectPoolState.ModuleMismatch)

        assertIssueScreenShown(IDR.string.id_pool_validation_module_mismatch_message)
        assertGone(R.id.validationIssueLastSynced)
        assertVisible(R.id.validationLoadingBlock)
        assertVisible(R.id.validationActionsSelectModules)
        assertGone(R.id.validationActionsSync)
        assertProgressGone()
    }

    @Test
    fun `shows sync required with sync action and last sync label`() {
        launchFragment(state = ValidateSubjectPoolState.RequiresSync)

        assertIssueScreenShown(IDR.string.id_pool_validation_sync_required_message)
        assertVisible(R.id.validationIssueLastSynced)
        assertVisible(R.id.validationLoadingBlock)
        assertGone(R.id.validationActionsSelectModules)
        assertVisible(R.id.validationActionsSync)
        assertProgressGone()
    }

    @Test
    fun `shows pool empty with sync action and last sync label`() {
        launchFragment(state = ValidateSubjectPoolState.PoolEmpty)

        assertIssueScreenShown(IDR.string.id_pool_validation_pool_empty_message)
        assertVisible(R.id.validationIssueLastSynced)
        assertVisible(R.id.validationLoadingBlock)
        assertGone(R.id.validationActionsSelectModules)
        assertVisible(R.id.validationActionsSync)
        assertProgressGone()
    }

    @Test
    fun `shows progress instead of sync action when sync in progress`() {
        launchFragment(state = ValidateSubjectPoolState.SyncInProgress)

        assertGone(R.id.validationValidating)
        assertVisible(R.id.validationMainCard)
        assertVisible(R.id.validationActions)
        assertVisible(R.id.validationIssueLastSynced)
        assertVisible(R.id.validationLoadingBlock)
        assertGone(R.id.validationActionsSelectModules)
        assertGone(R.id.validationActionsSync)
        assertVisible(R.id.validationLoadingIndicator)
        assertVisible(R.id.validationLoadingIndicatorText)
    }

    @Test
    fun `shows last sync label from view model`() {
        every { viewModel.lastSyncLabel } returns liveDataEmitting(LAST_SYNC_LABEL)

        launchFragment(state = ValidateSubjectPoolState.RequiresSync)

        onView(withId(R.id.validationIssueLastSynced)).check(matches(withText("Last sync: $LAST_SYNC_LABEL")))
    }

    @Test
    fun `returns invalid result on close click`() {
        val result = launchFragmentForResult(state = ValidateSubjectPoolState.PoolEmpty) {
            onView(withId(R.id.validationActionsClose)).perform(click())
        }

        assertThat(result).isEqualTo(ValidateSubjectPoolResult(isValid = false))
    }

    @Test
    fun `returns valid result on continue click`() {
        val result = launchFragmentForResult(state = ValidateSubjectPoolState.PoolEmpty) {
            onView(withId(R.id.validationActionsContinue)).perform(click())
        }

        assertThat(result).isEqualTo(ValidateSubjectPoolResult(isValid = true))
    }

    @Test
    fun `starts sync with params on sync click`() {
        launchFragment(state = ValidateSubjectPoolState.RequiresSync, mode = ValidationMode.ENROL_PLUS)

        onView(withId(R.id.validationActionsSync)).perform(click())

        verify(exactly = 1) { viewModel.startSync(query, ValidationMode.ENROL_PLUS) }
    }

    @Test
    fun `navigates to module selection on select modules click`() {
        launchFragment(state = ValidateSubjectPoolState.ModuleMismatch)

        onView(withId(R.id.validationActionsSelectModules)).perform(click())

        assertThat(navController.currentDestination?.id).isEqualTo(ModuleSelectorContract.DESTINATION)
    }

    @Test
    fun `starts sync when module selection is confirmed`() {
        setModuleSelectorResult(ModuleSelectorResult(isConfirmed = true))

        launchFragment(mode = ValidationMode.IDENTIFICATION)

        verify(exactly = 1) { viewModel.startSync(query, ValidationMode.IDENTIFICATION) }
    }

    @Test
    fun `does not start sync when module selection is not confirmed`() {
        setModuleSelectorResult(ModuleSelectorResult(isConfirmed = false))

        launchFragment()

        verify(exactly = 0) { viewModel.startSync(any(), any()) }
    }

    @Test
    fun `returns invalid result on back press when validating`() {
        assertBackReturnsInvalidResult(ValidateSubjectPoolState.Validating)
    }

    @Test
    fun `returns invalid result on back press when attendant mismatch`() {
        assertBackReturnsInvalidResult(ValidateSubjectPoolState.AttendantMismatch)
    }

    @Test
    fun `returns invalid result on back press when module mismatch`() {
        assertBackReturnsInvalidResult(ValidateSubjectPoolState.ModuleMismatch)
    }

    @Test
    fun `returns invalid result on back press when sync required`() {
        assertBackReturnsInvalidResult(ValidateSubjectPoolState.RequiresSync)
    }

    @Test
    fun `returns invalid result on back press when sync in progress`() {
        assertBackReturnsInvalidResult(ValidateSubjectPoolState.SyncInProgress)
    }

    @Test
    fun `returns invalid result on back press when pool empty`() {
        assertBackReturnsInvalidResult(ValidateSubjectPoolState.PoolEmpty)
    }

    private fun assertBackReturnsInvalidResult(state: ValidateSubjectPoolState) {
        val result = launchFragmentForResult(state = state) { pressBack() }

        assertThat(result).isEqualTo(ValidateSubjectPoolResult(isValid = false))
    }

    private fun launchFragment(
        state: ValidateSubjectPoolState? = null,
        mode: ValidationMode = ValidationMode.IDENTIFICATION,
    ) {
        state?.let { every { viewModel.state } returns liveDataEmitting(it) }

        launchFragmentInHiltContainer<ValidateSubjectPoolFragment>(
            navController = navController,
            fragmentArgs = ValidateSubjectPoolContract.getParams(query, mode).toBundle(),
        )
    }

    /**
     * Launches the fragment in [state], runs [interaction] and returns the result delivered to the caller, if any.
     * The state is emitted after the result listener is attached, so results sent straight
     * from rendering (e.g. on success) are captured too.
     */
    private fun launchFragmentForResult(
        state: ValidateSubjectPoolState,
        interaction: () -> Unit = {},
    ): ValidateSubjectPoolResult? {
        var result: ValidateSubjectPoolResult? = null
        // Capture the fragment's state observer and only emit once the result listener is attached
        val stateObservers = mutableListOf<Observer<in LiveDataEventWithContent<ValidateSubjectPoolState>>>()
        every { viewModel.state } returns mockk {
            every {
                observe(
                    any(),
                    any(),
                )
            } answers { stateObservers += secondArg<Observer<in LiveDataEventWithContent<ValidateSubjectPoolState>>>() }
        }

        launchFragmentInHiltContainer<ValidateSubjectPoolFragment>(
            navController = navController,
            fragmentArgs = ValidateSubjectPoolContract.getParams(query, ValidationMode.IDENTIFICATION).toBundle(),
        ) {
            handleResultDirectly<ValidateSubjectPoolResult>(ValidateSubjectPoolContract.DESTINATION) { result = it }
            stateObservers.forEach { it.onChanged(LiveDataEventWithContent(state)) }
        }
        interaction()

        return result
    }

    private fun setModuleSelectorResult(result: ModuleSelectorResult) {
        // Mirrors how NavController.finishWithResult stores results for the previous back stack entry
        navController
            .getBackStackEntry(R.id.validateSubjectPoolFragment)
            .savedStateHandle["result-${ModuleSelectorContract.DESTINATION}"] = result
    }

    private fun <T : Any> liveDataEmitting(value: T): LiveData<LiveDataEventWithContent<T>> = mockk {
        every { observe(any(), any()) } answers {
            secondArg<Observer<LiveDataEventWithContent<T>?>>().onChanged(LiveDataEventWithContent(value))
        }
    }

    private fun assertIssueScreenShown(descriptionRes: Int) {
        assertGone(R.id.validationValidating)
        assertVisible(R.id.validationMainCard)
        assertVisible(R.id.validationActions)
        onView(withId(R.id.validationIssueDescription)).check(matches(withText(descriptionRes)))
    }

    private fun assertProgressGone() {
        assertGone(R.id.validationLoadingIndicator)
        assertGone(R.id.validationLoadingIndicatorText)
    }

    private fun assertVisible(id: Int) {
        onView(withId(id)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)))
    }

    private fun assertGone(id: Int) {
        onView(withId(id)).check(matches(withEffectiveVisibility(Visibility.GONE)))
    }

    private companion object {
        const val PROJECT_ID = "projectId"
        const val LAST_SYNC_LABEL = "2 days ago"
    }
}
