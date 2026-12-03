# SimTheme — Compose Theme Definition and Styling Guidance

Reference document for implementing the `SimTheme` Compose theme in `:infra:compose-common`.
This translates the existing `Theme.Simprints` (Material 2, defined in `infra/resources/`) to a
single light Material 3 `MaterialTheme` wrapper and defines the styling rules screens and components should follow.

Used during the **Compose UI phase (Phase 2)** alongside
[compose-ui.md](compose-ui.md).

---

## Styling principles

- **3-Tier Token Hierarchy**:
    1. *Primitive Tokens*: Raw design values (`Color(0xFF00B3D1)`, `8.dp`, `16.sp`). Never use directly in screen composables.
    2. *Semantic Tokens*: Theme-level roles (`MaterialTheme.colorScheme.primary`, `MaterialTheme.typography.bodyMedium`,
       `SimTheme.spacing.medium`).
    3. *Component Tokens / Styles*: Style objects or default parameter values that configure specific components (`SimButtonStyle`,
       `CardDefaults.cardColors()`).
- **Immutable & Stable Tokens**: Mark custom token classes and style wrappers with `@Immutable` or `@Stable` to allow Compose compiler smart
  optimizations and prevent unnecessary recompositions.
- **Custom Design Extensions**: Expose tokens outside standard M3 scales (e.g., spacing/padding, custom semantic status colors) using
  `staticCompositionLocalOf` and top-level accessor extensions on `MaterialTheme` or `SimTheme`.
- **Component Slot APIs**: Keep custom UI components thin wrappers around Material 3 components. Expose parameters (`modifier`, `colors`,
  `shape`, `contentPadding`, `textStyle`) instead of hardcoding styling choices.
- **Single Public Theme Entry Point**: Wrap top-level screens at the Fragment / `ComposeView` boundary using `SimTheme`.

---

## Future-proofing for a Compose Styles API

The Compose Styles API is not stable for production use. Do not add `Style`, `StyleScope`,
`Modifier.styleable()`, or related experimental APIs to this app.

Keep components ready for a future styles API by:

1. **Decouple Component Logic from Visual Styling**:
    - Design custom components (`SimButton`, `SimCard`, `SimTextField`) to accept component style objects (e.g., `SimButtonStyle`) or style
      parameters rather than querying `MaterialTheme` directly inside internal layout code.
2. **Encapsulate Style Definitions**:
    - Define component style classes marked with `@Immutable` that bundle background colors, content colors, typography, shapes, and
      paddings.
3. **Adapter Pattern in `SimTheme`**:
    - Treat `SimTheme` as the central style provider and adapter layer. Screen call sites consume semantic component styles or default theme
      values without knowing the underlying token implementation.
4. **Migration Strategy**:
    - When a stable API is available and approved, adapt the internal style implementation while
      preserving screen call sites and component public signatures.

---

## Source of truth: XML parity

`SimTheme` mirrors `Theme.Simprints` exactly, so a Compose screen looks the same as the legacy XML screen it replaces. The implementation in
`infra/compose-common/src/main/java/com/simprints/infra/composecommon/theme/` is the source of truth; this section explains the mapping
decisions. When the XML theme changes, change the Kotlin tokens in the same PR. `SimThemeParityTest` fails if `SimPalette` and
`colors.xml` disagree.

## Color mapping — `Theme.Simprints` (M2) → `SimLightColorScheme` (M3)

Source files: `infra/resources/src/main/res/values/colors.xml`, `theme.xml` and the `styles-widget*.xml` theme overlays.

- `SimPalette` (`Color.kt`, **internal**) holds every colour in `colors.xml`, one to one, plus `Outline` (`#1F000000`, the 12%
  `colorOnSurface`
  that MaterialComponents derives for outlines). Screens never use primitives.
- `SimLightColorScheme` sets **every** Material 3 role explicitly, so no M3 baseline (purple) colour can leak in:

