package com.simprints.feature.dashboard.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringArrayResource
import com.simprints.feature.dashboard.R

/**
 * Language code → display name, from `R.array.language_values` / `R.array.language_array` (handoff section 6.1), as the legacy
 * `SettingsFragment.getLanguageMaps()`. Codes without a name are not shown: no summary, no dialog option.
 */
@Composable
@ReadOnlyComposable
internal fun languageNames(): Map<String, String> = stringArrayResource(R.array.language_values)
    .zip(stringArrayResource(R.array.language_array))
    .toMap()

/** The configured codes that have a name, in configuration order, with their names (legacy `computeAvailableLanguageCodeAndName`). */
internal fun availableLanguages(
    languageOptions: List<String>,
    names: Map<String, String>,
): List<Pair<String, String>> = languageOptions.mapNotNull { code -> names[code]?.let { code to it } }
