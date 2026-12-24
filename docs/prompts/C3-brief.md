# C3 — Bilingual app, dual-time tip-offs, season phase, Prime Video, richer game/team data

Repo `/home/illan/Documents/coding/cestinha` (C1 + C1.1 + C2 built: 52 JVM tests green, version
`3 / 0.1.2`). Read `AGENTS.md`, `docs/prompts/C1-brief.md` + `C2-brief.md` (their review folds are
house rules) and the whole `app/src/main/java/br/com/cestinha/` tree first. New fixtures captured
2026-12-24 are committed under `app/src/test/resources/fixtures/` (list below). No new screens
except none — C3 is depth inside existing ones. Bump to `versionCode 4 / versionName "0.1.3"`.
No commit/push. Do not edit fixtures, `docs/prompts/`, `docs/reviews/`.

## New fixtures (read them, exact shapes)

- `season_type2.json`, `season_type5.json`, `season_type3.json` — core API season types for 2027:
  `name`, `startDate`, `endDate` (`Regular Season` 2026-10-20T07:00Z → 2027-04-12T06:59Z;
  `Play-In Season` 2027-04-12T07:00Z → 2027-04-17T06:59Z; `Postseason` 2027-04-17T07:00Z →
  2027-06-26T06:59Z). No seconds — use the existing `OffsetDateTime` parse. Live endpoint:
  `https://sports.core.api.espn.com/v2/sports/basketball/leagues/nba/seasons/{year}/types/{2,5,3}`,
  year from `standings.season.year` (add it: root `season.year` = 2027).
- `standings_divisions.json` — `…/standings?level=3`: `children[]` conferences (2) each with
  `children[]` divisions (3), each `standings.entries[]` (5) in the same team/stats shape
  (`team` no colour, `logos[]`, stats include `wins`, `losses`, `winPercent`, `playoffSeed`,
  `avgPointsFor`, `avgPointsAgainst`, `differential`, `Home`, `Road`, `Last Ten Games`, `streak`).
  Names: `Atlantic`/`AT`, `Central`/`CE`, `Southeast`/`SE`, `Northwest`/`NW`, `Pacific`/`PA`,
  `Southwest`/`SW`. Entry order is arbitrary — sort/position by computed win pct (wins/(wins+losses)),
  ties by wins, never by list index.
- `summary_lal.json` — event `401910184`, DEN 132 × LAL 110 (now final; boxscore 15 athletes per
  team): `winprobability[]` 488 items `{homeWinPercentage, tiePercentage, playId}`, first 0.633,
  **last 0.0**; `injuries[]`: LAL → Luka Doncic (`status` "Day-To-Day", `type.description`
  "day-to-day", `details.detail` "Bruise"), DEN → Trevon Brazile (Out, Sprain).
- `summary.json` (existing): `winprobability` 465 items (last 1.0), `injuries` ATL 5 / DET 3,
  status post. `news.json` is for a later phase — do not use in C3.

## A. Bilingual app — PT (default) + EN, switch top-right of Jogos

- Add `androidx.appcompat:appcompat:1.7.0` (verified on google maven); `MainActivity` extends
  `AppCompatActivity`; app theme parent becomes `Theme.AppCompat.NoActionBar` keeping the same
  windowBackground `@color/ground`, transparent system bars, light-icons setup. Keep
  `enableEdgeToEdge` behaviour and the existing XML files otherwise.
- `values/strings.xml` stays the PT source of truth; add `values-en/strings.xml` with **every**
  string translated (PT and EN key sets must match 1:1 — write a JVM test that loads both
  compiled tables? not possible on plain JVM; instead check by script/grep during the audit and
  report counts). Persist via AppCompat per-app locales: manifest service
  `androidx.appcompat.app.AppLocalesMetadataHolderService` (`enabled=false`, `exported=false`)
  with meta-data `autoStoreLocales=true`; switch with
  `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("pt-BR" | "en"))`.
- Toggle UI: compact pill at the top-right of the **Jogos header only** (not Tabela/Times), 48 dp
  touch target, shows `PT · EN`, current one in accent/bold, tap the other to switch; state
  comes from the current locale, no local flag.
- Every hardcoded `Locale("pt","BR")` / pt-only formatter in UI + helpers must follow the current
  locale: dates, weekdays, `dd MMM`, and the date-strip weekday labels must render in the app
  language (e.g. `December 23` / `23 de dezembro`; `Wed` / `qua`). Use the configuration locale
  (`LocalConfiguration.current.locales[0]` or a small helper). 24 h times in both languages.
  Team/player names and ESPN headlines remain as ESPN sends them.
- Position labels in roster (Armador/Ala/Pivô ↔ Guard/Forward/Center), phase names, countdowns,
  flags: all string resources.

