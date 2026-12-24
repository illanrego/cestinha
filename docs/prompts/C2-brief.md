# C2 — Tabela (standings by conference) + Chave (projected playoff bracket)

Repo: `/home/illan/Documents/coding/cestinha`. Read `AGENTS.md`, `docs/prompts/C1-brief.md` (the
review folds there are the house rules) and the existing code (`data/`, `ui/`) before writing.
C1.1 fixes are already in the tree (single logo fallback, theme Surface, reactive day strip).

## Why

The owner asked for "the positions and brackets": standings by conference with playoff zones, and
the playoff bracket picture. There is no playoff-series feed reachable (ESPN's seasonseries
endpoints 404 as of 2026-12-23), so the bracket is an honest **projection from today's seeds**,
labelled as such. Standings are live data.

## Data — verified endpoint, fixture committed

`GET https://site.web.api.espn.com/apis/v2/sports/basketball/nba/standings`
(host is `site.web.api.espn.com`, NOT the `site.api.espn.com` base the other calls use).
Fixture: `app/src/test/resources/fixtures/standings.json` (captured 2026-12-23). Read it, do not
assume shapes:

- `season.displayName` = `"2026-27"`.
- `children[]`: two conferences — `name` `"Eastern Conference"` / `"Western Conference"`,
  `abbreviation` `"East"` / `"West"`; each `standings.entries[]` (15).
- Entry: `team { id, location, name, abbreviation, displayName, shortDisplayName, logos[] }` —
  **no colour** in this payload (teams catalog is not fetched here; leave `color = ""` so
  `Team.color()` falls back; pushing `Screen.TeamDetail(abbr, team)` already re-resolves the team
  from the catalog in `TeamViewModel`). `logos[].href` is the crest.
- `stats[] { name, displayValue, ... }` — use only `playoffSeed`, `wins`, `losses`, `winPercent`
  (`.733`), `gamesBehind` (`-` for the leader), `streak`, `Last Ten Games`, `avgPointsFor`,
  `avgPointsAgainst`, `differential`. Entries arrive in **reverse** seed order (15 first) → sort
  ascending by seed; never trust array order.
- Fixture facts for tests: East seed 1 BOS `22-8`, GB `-`, streak `W10`; East seeds 7-10 = NY, CLE,
  CHI, IND; West seed 1 SA `26-6`; all 30 seeds 1..15 once per conference.

## Data layer additions

- `NbaSource`: add `standings()` and `parseStandings(raw)`; `EspnNbaSource` gets a second base URL
  for the web host; `NbaRepositoryContract` / `NbaRepository`: `standings()` through the same file
  cache (`cached` helper, key `/standings`).
- Domain: `Standings(season: String?, conferences: List<ConferenceStandings>)`;
  `ConferenceStandings(name: String, abbreviation: String, entries: List<StandingEntry>)`;
  `StandingEntry(seed: Int, team: Team, wins: Int, losses: Int, winPct: String, gamesBehind: String,
  streak: String, lastTen: String, pointsFor: String, pointsAgainst: String, differential: String)`.
  Derive `winPct` with a helper from `wins/(wins+losses)` formatted pt-BR one decimal (`73,3%`,
  `0-0` → `—`); `gamesBehind` `-` → `—`, `.` → `,`.

Pure helpers (tested):
- `enum class PlayoffZone { PLAYOFFS, PLAY_IN, OUT }`; `playoffZone(seed)`: 1..6 PLAYOFFS, 7..10
  PLAY_IN, else OUT.
- `BracketMatchups` for one conference: play-in pairs `(7,8)` and `(9,10)`; first round pairs
  `(1,8)`, `(4,5)`, `(2,7)`, `(3,6)` — seed-based only, using the sorted entries. No winners, no
  predictions, no fabricated series scores.

## UI

Dark theme tokens and components already exist (`ui/theme`, `TeamLogo`, `DataNotices`, `ErrorCard`,
`SkeletonCards`, `AppIcons`). Do not add dependencies.

