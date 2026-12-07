package com.simprints.infra.matching.usecase

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import com.simprints.face.infra.basebiosdk.initialization.FaceBioSdkInitializer
import com.simprints.face.infra.biosdkresolver.ResolveFaceBioSdkUseCase
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.license.LicenseRepository
import com.simprints.infra.license.models.License
import com.simprints.infra.license.models.LicenseVersion
import com.simprints.infra.license.models.Vendor
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

internal class EnsureFaceSdkInitializedUseCaseTest {
    @MockK
    private lateinit var resolveFaceBioSdk: ResolveFaceBioSdkUseCase

    @MockK
    private lateinit var licenseRepository: LicenseRepository

    @MockK
    private lateinit var initializer: FaceBioSdkInitializer

    @MockK
    private lateinit var activity: Activity

    private lateinit var useCase: EnsureFaceSdkInitializedUseCase

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        coEvery { resolveFaceBioSdk(any()).initializer } returns initializer
        useCase = EnsureFaceSdkInitializedUseCase(resolveFaceBioSdk, licenseRepository)
    }

    @Test
    fun `returns true without initialising when SDK is already initialised`() = runTest {
        every { initializer.isInitialized } returns true

        assertThat(useCase(activity, ModalitySdkType.RANK_ONE)).isTrue()

        coVerify(exactly = 0) { licenseRepository.getCachedLicense(any()) }
        verify(exactly = 0) { initializer.tryInitWithLicense(any(), any()) }
    }

    @Test
    fun `initialises RANK_ONE with the cached license`() = runTest {
        every { initializer.isInitialized } returns false
        coEvery { licenseRepository.getCachedLicense(Vendor.RankOne) } returns License(null, LICENSE, LicenseVersion.UNLIMITED)
        every { initializer.tryInitWithLicense(activity, LICENSE) } returns true

        assertThat(useCase(activity, ModalitySdkType.RANK_ONE)).isTrue()

        verify { initializer.tryInitWithLicense(activity, LICENSE) }
    }

    @Test
    fun `initialises SIM_FACE without a license`() = runTest {
        every { initializer.isInitialized } returns false
        every { initializer.tryInitWithLicense(activity, "") } returns true

        assertThat(useCase(activity, ModalitySdkType.SIM_FACE)).isTrue()

        coVerify(exactly = 0) { licenseRepository.getCachedLicense(any()) }
        verify { initializer.tryInitWithLicense(activity, "") }
    }

    @Test
    fun `returns false when RANK_ONE license is not cached`() = runTest {
        every { initializer.isInitialized } returns false
        coEvery { licenseRepository.getCachedLicense(Vendor.RankOne) } returns null

        assertThat(useCase(activity, ModalitySdkType.RANK_ONE)).isFalse()

        verify(exactly = 0) { initializer.tryInitWithLicense(any(), any()) }
    }

    @Test
    fun `returns false without initialising when RANK_ONE license has expired`() = runTest {
        every { initializer.isInitialized } returns false
        coEvery { licenseRepository.getCachedLicense(Vendor.RankOne) } returns
            License("2000-01-01T00:00:00Z", LICENSE, LicenseVersion.UNLIMITED)

        assertThat(useCase(activity, ModalitySdkType.RANK_ONE)).isFalse()

        verify(exactly = 0) { initializer.tryInitWithLicense(any(), any()) }
    }

    @Test
    fun `returns false without initialising when RANK_ONE license is empty`() = runTest {
        every { initializer.isInitialized } returns false
        coEvery { licenseRepository.getCachedLicense(Vendor.RankOne) } returns License(null, "", LicenseVersion.UNLIMITED)

        assertThat(useCase(activity, ModalitySdkType.RANK_ONE)).isFalse()

        verify(exactly = 0) { initializer.tryInitWithLicense(any(), any()) }
    }

    @Test
    fun `returns false when SDK fails to initialise`() = runTest {
        every { initializer.isInitialized } returns false
        coEvery { licenseRepository.getCachedLicense(Vendor.RankOne) } returns License(null, LICENSE, LicenseVersion.UNLIMITED)
        every { initializer.tryInitWithLicense(any(), any()) } returns false

        assertThat(useCase(activity, ModalitySdkType.RANK_ONE)).isFalse()
    }

    private companion object {
        const val LICENSE = "license"
    }
}
