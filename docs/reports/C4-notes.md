# C4 notes — favorites, game-day alerts, sort switch, highlights, news tab

Implemented directly by Hermes (the codex account was rate-limited until 08:40 on 2026-12-24).

## What changed (0.1.4 / versionCode 5)

- **Favorites**: `FavoritesStore` (SharedPreferences `cestinha_favorites`; `favorite_team_ids` set,
  `favorites_first` bool, `notified_alerts` set). Star button in the Time header toggles it;
  favorited teams get a small star in Jogos cards, Times tiles and Tabela rows. `LocalFavorites`
  composition local exposes ids + switch to every screen.
- **Sort switch**: `Favoritos primeiro` chip appears in the Jogos filter row only when favorites
  exist; stable favorites-first ordering inside each Jogos section (live / scheduled / finished)
  and in the Times grid. Tabela is never re-ordered (seeds must stay true); only starred.
- **Alerts**: `buildGameAlerts()` (pure) decides GAME_DAY (pre game of a favorite, after 07:00
  local) and FINAL (post game, once, with scores) with a persisted dedupe key
  `<eventId>:day` / `<eventId>:final`. `GameAlertWorker` (WorkManager periodic 30 min) runs
  `nbaDay()` → scoreboard → alerts → notification channel `game_alerts`. Scheduled/cancelled
  from `CestinhaContent` whenever favorites exist/clear. POST_NOTIFICATIONS requested on the
  first favorite (API 33+); notifications use `ic_stat_ball`.
- **Destaques**: `topPerformers()` combines finished summaries of the selected day; only
  missing summaries are fetched (cached per game in `ScoreboardViewModel.detailCache`), so live
  polling does not re-download. Shown after the game sections as "Destaques da noite" (today) /
  "Destaques do dia".
- **Notícias tab**: fourth bottom destination (`Screen.News` → `news` route), `news()` endpoint
  (`/news`, fixture `news.json`, 6 articles), pull-to-refresh, stale/error handling, cards with
  16:9 image, headline, description, relative time and browser open. ESPN text stays English.

## Verification

`ANDROID_HOME=/home/illan/Android/Sdk ./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --rerun-tasks`
→ BUILD SUCCESSFUL; **92 JVM tests, 0 failures** (C4Test 11 + 1 new repository news test + 80
existing). String parity test covers the 17 new keys (162 strings + 6 plurals per locale).

Owner-device checks: notification permission flow and a real day alert, WorkManager firing on
the phone (battery optimization), star rendering on team colors, TalkBack for the new chips.