## B. Tip-off time in local zone + original ET in parentheses

- One formatting helper (pure, testable) `formatTipOff(instant, locale, localZone, etZone)` →
  local `HH:mm`; when the local zone's offset at that instant differs from
  `America/New_York`'s, append ` (HH:mm ET)`; when they match, just `HH:mm`. 24 h both languages.
  `ET` label is literal.
- Apply on: Jogos game cards for scheduled games (status pill / time line), Jogo detail header
  for scheduled games, and Time page schedule rows (keep the `dd MMM · ` date prefix there).
  Date grouping and the day strip are unchanged — do NOT add weekday/next-day hints.
- Tests: `2026-12-25T17:00Z` with local `America/Sao_Paulo` → `14:00 (12:00 ET)`; same instant
  local `America/New_York` → `12:00`; `2026-12-24T03:00Z` local `America/Sao_Paulo` →
  `00:00 (22:00 ET)`; a July (DST) case where NY is UTC-4, e.g. `2027-07-10T23:30Z` local
  `America/Sao_Paulo` → `20:30 (19:30 ET)`.

## C. Season phase + countdown ("where are we, how long to the playoffs")

- Data: `SeasonInfo(regularStart, regularEnd, playInStart, playInEnd, playoffsStart, playoffsEnd)`
  in domain models; `NbaSource.season(year): Fetched<SeasonInfo>`; `EspnNbaSource` hits the three
  core URLs and `EspnParser` parses each type payload (`name` not needed; parse dates; missing a
  type → that field null). `NbaRepository.season()` caches under `/season-<year>` (single file
  containing a combined JSON body you build, or cache the three — your call, key must be stable
  and stale fallback must still work). `TabelaViewModel` loads season info alongside standings
  (one state; if season fetch fails keep standings and omit the card).
- Pure helper `seasonSnapshot(info, now, zone)` → `phase` ∈ `REGULAR` (before regularEnd),
  `PLAY_IN` (regularEnd..playInEnd), `PLAYOFFS` (playoffsStart..playoffsEnd), `OFFSEASON` (after),
  plus `daysToPlayIn`, `daysToPlayoffs` (whole days from local date diff, null when in the past),
  and `gamesPlayedAvg` (rounded mean of wins+losses across the shown conference entries), `82`.
  `Play-in` starts on regular season end date (`2027-04-12`). Test the boundary around
  `2027-04-12T06:59Z` / `2027-04-12T07:00Z`, before regular start, and after the Finals;
  with now = 2026-12-24T09:48Z → REGULAR, daysToPlayIn 108, daysToPlayoffs 113 (compute by local
  dates; pick one server zone constant and test in it).
- UI: a **Fase da temporada** card at the top of Tabela, above the `Leste/Oeste` tabs:
  - 4-step rail `Temporada regular · Play-in 12 abr · Playoffs 17 abr · Finais 26 jun` (localized
    dates via `dd MMM`, active step accent, done steps muted/checked), current phase as title;
  - countdown line: `Faltam 108 dias para o Play-in · 113 para os Playoffs` (singular/plural via
    plurals; when in Play-in/Playoffs switch wording to the next milestone);
  - progress line: `Cada time joga 82 · média de 30 jogos disputados, ~52 restam` (rounded ints).
  - compact, one card (surface, 22 dp radius) with 16 dp padding; no stepper animation; hide the
    whole card when `SeasonInfo` is null. In `Chave`, add one line under the projection line:
    `Play-in em 12 abr · Playoffs em 17 abr` (with the countdown in parentheses, same helper).
- Tests with season types fixtures + snapshot helper; include the null season-info path.

## D. Prime Video on game cards

- Domain helper `Game.isPrimeVideo()` = any broadcast equals `Prime Video` case-insensitive
  (fixture: HOU@PHI and DEN@LAL true; every other game false; 1 false / 1 true in the pre
  fixture check).
- `PrimeVideoBadge` composable in `ui/components` (hand-drawn, no images): compact pill in
  Amazon blue `#00A8E1`, lowercase `prime video` in white (bold `prime`, regular `video`) with
  the smile arc under `prime` drawn via Canvas, readable on the dark surface, 12 sp text,
  contentDescription `Prime Video`. Size ~ 22 dp tall, non-interactive.
- Place: **every** Jogos game card (scheduled, live, final) in the card's top row next to the
  status pill so Prime games pop; Time page schedule rows for Prime games (small badge);
  Jogo detail: show the badge in the broadcast row, then any other broadcaster names beside it.