| M2 attribute                           | Color name              | Hex         | M3 role                                           |
|----------------------------------------|-------------------------|-------------|---------------------------------------------------|
| `colorPrimary`                         | `simprints_blue`        | `#00B3D1`   | `primary`                                         |
| `colorPrimaryVariant`                  | `simprints_blue_dark`   | `#009CB6`   | `primaryContainer`                                |
| `colorOnPrimary`                       | `simprints_text_white`  | `#DEFFFFFF` | `onPrimary` / `onPrimaryContainer`                |
| `colorSecondary`                       | `simprints_orange`      | `#FF7C00`   | `secondary`                                       |
| `colorSecondaryVariant`                | `simprints_orange_dark` | `#CC6300`   | `secondaryContainer`                              |
| `colorOnSecondary`                     | `simprints_text_white`  | `#DEFFFFFF` | `onSecondary` / `onSecondaryContainer`            |
| `android:colorBackground`              | `simprints_white`       | `#FFFFFF`   | `background`                                      |
| `colorSurface`                         | `simprints_white`       | `#FFFFFF`   | `surface`, all `surfaceContainer*`, `surfaceTint` |
| `colorOnBackground` / `colorOnSurface` | `simprints_text_black`  | `#DE000000` | `onBackground` / `onSurface`                      |
| secondary text                         | `simprints_text_grey`   | `#99000000` | `onSurfaceVariant`                                |
| `colorError`                           | `simprints_red_dark`    | `#B8433F`   | `error`                                           |
| `colorOnError`                         | `simprints_text_white`  | `#DEFFFFFF` | `onError`                                         |
| *(no M2 equivalent)*                   | `simprints_green`       | `#2B9962`   | `tertiary` (success states)                       |
| status bar                             | `simprints_blue_dark`   | `#009CB6`   | `SystemBarStyle` via `enableSimEdgeToEdge()`      |

**Interactive elements are orange, not blue.** The XML theme overlays tint buttons, progress indicators, switches, radio buttons, tabs and
focused inputs with `simprints_orange` while `colorPrimary` stays blue. Material 3 components default to `primary`, so the shared components
take their colours from `SimTheme.extendedColors.interactive` instead. Use the components; don't style raw M3 widgets.

`SimExtendedColors` (`LocalSimExtendedColors`) exposes the colours with no M3 role: `interactive`/`onInteractive`, `textPrimary`,
`textSecondary` (`Text.*.Secondary`), `textTertiary`, `textOnDark` (`Text.*.White`), `textAccent` (`Text.*.Accented`, preference
categories), `textLink`, `success`/`successStrong`/`onSuccess`, `warning`, `danger`/`dangerStrong`/`onDanger`, `neutral`/`onNeutral`
(white button), `divider`/`dividerStrong`, `disabledContainer`, `brandDark`, `overlay`.

> **Company design policy exception:** This application ships exclusively with a single **Light** theme. Do **NOT** implement dark mode, and
> do **NOT** add `darkColorScheme()` or `isSystemInDarkTheme()` branching logic.

---

## Typography mapping — `styles-text.xml` → `SimTypography`

- **Font:** Muli is a *downloadable* font (`font/muli.xml` uses the Google Play services font provider, not a bundled file), so Compose
  loads
  it with `ui-text-google-fonts` and the same provider certificates (`R.array.com_google_android_gms_fonts_certs`). The platform sans-serif
  is
  the fallback while it downloads, without Play services, and in Robolectric tests and screenshots.
- **Weights:** XML styles only use the regular weight; the `Text.*.Bold` styles add `android:textStyle="bold"`. Compose uses
  `FontWeight.Normal` everywhere and `.bold()` (`Typography.kt`) at the call site for bold. There is no SemiBold.
- **Sizes and letter spacing** come from `styles-text.xml` and their `TextAppearance.MaterialComponents.*` parents. Line height is left
  unspecified, as in XML.
