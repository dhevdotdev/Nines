# DESIGN.md

The design memory for Nines. Read it before any UI work and update it when a decision changes. Every screen should be explainable from this file; if a screen needs something this file doesn't allow, change the file first.

## Product feeling

- In three words: calm, sure, alive.
- Density: balanced. A day's habits should fit one screen without feeling packed.
- Motion: `MotionScheme.expressive()` app-wide (ADR 0009), swapped for a scheme whose spatial specs snap when the system animator scale is 0 (`rememberNinesMotionScheme` in `ui/theme/Motion.kt`).

## Color

- Source: the user's choice, resolved once at the root (ADR 0011). Wallpaper dynamic color where available, otherwise the Nines palette (`#6750A4`, MaterialKolor `PaletteStyle.Expressive`, spec 2025).
- Each Habit carries its own seed, harmonized toward the app primary and run through `TonalSpot` (`HabitColors`): `accent` = primary, `container` = primaryContainer, `onContainer`.
- Page surfaces: `surface` for the habit list and detail; `surfaceContainer` for settings, appearance and archived, with rows on `surfaceBright`.
- The one strong fill per region: the FAB on the list; the day action button on detail (the habit's `accent`, dropping to its `container` once done); the selected-day disc on the day rail.
- Role jobs: primary = app-level progress and action; secondary = settings badges and selection; tertiary = accents in illustrations.

## Type

- Family: Google Sans Flex, bundled (`res/font/google_sans_flex.ttf`, Latin subset, slant pinned, wdth 100–112, wght 300–900, opsz 10–72, OFL; widen an axis here before a voice uses more). No downloadable fonts.
- Voices (`ui/theme/Type.kt`):
  - Display (display and headline): wdth 112, ROND 100, weight +100.
  - Title: ROND 50, default width and weight.
  - Text (body and label): default axes.
  - Numbers that change: `.tabular`.
- Hero numeral: `displayLargeEmphasized.tabular` inside the detail bloom, unscaled.

## Shape

- Corner scale: the M3 Expressive default, unchanged.
- Shape family for graphics, badges and masks: the **nine-lobed bloom** (`ScoreBloom`, `MaterialShapes.Cookie9Sided`), with `Sunny` and `Circle` as accents. Nine lobes for Nines.
- The Score is always a `ScoreBloom`: a lobed badge and a progress ring on the same lobed curve pushed outward by a fixed gap, so the gap stays even. Never a wavy ring around a round badge.
- Connected groups: 20dp outer corners, 4dp inner, 2dp gaps (stat tiles, segmented settings rows, `ConnectedChoiceRow`).

## Spacing

- `ui/theme/Spacing.kt`: 4, 8, 12, 16, 24, 32.
- Margins 16dp. Inside groups 2–8dp. Between groups 24–32dp.

## Hero moments

1. Habit detail: the Score as a 248dp bloom whose ring sweeps up on the slow spatial spring when the screen opens, with the number in the display voice inside an opaque badge, so card art can never cross it.
2. Onboarding: a bloom filling toward 90% introduces the shape before the user has any habits.

## Patterns in use

- Lists and settings: `SegmentedListItem` groups with `ListItemDefaults.segmentedShapes`, group header `labelLarge` in `primary`. No chevrons.
- A settings row that reports a problem swaps its badge to `errorContainer` with a `PriorityHigh` icon, says what happened in its label and what to do in its supporting text, and does it when tapped (Sync).
- Single choice among two or three: `ConnectedChoiceRow` (connected `ToggleButton`s).
- Day progress: "2 of 6 done" over a `LinearWavyProgressIndicator`, which becomes the all-done banner.
- Home-screen widget (`widget/`): compact, so four habits fit in 4x2. One line per habit on the row's tinted card: a 28dp Score bloom, the name, the value when measurable, and a 24dp check-off control that is an open ring until logged and a filled bloom after. It uses the app's palette, not the system's. Blooms are drawn by `drawBloom` into white masks the launcher tints.
- Quick log: the value editor as a sheet over the dimmed wallpaper. Pulling its handle up stretches it on the default spatial spring; past 96dp, or on a flick, it opens the habit in the app.
- Week at a glance: the day rail itself. Each past day carries a ring around its disc showing the share of habits done that day; the ring sweeps on the default spatial spring (trailing the chip's entrance) and follows later changes, a full ring tints the disc `primaryContainer` and pops it with a Confirm haptic. No separate card: the rail is the one week view. Marks come from `scoring/DayMark.kt`, shares from `dayProgressFor`.
- Screen changes (`ui/nav/ScreenTransitions.kt`): one 120ms fade of the upper screen, no movement, and nothing follows the back gesture. The owner picked this over a slide, a zoom and Material's shared axis with a card-lift gesture; keep it subtle.
- Loading: `FullScreenLoadingIndicator` (`LoadingIndicator` after 200ms), including app launch.
- Empty states: a shape cluster (large cookie carrying an icon, a `Sunny`, a dot), an emphasized headline and one sentence.
- New habit with no history: the bloom says "Day one", not "0%".

## Rendering

- `app/src/test/java/dev/dhev/nines/ui/ScreenMatrixTest.kt` renders every screen and state in light, dark and 200% font on the JVM. Run `./gradlew :app:recordRoborazziDebug --tests '*ScreenMatrixTest*'` (narrow with `-Pnines.render.only=home,detail_boolean`) and read `app/build/screenshots/<variant>/<screen>.png`.

## Decisions log

- 2026-12-05: Score ring rebuilt as `ScoreBloom` because the wavy indicator's crests and troughs opened uneven gaps against the round badge.
- 2026-12-05: Google Sans Flex bundled instead of downloaded, so the display voice can set ROND and wdth, and so renders and devices without Play services get the real face.
- 2026-12-05: Detail hero moved off its card onto open surface, with the day's action as a full-width button instead of a corner check.
- 2026-12-05: Settings, Archived and Appearance moved to `surfaceContainer` pages with grouped rows; chevrons removed.
