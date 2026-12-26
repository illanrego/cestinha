# C5 notes — Brazilian Prime Video calendar + date navigation (0.1.5 / versionCode 6)

## What was wrong

0.1.4 flagged a game as Prime only when ESPN's `broadcasts` contained "Prime Video". That field
only lists the American national package. Brazil's Prime Video package is different (142
regular-season games + NBA Cup + play-in + East Finals), so MIN x GSW (27/12, 22:30 BRT) and
MIA x DAL (29/12, 22:00 BRT) showed without the badge while ESPN listed `NBA League Pass`/`NBC`.

The `Proj` id on primevideo.com's tournament page mixes free Prime games with the League Pass
add-on channel (everything reads "Unentitled" logged out), so it cannot separate the packages.
ESPN's `region=br` changes nothing. The usable source is Hoops Brasil's season calendar article
(linked to by hoop78.com and matching Amazon's own weekly announcements, e.g. the 27-30/12
release from Guaíra News).

## What changed

- `data/PrimeBrazil.kt`: HTML parser for the Hoops Brasil article (date headings DD/MM/YY =
  NBA/ET day, lines `Away x Home – 22h30 (Prime Video)`, uses the NBA day key + Brasília clock,
  handles `0h`/`0h30` tying to the next Brasília date, one typo line without the `x` resolved
  against a static team-name list, skips nameless cup placeholders). 135 entries parsed from the
  captured fixture. `Game.isPrimeBrazil(list)` matches by NBA day + unordered pair of team
  nicknames (ESPN `team.name`), `Game.isPrime(list)` = ESPN tag OR Brazilian list.
- `NbaSource.primeBrazilGames()` + `parsePrimeBrazil`, OkHttp fetch with a mobile Chrome UA
  (`PRIME_BRAZIL_SOURCE_URL`), cached under `/prime-br` through the normal repository cache
  (stale fallback included). Fakes updated.
- `ScoreboardViewModel`, `GameViewModel`, `TeamViewModel` load the calendar once per view-model
  (not on every live poll; Scoreboard retries on day change if empty). A failure silently leaves
  ESPN's flag as the only source.
- Badges use the combined flag on Jogos cards, team schedule rows, Jogo detail broadcast row and
  the `Só Prime Video` filter.
- Date navigation: tap the date under the title → Material 3 date picker (any day); the 7-pill
  strip is now centered on the selected date; a `Hoje` button appears when the selected date is
  not today; the strip scrolls back to the start on selection. New pure helpers
  `dayWindow`, `localDateToPickerMillis`, `pickerMillisToLocalDate` (UTC-midnight convention).
- Empty state of the Prime filter now suggests the next Brazilian Prime game
  (`nextPrimeBrazilGame`), tappable to jump to that day (`Próximo no Prime: dom, 27 dez · ...`).
- Strings: `confirm`, `cancel`, `pick_date`, `next_prime_hint` (PT + EN). Tests: `C5Test` (7) +
  repository cache test for `/prime-br`; total 100 JVM tests.

## Known limits

- The Brazilian list is a third-party season calendar. A flexed game can drift until Hoops Brasil
  updates the page; the app then falls back to ESPN's flag. The parser tolerates the known typo and
  the cup placeholders, but an article redesign would need a new selector-free pass.
- Prime's own site is not used: logged-out it cannot distinguish included-with-Prime from the
  League Pass add-on.

## Verification

`cleanTestDebugUnitTest testDebugUnitTest assembleDebug --rerun-tasks` → BUILD SUCCESSFUL, 100
tests, 0 failures, APK 11,802,251 bytes, versionCode 6 / 0.1.5.