- **Font padding is included** (`PlatformTextStyle(includeFontPadding = true)`), like a `TextView`'s default, so text takes the same
  height as on the legacy screens.
- **Lines break like a `TextView`** (`lineBreak = LineBreak.Paragraph`, the `TextView` default `breakStrategy="high_quality"`); Compose's
  default greedy breaking ends some lines of a wrapped paragraph one word later.
- **All caps:** Material 2 button text is upper case; `SimButton`/`SimTextButton` upper-case their label. `Overline` sets
  `textAllCaps=false`.

| XML `TextAppearance` | Size | M3 `Typography` slot             |
|----------------------|------|----------------------------------|
| `Headline1`          | 96sp | `displayLarge`                   |
| `Headline2`          | 60sp | `displayMedium`                  |
| `Headline3`          | 48sp | `displaySmall`                   |
| `Headline4`          | 34sp | `headlineLarge`                  |
| `Headline5`          | 24sp | `headlineMedium`                 |
| `Headline6`          | 20sp | `headlineSmall`                  |
| `Subtitle1`          | 16sp | `titleLarge`                     |
| `Subtitle2`          | 14sp | `titleMedium` (and `titleSmall`) |
| `Body1`              | 16sp | `bodyLarge`                      |
| `Body2`              | 14sp | `bodyMedium`                     |
| `Button`             | 14sp | `labelLarge`                     |
| `Caption`            | 12sp | `bodySmall` (and `labelMedium`)  |
| `Overline`           | 10sp | `labelSmall`                     |

---

## Shapes & Spacing mapping

### Shapes (`Shape.kt`)

From `styles-shape.xml`: `small` 4dp (`SmallComponent`: buttons, chips, text fields), `medium` 8dp (`MediumComponent`: cards, dialogs),
`large` **12dp** (`LargeComponent`). `extraSmall` is 4dp and `extraLarge` 12dp. Dialogs use `medium` explicitly (the M3 default is
`extraLarge`).

### Spacing & Padding (`Spacing.kt`)

`SimSpacing` (`LocalSimSpacing`), from `dimens.xml`: `extraSmall` 4dp, `small` 8dp (`margin_default`), `cardGap` 12dp
(`vertical_spacing_dashboard_cards`), `medium` 16dp (`margin_large`, `padding_default`), `large` 24dp (`padding_large`), `extraLarge`
32dp (`margin_huge`), `buttonMinHeight` 56dp.

---

## Theme Wrapper & Accessors — `SimTheme.kt`

`SimTheme { }` provides `LocalSimSpacing` and `LocalSimExtendedColors` and wraps `MaterialTheme(SimLightColorScheme, SimTypography,
SimShapes)`. Read tokens with `SimTheme.colors`, `SimTheme.typography`, `SimTheme.shapes`, `SimTheme.spacing`, `SimTheme.extendedColors`.

Screens never call `SimTheme` themselves: the Fragment shell's `simComposeView { }` applies it (through `SimComposeRoot`), and previews and
tests wrap content in `SimComposeRoot { }` or `SimTheme { }`.

The two theme `CompositionLocal`s are allowed in `infra/compose-common/lint.xml`; any other new `CompositionLocal` is flagged by the Compose
lint checks.

---

## Edge-to-Edge & System Bar Styling

The app targets SDK 37, so on API 35+ every Activity is already edge-to-edge and the XML `android:statusBarColor` has no effect there.
Legacy screens pad themselves with `applySystemBarInsets`.

- A host Activity with Compose screens calls `enableSimEdgeToEdge(BuildConfig.COMPOSE_UI_ENABLED)` in `onCreate` before `setContentView`
  (`insets/EdgeToEdge.kt`). It applies `enableEdgeToEdge(SystemBarStyle.dark(#009CB6))` only when the flag is on, so the legacy path is
  unchanged on API < 35.
