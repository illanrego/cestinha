# C8 notes — "Marcar pra assistir", Settings (language/theme/reminders) (0.1.9 / versionCode 10)

## Data

- `data/Settings.kt`: `ThemeMode { DARK, LIGHT }`, `REMINDER_LEAD_OPTIONS = [15, 30, 60, 120]`,
  `SettingsStore` (SharedPreferences `cestinha_settings`: `theme`, `reminder_lead_minutes`),
  `normalizeLead` falls back to 30 for anything outside the offered list.
- `data/Watchlist.kt`: `WatchGame` snapshot (eventId, start, names, abbrs, reminder instant),
  `reminderForLead(start, minutes)`, `reminderAtClock` (wall clock on the game's local day,
  clamped to one minute before tip-off), `buildWatchAlerts` (due when `reminderAt <= now < start`
  and the key `watch:<eventId>:<reminderAt>` was not notified; changing the reminder yields a new
  key), JSON codec `encodeWatchlist` / `decodeWatchlist` (tolerant, dedupe by event, sorted),
  `WatchlistStore` (SharedPreferences `cestinha_watchlist`: `games` JSON + `notified_watch`).
- Reminders need no network: the worker reads the stored snapshot and posts the notification.

## Theme (light mode)

- `ui/theme/Color.kt` colors became getters over `AppPalette.isLight`; `CestinhaTheme(light)`
  picks light/dark Material color scheme, updates the status/nav icon appearance
  (WindowCompat) and wraps content in `key(light)` so the whole tree re-reads the static getters
  when the setting flips. Light palette: ground #F3F6FA, surface #FFFFFF, surfaceHigh #E7EDF4,
  hairline #CCD6E1, text #0D141C, muted #57677A, accent #C93A12 (≈4.7:1 on the ground),
  win #0E8A55, danger #C62828; onPrimary is white in light, ground in dark.
- Known limit: the platform window background / splash stays the dark ground from themes.xml.

## Settings screen

- `Screen.Settings` (route `settings`), opened from the gear button in the Jogos header (the
  PT·EN pill and the About info icon were removed from the header). Cards: Idioma (LanguagePill
  moved here from the header), Tema (Escuro/Claro chips), "Marcar pra assistir: avisar antes"
  (15/30/60/120 min chips), Notificações (status + open system settings; moved out of About),
  Sobre o Cestinha (opens `Screen.About`).
- MainActivity collects `settings.theme` and passes `light` to `CestinhaTheme`; system bar icon
  appearance is updated in a SideEffect.

## Watchlist UI + alerts

- `LocalWatchlist` / `WatchUiState` (games, default lead, toggle, setReminder) provided from
  MainActivity. `WatchToggle` (bookmark) on every non-final Jogos card and in the game detail top
  bar; marking uses the default lead from Settings and asks for POST_NOTIFICATIONS on API 33+
  the first time (same flow as favorites).
- Game detail shows a `Avisar: 27 dez · 22:00` row when the game is marked; tapping opens a
  dialog with 15 min / 30 min / 1h / 2h before and "Escolher horário" (Material 3 TimePicker).
- `GameAlertWorker` now handles both sources: watchlist reminders first (no network), then
  favorites via the scoreboard; the periodic work is every 15 minutes (WorkManager minimum) and
  is scheduled while favorites or watchlist are non-empty. Channel unchanged (`game_alerts`),
  title `Marcado pra assistir` / `Watchlist reminder`, body `Away x Home · 20:30 (18:30 ET)`.
  Timing is best effort: a reminder may land up to ~15 min late (more under Doze).
- 20 new strings in PT and EN (settings, theme, reminder options, watch labels, alert title).

## Verification

`cleanTestDebugUnitTest testDebugUnitTest assembleRelease` → 115 JVM tests, 0 failures
(`C8Test`: leads, clock clamp, alert window/dedupe, multi-game ordering, codec, settings parse).
Release APK 8,863,341 bytes (8.9 MB), versionCode 10 / 0.1.9, signed CN=Illan Rego. README
features + landing page (f5/f8 cards, meta v0.1.9 / 8,9 MB) updated; release v0.1.9 published
with both asset names.
