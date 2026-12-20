# Lift Tracker

Offline-first Android lift log: **Kotlin · Jetpack Compose (Material 3) · Room · MVVM · coroutines/Flow**.
No network permission, no accounts. Everything lives in a local SQLite database.

## Open it

1. Android Studio Ladybug (2024.2) or newer → **File ▸ Open** → select this `LiftTracker/` folder.
2. Let Gradle sync. The wrapper JAR isn't included. If Studio asks, choose "use Gradle wrapper" and it will
   download Gradle 8.11.1 from `gradle/wrapper/gradle-wrapper.properties`. You can also run `gradle wrapper`
   once from a local Gradle install.
3. Run the `app` configuration. minSdk 26, target/compile SDK 35.

Library versions are pinned in `gradle/libs.versions.toml` (AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01,
Room 2.6.1, Navigation 2.8.5, Lifecycle 2.8.7). You can bump them with Studio's upgrade assistant.

## File layout

```
app/src/main/java/com/lifttracker/
├── LiftTrackerApp.kt          Application: builds AppContainer, seeds data on first launch
├── AppContainer.kt            Manual DI (DB → prefs → repository)
├── MainActivity.kt            Edge-to-edge host for the NavHost
├── data/
│   ├── local/
│   │   ├── entity/Entities.kt     CategoryEntity, LiftEntity, WorkoutSessionEntity, LiftSetEntity
│   │   ├── relation/Relations.kt  SessionWithSets, SessionAggregate (SQL-side stats)
│   │   ├── dao/                   CategoryDao, LiftDao, SessionDao
│   │   ├── Converters.kt          LocalDate ⇄ ISO text, WeightUnit ⇄ text
│   │   ├── LiftDatabase.kt        @Database v1, exportSchema = true
│   │   ├── Migrations.kt          Migration registry + how-to
│   │   └── SeedData.kt            Starter categories/lifts
│   ├── prefs/AppPreferences.kt    "has seeded" flag + ThemeSettings (theme mode)
│   └── repository/                LiftRepository (interface) + OfflineLiftRepository
├── domain/
│   ├── model/Models.kt            Pure domain models (Session, SetEntry, LiftSummary, …)
│   ├── model/ThemeMode.kt         System / Light / Dark / True black
│   ├── BestSessionRule.kt         The one definition of "Best Session"
│   ├── InputValidator.kt          Name/weight/reps rules, row validation, input filters
│   ├── LiftFormat.kt              "225×5 · 225×5 · 205×6", dates, volume, axis labels
│   └── ProgressSeries.kt          Chart points (total / top-set volume) + nice axis scale
└── ui/
    ├── AppViewModelProvider.kt    ViewModel factory
    ├── navigation/                home → lift/{liftId}
    ├── theme/Theme.kt             Light, Dark and True-black palettes, tabular digits
    ├── components/Dialogs.kt      Name / confirm / info / lift form dialogs
    ├── home/                      HomeUiState, HomeViewModel, HomeScreen, HomeComponents (LiftCard…)
    ├── detail/                    LiftDetailUiState, LiftDetailViewModel, LiftDetailScreen, SessionEditorSheet, ProgressChart
    └── preview/PreviewData.kt     Sample data for @Previews
app/src/test/…                     JVM unit tests (Best rule, validation, formatting)
app/src/androidTest/…              Room repository tests + migration test template
app/schemas/                       Room exports schema JSON here on build. Commit it.
```

## Features

**Main screen**
- Categories in your order, shown as sticky, collapsible headers (tap a header to collapse it).
- **Reorder** (sort icon in the top bar) shows up/down arrows on categories *and* lifts. Order is saved to `sortOrder`.
- Each lift card shows the following:
  - `BEST  225×5 · 225×5 · 205×6`
  - `LAST  185×5 · 185×5  Dec 12`, with a 🏆 when the latest session is also the best.
  - Only the sets that exist are shown (1–3), so there are no blank placeholders. A lift with no history says *"No sessions yet · tap to log"*.
- Add a category from the top bar. Add a lift with the FAB or the `+` on a category header, choosing the category with chips and lb/kg with a segmented toggle.
  After you create a lift, its detail screen opens so you can log right away.
- Rename or delete a category from its ⋮ menu. Deleting asks first and says how many lifts will go with it.
- The overflow menu has **How "Best" is chosen**, **Add starter lifts**, and **Clear all data…** (start blank).

**Lift detail**
- A **Progress** chart under the best-session card has a toggle between **Total volume** (Σ weight × reps per session) and **Top set** (the single biggest weight × reps set).
  - The x-axis is spaced by calendar date, so breaks in training show up as gaps.
  - Tap or drag horizontally to move the crosshair. The readout shows that session's value, its date and sets, and the change from the previous session.
  - With fewer than 2 sessions, the card says what's needed instead of showing a chart.
  - It's drawn with Compose `Canvas` (no chart library). Logic lives in `domain/ProgressSeries.kt`, UI in `ui/detail/ProgressChart.kt`.
- A best-session hero card at the top. The ⓘ button explains the rule (long-press shows a tooltip, tap shows the full text).
- History shows newest first by default; the ⇅ icon flips it. Every card shows the date, Set 1/2/3 in aligned columns, volume, est. 1RM, notes, and a **Best** badge.
- **Log session** opens a bottom sheet with these features:
  - The date defaults to **today**. Future dates can't be picked.
  - Three set rows (weight × reps) with large numeric fields. Leave a row empty if you did fewer sets.
  - ⧉ copies the set above (straight sets in one tap). **Fill from last** pre-fills from your previous session, and its values also show as placeholders.
  - Optional notes. The screen stays awake while the sheet is open.