- Compose screens use `SimScaffold` (content insets = `WindowInsets.safeDrawing`) and `SimTopAppBar` (pads itself for the status bar).
  Never mutate window flags from composables, and never call `applySystemBarInsets` on a Compose shell. **Exception (one, pending human
  sign-off, dashboard Phase 2 handoff §17):** the shared Material Components dialog window used by
  `SimAlertDialog` and `SimSingleChoiceDialog` in `:infra:compose-common` sets the dim amount of **its own dialog window only** (0.32, as
  `MaterialAlertDialogBuilder`), through
  `DialogWindowProvider`, once per window. No screen or module composable ever touches a window, the Activity window included.

---

## Custom Component Definition Patterns

Build components as thin wrappers around stable Material 3 components. Use immutable parameter or
style data classes for reusable visual variants, and expose `modifier`, `colors`, `shape`,
`contentPadding`, `textStyle`, and `enabled` where appropriate: add a parameter when a screen needs it, not ahead of time (the
unused `contentPadding`, `bottomBar`, `snackbarHost`, `contentWindowInsets`, `actions`, `icon` and `iconSpaceReserved` parameters
were removed from the shared components). Do not use experimental Compose Styles APIs until they are stable and explicitly adopted.

Shared components live in `infra/compose-common/.../components/`; `ComponentGallery` renders all of them and is captured by
`ComponentGalleryScreenshotTest`:

