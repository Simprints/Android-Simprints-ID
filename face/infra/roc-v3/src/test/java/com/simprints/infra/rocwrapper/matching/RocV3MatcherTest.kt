package com.simprints.infra.rocwrapper.matching

import com.google.common.truth.Truth
import com.simprints.face.infra.rocv3.matching.RocV3Matcher
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertThrows
import org.junit.Test

// Dummy test to generate jacoco reports.
class RocV3MatcherTest {
    @Test
    fun getMatcherName() {
        Truth.assertThat(RocV3Matcher(mockk { every { templates } returns emptyList() })).isNotNull()
    }

    @Test
    fun `loads native libraries before using roc when created without sdk initialisation`() {
        // Native libraries are not available in unit tests, so the first native call fails.
        // It must be the library load and not a roc JNI call on an unloaded library.
        val error = assertThrows(UnsatisfiedLinkError::class.java) {
            RocV3Matcher(
                mockk {
                    every { templates } returns listOf(mockk { every { template } returns byteArrayOf(1, 2, 3) })
                },
            )
        }
        Truth.assertThat(error.message).contains("roc_embedded_3_1")
    }
}
