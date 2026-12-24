# C3 — Bilingual app, dual-time tip-offs, season phase, Prime Video, richer game/team data

Repo `/home/illan/Documents/coding/cestinha` (C1 + C1.1 + C2 built: 52 JVM tests green, version
`3 / 0.1.2`). Read `AGENTS.md`, `docs/prompts/C1-brief.md` + `C2-brief.md` (their review folds are
house rules) and the whole `app/src/main/java/br/com/cestinha/` tree first. New fixtures captured
2026-12-24 are committed under `app/src/test/resources/fixtures/` (list below). C3 is depth inside
existing screens only (no new screen). Bump to `versionCode 4 / versionName "0.1.3"`.
No commit/push. Do not edit fixtures, `docs/prompts/`, `docs/reviews/`.

> **Review folds — implement these, not the original text where they disagree**
> (`docs/reviews/C3-review.md`; every number below was checked against the fixtures):
>
> 1. **Broadcast extraction must read both shapes, everywhere.** Scoreboard uses
>    `broadcasts[].names[]`; schedule and summary `header.competitions[0].broadcasts[]` use
>    `broadcasts[].media.shortName`. One shared extractor used by every mapper; `schedule.json`
>    really contains `Prime Video` entries (this is how the Time page can badge them) and
>    `summary.json`'s header has only NBA League Pass. `scoreboard_pre.json` has 0 Prime games;
>    `scoreboard.json` has 2 (HOU@PHI, DEN@LAL). Test all shapes + a synthetic scheduled Prime
>    game built in-memory.
> 2. **Season cache contract is explicit.** `NbaSource.season(year): Fetched<SeasonInfo>` +
>    `parseSeason(raw)`; the source builds ONE JSON envelope `{regular, playIn, playoffs}` from
>    the three type payloads inside the network call (so one `rawBody` is cached), and the
>    repository caches it under `/season-<year>` through the normal `cached()` path. A partial
>    fetch failure = that request failed (throw inside the network lambda); NEVER pair fresh
>    data with a stale/partial body, and never overwrite a good cache after a failure.
> 3. **Missing optional data ≠ failed request.** If a type payload parses but has null dates,
>    return `SeasonInfo` with null fields (no fallback banner); only transport/parse errors use
>    `FallbackReason`. Rethrow `CancellationException` everywhere. Test: second/third type call
>    fails, malformed envelope, cold fallback, cancellation.
> 4. **Optional fetches must not gate existing UI.** Tabela publishes standings as soon as
>    standings is in (season card appears/hides independently, no skeleton swap back); Time page
>    renders roster/schedule even if standings/divisions fail and reports its own
>    `refreshFailed`/stale per section (extend `TeamViewModel` state so a failed
>    standings/divisions refresh does not clear the page or silently look fresh).
> 5. **Locale must not be baked into the model.** C2's `StandingEntry` stores preformatted
>    `winPct`/`gamesBehind` strings built in pt-BR at parse time. Change `StandingEntry` to keep
>    numbers/raw (`wins`, `losses`, `winPctValue: Double?`, `gamesBehind: Double?`, plus the
>    existing display strings only where they are pure data like `streak`, `lastTen`) and format
>    at render time with the current locale. Add `homeRecord`, `roadRecord`
>    (`Home`/`Road` displayValues), `pointsFor`, `pointsAgainst`, `differential` to the entry.
>    Parameterise the existing `formatWinPercentage`/`formatGamesBehind` helpers by locale
>    (default current) and keep the existing tests passing (adapt them).
> 6. **Phase boundaries**: `PRESEASON` before `regularStart`; `REGULAR` from `regularStart` to
>    `regularEnd` (exclusive); `PLAY_IN` from `regularEnd` to `playInEnd` (exclusive);
>    `PLAYOFFS` from `playoffsStart` to `playoffsEnd` (exclusive); `OFFSEASON` after. Use the
>    real timestamps (`regularEnd 2027-04-12T06:59Z`, `playInStart 2027-04-12T07:00Z`,
>    `playoffsStart 2027-04-17T07:00Z`, `playoffsEnd 2027-06-26T06:59Z`): no one-minute gaps and
>    no "play-in starts a minute early". If any required boundary is null → phase `UNKNOWN` and
>    the card is hidden. Show `Pré-temporada` / `Playoffs` / `Entressafra` labels localized.
> 7. **Countdowns are 109 / 114 days, computed in `America/New_York`.** Days are
>    `ChronoUnit.DAYS.between(LocalDate.now(NY), targetDate in NY)` from the fixture dates: on
>    2026-12-24 → Play-in 109, Playoffs 114 (verify with the helper, test midnight ET edges and
>    a DST-crossing date). Past/zero targets: show 0 wording ("começa hoje"/"em andamento")
>    instead of negatives. Compute "now" from a clock passed in; recompute on resume (and when
>    the app stays open across midnight while visible, a lightweight `LifecycleResumeEffect` +
>    recompute on refresh is enough — NO polling added).
> 8. **Do not call Jun 26 "Finais".** The 26 Jun date is the end of the postseason (`endDate`),
>    not a Finals start. Rail step 4 = `Fim dos playoffs · 26 jun` (EN `Postseason ends · Jun 26`).
> 9. **Default language rule**: follows the system on first launch — `values/` PT default,
>    `values-en/` for English devices, other languages fall back to PT (document in the report);
>    the pill writes an explicit locale. Use `LocalConfiguration`/locale-aware formatters keyed
>    by locale so retained data re-renders after a switch.
> 10. **Switch locale only from the click handler** (`AppCompatDelegate.setApplicationLocales`),
>     never during composition; no `configChanges` hacks. AppCompat recreates the activity —
>     `AppNav`, per-entry ViewModels and `rememberSaveable` state must survive (they are keyed by
>     entry id; verify with existing nav tests + a note in the report).
> 11. **Theme/insets**: `Theme.AppCompat.NoActionBar` parent; keep the window background and
>     explicit dark system-bar style (`enableEdgeToEdge(SystemBarStyle.dark(...))` on every
>     creation — XML alone is not enough on targetSdk 35). Keep `CestinhaTheme` as is.
> 12. **Dates are built per locale**, not by swapping words: PT `EEEE, d 'de' MMMM` / `d MMM` /
>     `dd MMM · HH:mm`; EN `EEEE, MMMM d` / `MMM d` / `MMM d · HH:mm`. Introduce one
>     `appLocale()`/formatter helper reading `LocalConfiguration` and replace the hardcoded
>     `Locale("pt","BR")` usages (Scoreboard day subtitle + strip, Common status/time, Game and
>     Team schedule rows, Bracket timestamp). Day-strip weekday abbreviations come from
>     `DayOfWeek.getDisplayName(SHORT, locale)`.
> 13. **Contract changes touch every fake**: add `season(year)` + `divisions()` to `NbaSource`
>     (with parsers) and `season()`/`divisions()` to `NbaRepositoryContract`; update all test
>     fakes (`NbaRepositoryTest`, `ScoreboardViewModelTest`, `StandingsViewModelsTest`,
>     `TeamViewModelTest`, etc.). New model fields get defaults so existing constructors compile;
>     existing 52 assertions stay valid or are adapted only where the model changed (say which).
> 14. **Tabela layout**: keep the fixed header (title + season subtitle + `Ver chave`). Move the
>     season-phase card, the `Leste/Oeste` tabs and the legend INTO the scrollable list (items
>     before the rows) so the 15 rows + card never squeeze each other. The phase rail wraps
>     (2×2 grid on 360 dp, not 4 columns); countdown is allowed two lines. The per-conference
>     `LazyListState` stays separate and saveable; `Ver chave` remains visible at all times.
> 15. **Prime badge contrast**: white on `#00A8E1` is 2.73:1 — too low. Use a darker Prime-like
>     blue fill `#0F79AF` with white text/smile (≈4.8:1). Min height 24 dp, text 12 sp, fill in
>     the card's top row may wrap with the status pill instead of overflowing; content
>     description "Prime Video"; non-interactive on cards. On the filter chip it needs real
>     toggle semantics (`stateDescription` on/off, role Button, 48 dp target).
> 16. **Win-prob bar**: no `weight(0f)` (crashes) — draw two proportional rectangles on a
>     Canvas/Box with fractions, or omit zero-width segments. Handle 0.0, 1.0, 0.5 and
>     non-finite/null → hide the section. Resolve home/away from the detail's homeAway flags;
>     round the home percentage once and derive the complement (sum 100). Live test = synthetic
>     detail state, since both captured summaries are final.
> 17. **"LIVE" means `status.isLive`** (state `in`, incl. end-of-period/halftime), not an
>     equality check on a non-existent enum value. Probability section visible only then and
>     when value is present; injuries section visible whenever a team has players.
> 18. **Fixtures facts**: `scoreboard_pre.json` has 5 events, 0 Prime (correct the claim);
>     `scoreboard.json` 15 events, 2 Prime. BOS in `standings.json`: seed 1, Atlantic 1st, Home
>     `12-2`, Road `10-6`, `22-8`, 73.3%, Last 10 `10-0`, streak `W10`, PPG 113.6, against 104.5,
>     diff +9.1. Use these in tests.
> 19. **Division rank is independent from the conference seed**: compute inside each division
>     separately (win pct desc, wins desc, then abbreviation asc as deterministic tiebreak);
>     0-0 teams sort last deterministically. Conference seed comes from `playoffSeed` untouched.
> 20. **Restored team routes**: `team:BOS` restores without a Team object. `TeamViewModel`
>     resolves the catalog team FIRST, then matches standings/divisions by `team.id` (abbrev
>     fallback only when the id is absent); never match division ranks on the placeholder.
> 21. **`seasonSnapshot` takes the entries** (or the daylight average games played) as an
>     explicit argument — it cannot compute games played from SeasonInfo alone. Empty entries →
>     no games-progress numbers (show only phase/countdown); ints rounded, `82` games constant.
> 22. **No assumed request reuse**: each repository call is network-first. Tabela/Bracket fetch
>     standings once per load, read the year from it, then request season; Team page fetches
>     standings, divisions, roster, schedule once per refresh (concurrently where possible) and
>     isolates failures. `standings?level=3` stays on `site.web.api.espn.com` (`STANDINGS_URL`
>     + `?level=3`).
> 23. **Prime filter is presentation-only**: store the flag beside `UiState` (ViewModel or nav,
>     saveable) so day resets/refresh don't clear it; filter rendered sections only AFTER
>     computing sections/counts from ALL fetched games; auto-refresh/polling decisions still use
>     the full list; test day change, empty filter result, refresh, retention across rotation,
>     and that polling keeps running when the filtered result is empty while a game is live.
> 24. **Broadcast row**: one shared composable used for pre, live and post on Jogo detail —
>     Prime badge, other broadcasters beside it with wrapping, Prime names removed
>     case-insensitively from the text list; the current `Pregame`-only row is not enough.
> 25. **Time page**: the classification card does NOT become a fixed header — put it as the
>     first list item inside the Jogos tab's LazyColumn (scrolls with content), wrap splits into
>     rows; on Jogos cards the dual-time / Prime badge go below or beside status so scores keep
>     room at 360 dp.
> 26. **Injuries**: path `injuries[].injuries[]` with `athlete.displayName`, `status`
>     (fallback `type.description`), `details.detail`; keep the team's id/abbr; blank fields
>     omit separators instead of rendering `· ·`; do not truncate names/statuses to two lines
>     (let them wrap). ESPN detail/status text is data and is exempt from translation; the
>     known status map: Day-To-Day→Dia a dia, Out→Fora, Questionable→Dúvida, GTD/Game-Time
>     Decision→Decisão no dia, Injured List→Lesionado; unknown → raw value.
> 27. **String parity is a JVM test, not a manual count**: parse `src/main/res/values/strings.xml`
>     and `values-en/strings.xml` (plain XML in the test) and assert: same string keys, same
>     plural keys & quantities, same `%` placeholder signatures per key (positions/types),
>     no stray `%%`/unsupported escapes, all `translatable=false` keys exempt explicitly.
>     99 strings + 4 plurals existed at C2 baseline; add the new ones to both.
> 28. **Ordinals & plurals**: implement PT ordinals `1º…15º` and EN `1st/2nd/3rd/4th…21st` with
>     the 11th–13th rule; use `<plurals>` for day counts (1 dia / N dias; `one`/`other` in EN),
>     test 1, 2, 11–13, 21, 22. Update `seed_number` usage + accessibility descriptions.
> 29. **Language pill**: two separate 48 dp targets `PT` and `EN` inside one pill (not one toggle
>     button), selected state exposed via semantics (`selected`), each with a localized
>     accessible name (`Português`/`English` or `Portuguese`/`English`), separator decorative.
>     Top-right of the Jogos header only; both targets stay visible in both languages.
> 30. **Gates**: add tests for cache isolation (standings ok / season fails), malformed season
>     envelope, optional-fetch cancellation, locale-independent parsing (model has no baked PT
>     strings), filter + polling, prime detection on all payload shapes, injuries/probability
>     parsing incl. zero/missing, ordinal/plural rules, string parity, season snapshot edges.
>     Report real JUnit counts and a PT/EN string key count. AppCompat persistence, RTL, font
>     scale and TalkBack stay owner-device checks.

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