1. **Bottom nav becomes 3 items: `Jogos` · `Tabela` · `Times`.** New `Screen.Tabela` and
   `Screen.Bracket` (pushed from Tabela). New hand-drawn `AppIcons.Standings` (podium/tier bars,
   same 24 dp stroke style as the existing two).
2. **`TabelaScreen`**: title `Tabela`, subtitle `Temporada 2026-27`; segmented `Leste` / `Oeste`;
   a thin legend row: green square `Playoffs` and accent square `Play-in`. List of 15 rows:
   seed number (tabular, muted, 24 dp), 3 dp zone bar (Win `#3DD68C` for 1-6, Accent `#FF5C35` for
   7-10, transparent/hairline for 11-15), `TeamLogo` 26 dp, abbreviation 700 + location muted
   small, right side stacked: `V-D` tabular and `%` muted; when GB is not `—` append a small
   `GB 2` line under the team. Subtle separators after seeds 6 and 10 (hairline) plus a micro-label
   `Play-in` before seed 7 and `Fora` before seed 11 — or one legend only if the dividers read
   cluttered; choose the cleaner one. Rows are clickable → `Screen.TeamDetail(abbr, team)`.
   Pull-to-refresh (`PullToRefreshBox`), `DataNotices` for stale/refreshFailed, `ErrorCard` retry
   with `Tentar de novo`, skeleton while loading. `ViewModel` follows the scoreboard pattern
   (repository, IO dispatcher, `UiState`), plus a `setResumed`-free simple refresh (no polling
   needed — classic standings change once a day).
3. **`BracketScreen`** (pushed, top bar back arrow + `Chave`): micro-label `PROJEÇÃO` and one line
   `Chave projetada pela classificação de hoje.`; then for each conference (Leste, then Oeste):
   conference title + `Play-in` block (two matchup rows: `7º NY × 8º CLE`, `9º CHI × 10º IND` with
   logos and abbreviations) + `1ª rodada` block (four matchup rows: 1v8, 4v5, 2v7, 3v6, each team
   line with seed number, logo, abbreviation). Muted footer: `Semifinais, finais de conferência e
   as Finais são definidas conforme os playoffs acontecem.` No empty placeholder boxes, no fake
   scores, no winners. Read the standings from the repository (cached shared with Tabela; the
   Bracket screen may simply load the same `standings()` and derive from it, with the same
   loading/error/stale handling).
4. Strings: all new copy in `strings.xml` pt-BR (`Tabela`, `Temporada %s`, `Leste`, `Oeste`,
   `Playoffs`, `Play-in`, `Fora`, `Chave`, `Projeção`, `Chave projetada pela classificação de hoje.`,
   `1ª rodada`, `Semifinais, finais de conferência e as Finais são definidas conforme os playoffs
   acontecem.`, `GB %s`), no Kotlin literals. Reuse existing strings where they fit.

## Tests (JVM, fixtures)

- Parse `standings.json`: 2 conferences × 15 entries, seeds 1..15 sorted ascending (fixture is
  stored 15→1), East seed1 BOS 22-8 / GB `—` / win% `73,3%`, West seed1 SA 26-6, East 7-10 =
  NY/CLE/CHI/IND, logo URL present, team color empty.
- `playoffZone` boundaries (1,6,7,10,11); win% formatting incl. 0-0 and rounding; GB `-` vs `3.5`.
- Bracket pairs: play-in `(7,8),(9,10)`, first round `(1,8),(4,5),(2,7),(3,6)` with real fixture
  teams resolved by seed.
- Repository: standings parsed from fake source, cached, fallback returns CACHE with timestamp.
- ViewModel: conference switch keeps content; refresh failure keeps content.
- Keep all 28 existing tests green.

## Gates & hand-off

- Bump `versionCode = 3`, `versionName = "0.1.2"` in `app/build.gradle.kts`. Do NOT commit/push;
  input files `docs/prompts/*`, `docs/reviews/*`, fixtures are off-limits to edit.
- `ANDROID_HOME=/home/illan/Android/Sdk ./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --rerun-tasks`
  must pass; report real counts from `app/build/test-results/`.
- Report at `docs/reports/C2-report.md`; open with your opinion (right approach? what breaks?),
  then what you built, files, test counts, deviations.