- Tap any past session to edit it or **Delete** it. Delete has a snackbar **Undo**.
- The ⋮ menu has **Edit lift** (rename, move category, switch unit with optional weight conversion) and **Delete lift**.

## Appearance (dark mode)

Open **⋮ ▸ Theme** on the main screen. The choice applies instantly and is saved.

| Mode | What it does |
|---|---|
| System default | Follows the phone's light/dark setting (this is the default) |
| Light | Warm off-white surfaces, dark amber accent |
| Dark | Charcoal `#111214` background, layered grey cards, amber `#FFB45C` accent |
| True black | Pure `#000000` background for OLED screens. Cards and sheets step up through near-blacks so the layers stay visible. |

How it works:
- `ThemeMode` (domain) is stored in `AppPreferences` and exposed as a `StateFlow` through the `ThemeSettings` interface.
- `MainActivity` collects that flow and passes `darkTheme` / `pureBlack` to `LiftTrackerTheme`.
- It also resets the system bar styles, so status bar icons stay readable when the app theme differs from the phone's.
- `res/values-night` gives the cold-start window a matching background.

The accent colours keep at least 4.5:1 contrast on every background, so numbers stay readable under bright gym lights.

## Best Session rule

Defined once in `domain/BestSessionRule.kt` and used by both screens. Sessions are ranked by these criteria, highest first:

1. **Total volume** = Σ weight × reps
2. **Best single-set estimated 1RM** (Epley `w × (1 + reps/30)`, where a 1-rep set counts as its weight)
3. **Total reps**, so bodyweight lifts logged at 0 still rank
4. **Most recent date**, so re-matching your best moves the badge to the newer session

The main screen computes per-session aggregates in SQL (`SessionDao.observeAggregates`) and loads sets only for the
≤ 2 featured sessions per lift. The detail screen computes them in Kotlin. Values are compared after rounding to 0.01, so
floating-point summation order can never make the two screens disagree.

## Validation

| Input | Rule |
|---|---|
| Category / lift name | trimmed, internal whitespace collapsed, 1–40 chars, unique (case-insensitive). Enforced in the repository and by NOCASE indexes. |
| Weight | ≥ 0 (0 = bodyweight), ≤ 2000, max 2 decimals, `,` or `.` accepted |
| Reps | whole number 1–999 |
| Set rows | blank row = skipped; half-filled row = error; ≥ 1 complete set required; saved sets renumbered 1..n |
| Date | not in the future |
| Notes | optional, ≤ 500 chars, blank stored as `NULL` |

The repository re-checks sets (`InputValidator.requireValidSets`) before writing, so bad data can't come in through another path.

## Edge cases handled

- **Editing an older session into the new best.** Best is never stored. It's derived from the data on every change, so the badge and the main-screen line move automatically.
  After saving, the ViewModel compares best-before and best-after and shows *"New best session 🏆"*, or *"best is now …"* if you lowered the old best.
- **Deleting the best session.** The next-best session takes over immediately. Undo restores it, and it becomes best again.
- **One session per lift per day.** This is enforced by a unique `(liftId, date)` index:
  - *Log session* on a day that already has one opens **that** session for editing, so you can come back later and add set 3.
  - Changing an editor's date to a day that already has a session shows a banner ("Edit that one"). Saving asks **Replace?**, and the replace happens in one transaction.
- **Gaps in set rows.** If you fill rows 1 and 3, sets 1 and 2 are saved.
- **Undo after re-logging the same date.** The restore is refused with a message instead of overwriting.
- **Switching a lift lb ⇄ kg.** You can either relabel only (you picked the wrong unit) or convert every logged weight (`ROUND(w × factor, 2)`).
  Converting kg → lb → kg can drift by ±0.01.
- **Moving a lift to another category** appends it to the end of that category.
- **Deleting a category or lift** cascades through foreign keys (lifts → sessions → sets). The detail screen closes itself if its lift disappears.
- **Date-picker timezone bug.** M3 `DatePicker` uses UTC millis, so conversion goes through `ZoneOffset.UTC`. Without that, dates shift by a day west of UTC.
- **SQLite variable limit.** If more than 900 featured sessions would be queried, the code falls back to a single full-set query.
- **Clear all data** leaves the app blank. Starter lifts are not re-seeded until you choose *Add starter lifts*.
- **Midnight rollover.** "Today" is read when the editor opens, not cached at app start.

## Schema changes later

Bump `LiftDatabase.VERSION`, add a `Migration` in `Migrations.kt` (or an `@AutoMigration` for additive changes),
build once to export the new schema JSON, and extend `androidTest/MigrationTest.kt`. Destructive fallback happens
**only on downgrade**, so upgrades never silently wipe a user's history.

## Tests

- `./gradlew test` runs the Best rule tiebreaks, floating-point tie stability, validation, and formatting.
- `./gradlew connectedAndroidTest` runs the in-memory Room tests: home summaries, same-date conflict and replace, set renumbering, cascades, case-insensitive duplicates, unit conversion, reorder, and the schema check.
