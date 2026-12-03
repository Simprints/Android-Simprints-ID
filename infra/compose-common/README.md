# Compose Common

Shared Jetpack Compose foundation for the Compose migration (Phase 2). See `docs/migration/compose-ui.md` and
`docs/migration/compose-theme.md`.

Contents:

* `theme/` — `SimTheme`, color, typography, shape and spacing tokens (parity with `Theme.Simprints` in `:infra:resources`)
* `SimComposeView.kt` — `Fragment.simComposeView { }` interop shell helper (theme, composition strategy, test tags as resource IDs)
* `ObserveEffects.kt` — the only allowed way to collect `UiEffect` flows in Compose
* `testtag/` — test tag naming convention shared with UI tests and Appium
* `insets/` — `SimScaffold`, safe drawing insets and edge-to-edge setup for Compose-hosting Activities
* `orientation/` — unlocking portrait-locked host Activities while the Compose UI flag is on
* `components/` — thin Material 3 wrappers used by migrated screens

Things that must not be in this module: business logic, screen-specific composables, navigation.
