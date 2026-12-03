package com.simprints.infra.composecommon.testtag

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class TestTagScopeTest {
    private object LoginTags : TestTagScope("login") {
        val LOGIN_BUTTON = button("login")
        val PASSWORD_INPUT = input("password")
        val GENERAL_TEXT = label("general_text")

        fun module(id: String) = item(id)

        fun row(index: Int) = item(index)

        fun invalid() = button("Login")
    }

    @Test
    fun `builds tags in the documented format`() {
        assertThat(LoginTags.LOGIN_BUTTON).isEqualTo("login_btn_login")
        assertThat(LoginTags.PASSWORD_INPUT).isEqualTo("login_input_password")
        assertThat(LoginTags.GENERAL_TEXT).isEqualTo("login_lbl_general_text")
        assertThat(LoginTags.module("Module A")).isEqualTo("login_item_Module A")
        assertThat(LoginTags.row(3)).isEqualTo("login_item_3")
    }

    @Test
    fun `rejects names that are not lower snake case`() {
        assertThrows(IllegalArgumentException::class.java) { LoginTags.invalid() }
        assertThrows(IllegalArgumentException::class.java) { object : TestTagScope("Login") {} }
    }
}