| Component                                                           | Replaces (XML)                                     | Variants / notes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
|---------------------------------------------------------------------|----------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `SimButton`                                                         | `Widget.Simprints.Button*`                         | `SimButtonStyles.Default` (orange), `Blue`, `Red`, `Green`, `White`; 56dp footprint with the container drawn inside 6dp top/bottom insets (44dp, as `MaterialButton` `insetTop`/`insetBottom`); the footprint is the click, accessibility and Appium target, as the legacy view's bounds; legacy contained button padding (16dp beside the label, 4dp above and below) and 88dp minimum width, so labels wrap where the legacy view wraps them; all caps, 2dp elevation                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| `SimTextButton`                                                     | `Widget.Simprints.Button.TextButton*`              | `SimTextButtonStyles.Default` (orange), `Grey`, `Blue`, `Red`, `RedDark`, `White`; same footprint height and insets as `SimButton`; legacy text button padding (8dp beside the label, 4dp above and below) and 88dp minimum width (AppCompat `android:minWidth`, `SimTextButtonDefaults.MinWidth`), so the footprint is as wide as the legacy view; `minWidth` takes `SimTextButtonDefaults.AppCompatDialogMinWidth` (64dp, `TextButton.Dialog`) for the buttons of a dialog that replaces an AppCompat `AlertDialog`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
| `SimTopAppBar`                                                      | `MaterialToolbar` (`Widget.Simprints.Toolbar`)     | Blue, optional up navigation, `SimMenuAction` overflow menu; height from `?android:attr/actionBarSize` as the XML toolbars (56dp, 48dp in landscape, 64dp sw600dp; the AppCompat `?attr/actionBarSize` stays 56dp in landscape under `Theme.Simprints`) and the toolbar title insets (16dp, 72dp after up; 80dp sw600dp); AppCompat overflow: button flush with the bar's end (icon 22dp from it), menu opened over the bar 4dp in from the button's top and end, at least 196dp wide, 16dp item padding, Subtitle1 entries (`textAppearanceLargePopupMenu`), 8dp shadow; back and an outside touch close it; the menu exposes its entries' tags as resource IDs (own window)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| `SimCard`, `SimCardTitle`                                           | `MaterialCardView`, `Text.Subtitle1.Bold`          | 8dp shape, 1dp elevation; the title wraps without a line limit, as the XML style                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| `SimLinearProgress`                                                 | `Widget.Simprints.LinearProgressIndicator*`        | `SimLinearProgressStyles.Default`, `Blue`, `BlueLarge`, `White`; determinate or indeterminate; `pulse` = `setPulseAnimation`; a determinate indicator ends exactly at `progress × width`, rounded inside the bar, with no gap or stop dot, as the MDC `LinearProgressIndicator` (Material 3's round cap would overshoot by half the thickness)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| `SimCircularProgress`                                               | `CircularProgressIndicator` / `ProgressBar`        | Orange                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| `SimDivider`, `SimVerticalDivider`                                  | divider `View`s                                    | `divider` / `dividerStrong` colours                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| `SimAlertDialog`, `SimSingleChoiceDialog`                           | `MaterialAlertDialogBuilder` (`StateDrivenDialog`) | State-driven; orange all-caps text buttons; title optional; expose test tags as resource IDs themselves (own window); `confirmTestTag`/`dismissTestTag`, `optionTestTag`. `SimAlertDialog(style)` takes the `SimAlertDialogStyle` enum and defaults to `SimAlertDialogStyle.Material`, the `MaterialAlertDialogBuilder` dialog: window at least 95% (portrait) / 65% (landscape) of the screen (`abc_dialog_min_width_*`, smaller on large screens) with 24dp/80dp background insets (10dp below 480dp tall), the `mtrl_alert_dialog` layout (title 18dp from the top, Subtitle1 on one line in 87% `colorOnSurface`, 18sp on two lines when it does not fit; Body2 message in 60%; content at least 48dp; 88dp buttons at the end of an 8dp/2dp padded bar) and window dim 0.32; a dialog that replaces an AppCompat `AlertDialog` passes `SimAlertDialogStyle.AppCompat` (the Material 3 box, 20sp / 16sp text, 64dp `SimTextButtonDefaults.AppCompatDialogMinWidth` buttons). `SimSingleChoiceDialog` is the `setSingleChoiceItems` dialog in the same Material Components window, title and button bar: the card as wide as the window allows (the list fills it), 8dp above the options without a title and below them without buttons, options at least 48dp tall with the AppCompat radio button (2dp ring of radius 9dp, 5dp dot; orange when selected, 54% black otherwise) 20dp in and the Body1 text (60% `colorOnSurface`) 72dp in, a scrolling list that opens at the selected option, no scroll bar |
| `SimPreferenceCategory`, `SimPreferenceItem`, `SimSwitchPreference` | AndroidX `PreferenceFragmentCompat` rows           | No AndroidX Compose equivalent; values are owned by the screen's ViewModel. AndroidX Preference 1.2 metrics: rows at least 48dp tall with 16dp side padding and 16dp above and below the texts, the 56dp icon frame reserved from sw360dp (`SimPreferenceDefaults.iconSpaceReserved`), title 16sp and summary 14sp without letter spacing (summary 54% black, at most 10 lines; a switch row's title on one line), the widget 16dp after the texts; categories with a 16dp top margin, 8dp around the 14sp orange title, an accessibility heading, and `dividerAbove` for the 1dp 12% black divider AndroidX draws above a category that follows a preference. The switch is the legacy AppCompat `SwitchCompat` (a non-interactive `AndroidView` under Theme.Simprints: its thumb, track, tints and animation), the row takes taps and accessibility                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |

Screen-specific UI (for example dashboard sync rows or activity counters) stays in its module. `SettingsPasswordDialogFragment`
(`:infra:ui-base`) stays a `DialogFragment` shown by the Fragment shell until `:infra:ui-base` is migrated.

**Accepted rendering difference — toolbar shadow.** `SimTopAppBar` draws no shadow below the bar. The XML toolbars sit in an
`AppBarLayout` whose 4dp elevation darkens a few rows under the bar (on the dashboard at most Δ 20 per channel on the blue
background, Δ 19 on the red rooted-device overlay). Accepted as a foundation rendering category (dashboard Phase 2 PR-4, Q6):
reviewers record it when comparing screenshots instead of filing it.

---

**Related references:**

- [compose-ui.md](compose-ui.md) — Compose screen structure, interop shell, and UI tests.
- [module-contracts.md](module-contracts.md) — orchestrator, navigation, and result guardrails.
