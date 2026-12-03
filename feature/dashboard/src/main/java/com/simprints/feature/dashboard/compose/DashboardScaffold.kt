package com.simprints.feature.dashboard.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.simprints.infra.composecommon.components.SimTopAppBar
import com.simprints.infra.composecommon.insets.SimScaffold
import com.simprints.infra.composecommon.theme.SimTheme

/**
 * The scaffold of a dashboard screen with a toolbar and up navigation: the blue toolbar [title] with up ([onNavigateUp]), tagged
 * [toolbarTag] and its up button [upTag], over [containerColor]. [content] gets the scaffold's padding (toolbar and safe drawing
 * insets, section 11.2).
 */
@Composable
internal fun DashboardScaffold(
    title: String,
    toolbarTag: String,
    upTag: String,
    onNavigateUp: () -> Unit,
    containerColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    SimScaffold(
        modifier = modifier,
        topBar = {
            SimTopAppBar(
                title = title,
                onNavigateUp = onNavigateUp,
                navigationIconTestTag = upTag,
                modifier = Modifier.testTag(toolbarTag),
            )
        },
        containerColor = containerColor,
        content = content,
    )
}

/**
 * A [DashboardScaffold] around a preference list (Settings, About): on the white background, a scrolling column tagged [contentTag]
 * inside the scaffold's padding, whose [content] is centred and as wide as [layout] allows (the whole width still scrolls). [dialog]
 * is composed after the list, so the screen emits one piece of content while its dialogs open in their own windows.
 */
@Composable
internal fun PreferenceListScaffold(
    title: String,
    toolbarTag: String,
    upTag: String,
    contentTag: String,
    layout: ContentWidthLayout,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    dialog: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    DashboardScaffold(
        title = title,
        toolbarTag = toolbarTag,
        upTag = upTag,
        onNavigateUp = onNavigateUp,
        containerColor = SimTheme.colors.background,
        modifier = modifier,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .testTag(contentTag)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.contentWidth(layout), content = content)
        }
        dialog()
    }
}