- Filter: a single toggle chip on Jogos (under the day strip, left-aligned, the badge visual acts
  as the chip, plus a `Só` style indication when active or an outlined/filled state; 48 dp touch
  target, contentDescription states on/off). When on, only Prime Video games of the selected day
  are listed in all sections; empty state `Nenhum jogo no Prime Video neste dia.`; filter state
  survives day changes and rotation (ViewModel or nav state); no effect on other screens.
- Tests: `isPrimeVideo()` on fixtures; filtering function; nothing else.

## E. Richer standings data on the Time page

- Data: `NbaSource.divisions()` → `…/standings?level=3` parsed into
  `DivisionStandings(name, abbreviation, conferenceAbbreviation, entries: List<StandingEntry-like>)`
  (reuse `StandingEntry`; no conference needed beyond the name); cached `/standings-divisions`
  in `NbaRepository`.
- `TeamViewModel` also loads standings + divisions (reuse cached calls) and finds the team's
  entry by `team.id` (never abbreviation-only if id known; the standings team ids match the
  catalog ids). Add a **Classificação** card on the Time page above the tabs (or as first block in
  the Jogos tab; pick the one that does not push the roster down too far — recommend directly
  under the header, above the segmented tabs, compact):
  - `3º no Leste · 2º na Divisão Atlântico` (localized division names? keep ESPN names translated
    via a small map for the 6 divisions in strings: Atlântico/Central/Sudeste/Noroeste/Pacífico/
    Sudoeste ↔ Atlantic/Central/Southeast/Northwest/Pacific/Southwest; seed ordinal `3º` / `3rd`);
  - `22–8 · 73,3% · GB —`; second line: `Casa 12–4 · Fora 10–4 · Últimos 10 10–0 · Sequência W10`;
    third: `PPG 118,6 · Contra 112,1 · Saldo +6,5` (from `avgPointsFor`, `avgPointsAgainst`,
    `differential` displayValues; format comma decimals in PT / dot in EN via locale).
  - Card hidden if no entry; stale/refresh behaviour stays as the page's.
- Tests: parse divisions fixture (6 divisions × 5, BOS in Atlantic), division position helper
  (win pct sort), team splits from `standings.json` (BOS Home `12-4`? verify in fixture — use
  real values), ordinal formatting both languages (1st/2nd/3rd/4th; 1º/2º/3º/4º).

## F. Live extras on Jogo detail

- Parse from `summary`: `winProbabilityHome: Double?` = last item's `homeWinPercentage` clamped
  0..1 (only meaningful live; keep parsing always); `injuries: List<TeamInjuries>(teamAbbreviation,
  players: List<Injury(displayName, status, detail)>)` — `status` from `status` or
  `type.description`, `detail` from `details.detail` (prefer `side + " " + detail`? keep the
  short `detail` text, e.g. `Bruise`, `Sprain`; include `details.location` only if short; decide
  and keep it one short line per player).
- UI on Jogo detail:
  - **Probabilidade de vitória** section only when `state == LIVE` and value != null: a single
    split bar (home colour vs away colour, 8 dp tall, rounded) with `HOME 63%` left / `AWAY 37%`
    right (integers, sum 100) and the section title; compact. Never show for pre/post.
  - **Desfalques** section whenever injuries exist (any state): per team with players, a muted
    team tag then rows `Luka Doncic · Dia a dia · Bruise` (localize the common statuses:
    Day-To-Day → Dia a dia, Out → Fora, Injured List/IL → Lista de lesionados, Questionable →
    Dúvida, Game Time Decision/GTD → Decisão no dia; unknown → show raw); keep status labels in
    both languages; rows 12–13 sp, max 2 lines, no card per player.
- Tests from `summary_lal.json` (winProbabilityHome = 0.0; LAL Doncic Day-to-Day Bruise; DEN
  Brazile Out Sprain) and `summary.json` (ATL 5, DET 3, winProbabilityHome 1.0); missing/null
  fields parse to null/empty, no crash.

## Non-goals for C3 (explicit)

News tab, favorites, notifications, "Destaques da noite", widgets, filter-by-broadcaster beyond
Prime, standings as a new tab, dark/light switch, any change to day grouping/sections order,
any change to cache semantics, any new third-party dependency except `appcompat 1.7.0`.

## Gates & hand-off

- `ANDROID_HOME=/home/illan/Android/Sdk ./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --rerun-tasks`
  green; report the real JUnit counts. Report at `docs/reports/C3-report.md` — open with your
  opinion, then files, test counts, interpretations/deviations. Do not write a long report into
  that same path before your final message (the runner overwrites it with the final message);
  if you want a long report, put it at `docs/reports/C3-notes.md` and keep the final message
  complete on its own.
- Audit: every new user-visible string present in both `values/` and `values-en/` (same keys);
  no hardcoded pt/en UI literals in Kotlin; no untranslated leftover.
- Leave the tree uncommitted; Hermes verifies and commits.
