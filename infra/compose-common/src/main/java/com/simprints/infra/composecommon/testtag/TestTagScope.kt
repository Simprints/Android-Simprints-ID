package com.simprints.infra.composecommon.testtag

/**
 * Test tag naming convention shared by Compose UI tests and Appium.
 *
 * Declare one `internal object <Screen>Tags : TestTagScope("<screen>")` per screen and apply tags with
 * `Modifier.testTag(...)`. `simComposeView` exposes the tags as resource IDs.
 *
 * ```
 * internal object LoginTags : TestTagScope("login") {
 *     val LOGIN_BUTTON = button("login")         // login_btn_login
 *     val PASSWORD_INPUT = input("password")     // login_input_password
 *     fun moduleItem(id: String) = item(id)      // login_item_<id>
 * }
 * ```
 */
abstract class TestTagScope(
    val screen: String,
) {
    init {
        require(screen.matches(TAG_PART)) { "Screen prefix must be lower_snake_case: '$screen'" }
    }

    protected fun button(action: String): String = tag(TagType.BUTTON, action)

    protected fun input(field: String): String = tag(TagType.INPUT, field)

    protected fun item(idOrIndex: Any): String = tag(TagType.ITEM, idOrIndex.toString())

    protected fun label(descriptor: String): String = tag(TagType.LABEL, descriptor)

    internal fun tag(
        type: TagType,
        name: String,
    ): String {
        // Item IDs may come from data (e.g. module names), so only static names are validated.
        if (type != TagType.ITEM) require(name.matches(TAG_PART)) { "Tag name must be lower_snake_case: '$name'" }
        return "${screen}_${type.token}_$name"
    }

    internal enum class TagType(
        val token: String,
    ) {
        BUTTON("btn"),
        INPUT("input"),
        ITEM("item"),
        LABEL("lbl"),
    }

    private companion object {
        val TAG_PART = Regex("[a-z0-9]+(_[a-z0-9]+)*")
    }
}
