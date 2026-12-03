# Compose Preparation — Phase 2 Entry Checklist

One-time actions that must be done **before any module starts Phase 2** (Compose UI). The Phase 2
preparation agent (`migration-p2-1-planner`) refuses to plan a module until this checklist is complete.

Tick an item and link the PR when it is done.

> **Pilot PoC status (MS-1581, branch `migration/MS-1581-pilot-phase-2-poc`).** Items below were done on the PoC branch and are linked
> to its commits. Two items are deliberately **open as PoC exceptions** (marked *PoC exception*); `migration-p2-1-planner` may plan
> `:feature:dashboard` on this branch with them open, and must list them under `Blocking risks`. Both must be closed before Phase 2 starts
> for real on `main`.

## Build setup

- [x] Add Compose, Navigation 3 and Compose test dependencies to the version catalog. — `d5ed05a49a`
  (Compose BOM 2026.09.00: 2026.11.01 needs compileSdk 37.1.)
- [x] Create a Compose convention plugin. — `simprints.library.compose`, `d5ed05a49a`
- [x] Add the `COMPOSE_UI_ENABLED` flag to the feature module convention plugin (always `false` in release). — `d5ed05a49a`
- [x] Add a library `benchmark` build type that honours the flag, so Compose screens can be measured before cleanup. — `d5ed05a49a`

## Lint

- [x] Add Compose lint checks so they run as part of `lintDebug`. — Slack `compose-lint-checks` via `simprints.library.compose`,
  `d5ed05a49a`. CI has no lint job yet (follow-up).

## Shared Compose module

- [x] Create the `:infra:compose-common` module. — `16b348e371`
- [x] Implement `SimTheme` as specified in `compose-theme.md`. — XML parity, `16b348e371`
- [x] Add the `simComposeView` Fragment shell helper. — `16b348e371`
- [x] Add the lifecycle-aware `ObserveEffects` helper for collecting ViewModel effects. — `16b348e371`
- [x] Add test tag tooling and the naming convention from the design document (Appium-compatible resource IDs). — `TestTagScope`,
  `16b348e371`
- [x] Add the core components the dashboard pilot needs. — `16b348e371` (list in `compose-theme.md`)
- [x] Define window insets handling for Compose screens. — `SimScaffold`, `enableSimEdgeToEdge`, `16b348e371`
- [x] Define how orientation-locked host Activities unlock when the flag is on. — `unlockOrientationForCompose`, `16b348e371`

## Testing

- [x] Make Compose UI tests run in the CI unit test job. — Robolectric `createComposeRule` tests run in `testDebugUnitTest`;
  `:infra:compose-common` added to the CI core group, `16b348e371`
- [x] Set up reference screenshot capture. — Roborazzi (`simprints.testing.screenshot`), `d5ed05a49a`; dashboard references `b1665a7d76`
- [ ] Add a frame timing (jank) benchmark and record it in the migration metrics. — *PoC exception*: the macrobenchmark runs logged out
  and cannot reach the dashboard; needs a benchmark login fixture.

## Metrics and docs

- [ ] Collect the `pre-compose` metrics snapshot before the first Compose dependency is merged. — *PoC exception*: skipped for the PoC
  branch; must be collected on `main` before the Compose dependencies merge.
- [x] Update `compose-ui.md` and `compose-theme.md` with the outcomes of the items above.
