# C1 — Cestinha v1: a personal, modern NBA app for Android

Repo: `/home/illan/Documents/coding/cestinha` (read `AGENTS.md` first; the Gradle scaffold
already builds — a placeholder `MainActivity`, manifest and placeholder launcher icon are in
place and must be replaced).

> **Review folds — implement these, not the original proposal where they disagree.**
> The plan review (`docs/reviews/C1-review.md`) checked the brief against the real fixtures.
> Every item below overrides the sections further down:
>
> 1. **Dates**: fixture timestamps omit seconds (`2026-12-24T00:00Z`). Parse with
>    `OffsetDateTime.parse(...).toInstant()`, never `Instant.parse`. Test with the real strings.
> 2. **Identity is `team.id`, never array position.** In `summary.json` header order is
>    ATL→DET but `boxscore.players`/`boxscore.teams` are DET→ATL; leaders are ATL→DET. ATL has
>    **12** athletes, DET **13**; ATL FG% is **59**, DET **41**. Join every section by team id.
> 3. **Summary payload shapes differ from scoreboard**: header competitors use
>    `record[] {type, summary}` (not `records[]`), `linescores[] {displayValue}` with **no
>    `period`** (careful: no index of period — cap by team count), team logo in `team.logos[]`,
>    status at `header.competitions[0].status`, games at
>    `header.competitions[0].broadcasts[]` with `media.shortName`/`shortName` (root
>    `broadcasts` is empty on this payload), venue at `gameInfo.venue.fullName`.
> 4. **Status mapping is not just three states.** Fixture has `STATUS_IN_PROGRESS` (`in`),
>    `STATUS_END_PERIOD` (`in`, clock `0.0` — "FIM DO PERÍODO"), `STATUS_FINAL` (`post`, incl.
>    OT finals), `STATUS_SCHEDULED` (`pre`). Keep `status.name` in the model, map the known
>    names to PT labels + an `unknown` fallback (never crash, never show a raw English label).
>    Hide pre-game `"0"` scores; winner/loser emphasis only on `post`.
> 5. **Cache is a repository-owned file cache, not the OkHttp HTTP cache.** OkHttp only caches
>    responses with cacheable headers, which ESPN does not guarantee; cache-only retries are not
>    reliable. `NbaSource` returns `Fetched<T>(data, origin, fetchedAtEpochMs)`; the repository
>    writes each successful raw JSON body to `filesDir/cache/<key>.json` with a timestamp
>    sidecar (key = path + query). Network first; on IOException / non-2xx / parse failure read
>    that file and return `origin = CACHE, stale = true` keeping the original `fetchedAt`. A
>    cache miss with network failure is an error state. Test all of it on the JVM with a temp
>    dir and a fake source (success, cached fallback, cache miss, malformed body, HTTP error).
> 6. **Refresh failure ≠ disconnected.** HTTP 500 or a bad payload while content is on screen
>    keeps the content, marks `refreshFailed = true` (subtle one-line notice, no banner over
>    what is already correct); the `Sem conexão · dados de HH:mm` banner appears only when the
>    shown data came from cache, and the timestamp keeps its original date when it is not today.
> 7. **Polling rules**: recompute "now"/today independently of the selected day; while the
>    screen is resumed, tick every 30 s and refresh the scoreboard when the selected day is the
>    current NBA day and a tracked game is live or a scheduled game's tip-off has passed —
>    including past Eastern midnight for a West-coast finish. Cancel when the screen leaves
>    RESUMED. A refresh in flight blocks starting another (no overlapping requests). A response
>    for an outdated key (day/event/team no longer selected) is dropped, never applied.
> 8. **Game detail owns its own refresh**: manual retry on error; while resumed, poll every
>    30 s for pre/in games; pre→live→final transitions replace the state; a missing section on
>    one refresh does not erase currently shown sections of another team. Cancel on pop.
> 9. **ViewModel scoping**: one Activity — never a bare unkeyed `viewModel {}` for per-entry
>    screens. Keep a keyed store for the route stack (game detail by event id, team by abbr),
>    clear entries on pop, recreate root state on tab switch, and make selected day, back stack,
>    team tab and scroll positions survive configuration change (`rememberSaveable` / state in
>    the nav holder). History back pops the stack; at a root it exits.
> 10. **All work is on a background dispatcher**; OkHttp calls are cancellable
>     (`suspendCancellableCoroutine` or Dispatchers.IO + `call.cancel()`), never on Main.
> 11. **Parsing is defensive**: explicit defaults for every optional field, `ignoreUnknownKeys`,
>     tolerant score parsing (string on scoreboard, `{value, displayValue}` object on schedule),
>     `height` is numeric `74.0` inches. Malformed JSON is an error state, never an empty day.
> 12. **DNP gating**: `didNotPlay` true (and/or empty `stats[]`); `reason` is present on players
>     who played too, so never show it for them. Map player stats through the `names[]` index,
>     never fixed column positions; tolerate reordered/missing columns.
> 13. **Team totals comparison** uses `fieldGoalPct`, `threePointFieldGoalPct`,
>     `totalRebounds`, `assists`, `totalTurnovers` (not the individual turnover count).
> 14. **Schedule splitting is by status, not time**: next = `pre` sorted ascending, results =
>     `post` sorted descending, live count as neither; W/L from the selected team's id; enrich
>     schedule team objects (no colour/displayName there) from the teams catalog; hide pre scores.
> 15. **Boxscore at 360 dp**: compact table of Nome | MIN | PTS | REB | AST only. Tapping a
>     player row expands a second, muted line with FG, 3PT, FT, STL, BLK, TO, PF, +/- (single
>     row expanded at a time is fine). DNP rows are muted and show the reason inline. No
>     horizontal scrolling, no text smaller than 12 sp, nothing silently truncated.
> 16. **Day strip** is a horizontally scrollable row of 7 day pills (weekday 3-letter pt-BR
>     `seg ter qua qui sex sáb dom` + day number) with 44 dp+ touch targets and a full-date
>     accessibility label; selected pill accent-filled. Never squeeze 7 targets into the gutter.
> 17. **Pull-to-refresh**: `androidx.compose.material3.pulltorefresh.PullToRefreshBox`
>     (`@OptIn(ExperimentalMaterial3Api::class)`), caller-owned `refreshing`; keep the empty and
>     error content inside the scrollable container so the pull gesture still works there.
> 18. **Insets once**: Scaffold applies padding and content consumes it — no extra
>     `statusBarsPadding`/`navigationBarsPadding` stacked on Scaffold content; detail screens
>     without a Scaffold use `statusBarsPadding` on the top bar only; force light system icons
>     (`enableEdgeToEdge(SystemBarStyle.dark(...))`); `LazyVerticalGrid` has bounded height,
>     is not nested in a vertical scroller, and uses stable team keys.
> 19. **Coil is installed, not just created**: `CestinhaApp` is registered in
>     `android:name`; set `SingletonImageLoader.Factory` with the shared OkHttp fetcher and its
>     own cache dir. Logos: draw the abbreviation monogram behind `AsyncImage` so loading/error
>     states still show the team mark.
> 20. **Animation**: key `AnimatedContent` on the loading↔content branch only, never on scores
>     or `refreshing`; stop the live-pulse when data is stale.
> 21. **Monochrome icon** needs transparent cut-outs for the seams (even-odd fill or a solid
>     silhouette without seams); an opaque black stroke disappears under tint. Themed-icon,
>     360 dp, font-scale, insets, rotation and restoration checks are the owner's on-device
>     pass — JVM tests cannot prove them.

## Why

The owner watches NBA games and keeps wanting quick info (today's games, a boxscore, a team's
roster, its next games) without walking to a PC. The official app is disliked. This is his own
minimal app: fast, dark, handsome, PT-BR, no account, no ads, no tracking. One user, sideloaded.

## Scope — three surfaces

1. **Jogos** (home) — scoreboard for an NBA day. A horizontally scrolling 7-day strip centred on
   today (today-3 .. today+3) selects the day (`?dates=YYYYMMDD`). Games are grouped into
   sections in this order when present: live (`AO VIVO`), scheduled, finished — each with a small
   uppercase micro-label. Each game card: status pill, both teams (logo, abbreviation, name),
   score, winner emphasis (finished only). Pull-to-refresh; auto-refresh per fold 7.
2. **Jogo** (detail) — header with both teams, score and status; for finished/live games:
   quarter-by-quarter linescores, leaders (PTS/REB/AST per team), team comparison, and the full
   boxscore per team (starters first, then bench; DNP per fold 12). For scheduled games: a clean
   "not started" state with local date/time, venue, broadcasts and each team's season record.
   No play-by-play, no odds, no win probability.
3. **Times** (grid of the 30 teams) → **Time** (header tinted in the team colour, segmented
   switch `Jogos` / `Elenco`): `Jogos` = `Próximos` (next 5) and `Resultados` (last 5, W/L chip),
   tapping opens the game; `Elenco` = roster grouped by position (`Armador`, `Ala`, `Pivô`) with
   headshot, jersey, name, position, age, height in metres (`1,88 m`), coach line at top.

Bottom navigation with two destinations — `Jogos` and `Times` — on those roots only; detail
screens are pushed with a back arrow. System back pops the stack; on a root it exits.

## Data source — ESPN site API (keyless, verified live 2026-12-23)

Base: `https://site.api.espn.com/apis/site/v2/sports/basketball/nba`. Send a normal `User-Agent`.
**The fixtures in `app/src/test/resources/fixtures/` are the contract — read them, do not assume.**

- `GET /scoreboard?dates=YYYYMMDD` → `scoreboard.json` (20261223: 12 post + 3 live incl.
  `STATUS_END_PERIOD` DAL–SAC) and `scoreboard_pre.json` (20261225: 5 pre).
  `events[].id`, `.date`, `.status.type.{name,state,description,shortDetail}`, `.status.period`,
  `.status.displayClock`. `events[].competitions[0].competitors[]`: `homeAway`, `score` (string),
  `winner` (bool), `linescores[] {displayValue, period}`, `records[] {type:"total", summary}`,
  `team { id, abbreviation, displayName, shortDisplayName, name, location, color, alternateColor, logo }`.
  Venue: `competitions[0].venue.fullName`. Broadcasts: `competitions[0].broadcasts[].names[]`.
- `GET /summary?event={id}` → `summary.json` (event `401910172`, final). Shapes per folds 2, 3, 4:
  `header.competitions[0].competitors[]` (score is a string, `record[]`, `linescores[]` no period),
  `boxscore.teams[] { team, statistics[] { name, displayValue, label }, homeAway }`,
  `boxscore.players[] { team, statistics[0] { names[], athletes[] { athlete { displayName, shortName,
  jersey, position { abbreviation, displayName }, headshot { href } }, starter, didNotPlay, reason,
  stats[] } } }`, `leaders[] { team, leaders[] { name: "points"|"assists"|"rebounds", leaders[]
  { athlete { displayName }, displayValue } } }`, `gameInfo.venue.fullName`, `gameInfo.attendance`,
  `header.competitions[0].broadcasts[]`.
- `GET /teams` → `teams.json`: `sports[0].leagues[0].teams[].team { id, slug, abbreviation,
  displayName, shortDisplayName, name, location, color, alternateColor, logos[].href }`.
- `GET /teams/{abbr}/roster` → `roster.json` (BOS, 17 athletes): `athletes[] { id, displayName,
  shortName, jersey, position { abbreviation, displayName }, headshot { href }, age, height (inches),
  college?.name }`, `coach[] { firstName, lastName }`.
- `GET /teams/{abbr}/schedule` → `schedule.json` (BOS, 83 events: 31 post, 52 pre, first upcoming
  MIA at BOS `2026-12-25T19:30Z`): `events[].id`, `.date`, `competitions[0].competitors[]` with
  `score` as object `{ value, displayValue }` (handle both shapes), `winner`, `homeAway`, `team {...}`,
  `status.type.state` inside `competitions[0].status`.

### NBA day = America/New_York

The `dates` parameter is the US Eastern calendar day of the slate, not the phone's day. Derive the
key from `Instant` in `ZoneId.of("America/New_York")` (e.g. `2026-12-24T00:00Z` is `20261223`).
Display tip-off dates in the device's local zone, pt-BR (24 h, `20:30`, `23 dez`). "Today" for the
day strip and auto-refresh is today in America/New_York.

## Data layer and caching

- `NbaSource` (suspend): `scoreboard(dayKey)`, `gameDetail(eventId)`, `teams()`, `roster(abbr)`,
  `schedule(abbr)` → `Fetched<domain model>`. `EspnNbaSource` does OkHttp + kotlinx.serialization;
  DTOs stay private to `data/`; never leak DTOs or ESPN field names into the UI.
- `NbaRepository` owns the file cache per fold 5 (`filesDir/cache/`, raw body + timestamp, key =
  path+query). No OkHttp HTTP cache needed (keep a plain client: connect 8 s, read 15 s, one
  shared client + dispatcher).
- UI state per screen: `Loading` (only before any data exists) / `Content(..., refreshing,
  stale, staleAt, refreshFailed)` / `Error(message)` — per fold 6. Refresh keeps content on screen.

## Design direction — "modern, good-looking, not overdone"

Dark-only, single theme. Nearly black screen, content on soft panels, colour from the teams and
one accent. No gradients in body content except the team header wash. Tokens:

- ground `#0A0D12`, surface `#131A24`, surfaceHigh `#1B2532`, hairline `#26313F`,
  text `#F4F7FA`, textMuted `#8E9BAB`, accent `#FF5C35` (live/selected/focus), win `#3DD68C`,
  danger `#FF6B6B`.
- Radii: cards 22 dp, chips/pills fully rounded, team header band 28 dp bottom corners.
- Spacing: 20 dp screen horizontal padding, 18 dp card padding, 12 dp between cards.
- Type: default Roboto; micro-labels 11 sp/600, letterSpacing 0.08 em, uppercase; card team abbr
  16 sp/700; team name 13 sp muted; score 30 sp/700 tabular (`fontFeatureSettings = "tnum"`);
  screen title 30 sp/700; section titles 15 sp/600.
- Team colour helper: normalise ESPN hex (6 digits, missing/invalid → surfaceHigh), readable
  foreground by WCAG luminance, lift colours too close to the ground (mix ~35 % white) so a dark
  team bar still reads. Used for card edge bars, the Team header wash, W/L chips.
- Icons: do NOT add `material-icons-extended`. Core `Icons.*` (ArrowBack, Refresh, …) plus two
  hand-written `ImageVector`s (basketball, teams/shield) in `ui/components/AppIcons.kt`.
  Bottom `NavigationBar`, tonal, active item accent.
- Motion: content crossfades via `AnimatedContent` (fold 20); pulsing dot in the live pill
  (alpha 0.45→1, ~1.2 s); no bounce, no confetti.
- Loading: first load shows 3 skeleton cards (rounded surface, subtle alpha shimmer), not a bare
  spinner. Error: compact card, one line, `Tentar de novo` button. Empty day:
  `Nenhum jogo neste dia.` centred, muted.

Screen specifics:

- Jogos header: title `Jogos`, the selected day in pt-BR below (`quarta, 23 de dezembro`).
  Day strip per fold 16.
- Game card: status pill top-right; two team rows with 3 dp colour bar, 28 dp logo (monogram
  behind `AsyncImage`), abbreviation 700, short name muted, score right aligned 30 sp tabular;
  winner full text, loser muted (post only). Live pill: pulsing dot + `AO VIVO · 4º 11:05`
  (`FIM DO PERÍODO` when period ended; period ≥ 5 → `PROR`), final `ENCERRADO`, scheduled local
  `20:30`. Whole card clickable with ripple inside the clipped shape.
- Jogo detail: top bar with back arrow and `ATL × DET`. Header panel with a gentle wash in both
  team colours, logos 56 dp, abbreviations, big scores 44 sp, status line. Then `Placar por
  período`, `Líderes` (two columns), `Comparação` (FG%, 3P%, Rebotes, Assistências, Erros — paired
  values), `Boxscore` per team (fold 15). `LazyColumn`; fixed stat rows in a plain `Column`.
- Times: 2-column grid, tile = 40 dp logo + 3 dp top/left colour bar, abbreviation 700, location
  muted, 20 dp radius; sorted by location.
- Time: header band tinted with the team colour (readable foreground via the helper), logo
  64 dp, location muted + name large; segmented `Jogos` / `Elenco`; Jogos tab rows: `vs`/`@`
  + opponent logo + abbr + local date/time; results show W/L chip + `121–113`; Elenco tab: coach
  line then position groups.

## Strings (pt-BR) — all in `res/values/strings.xml`

`Jogos`, `Times`, `Jogo`, `AO VIVO`, `FIM DO PERÍODO`, `PROR`, `ENCERRADO`, `ADIADO`, `CANCELADO`,
`Hoje`, `Ontem`, `Amanhã`, `Placar por período`, `Líderes`, `Comparação`, `Boxscore`, `Pontos`,
`Rebotes`, `Assistências`, `Próximos`, `Resultados`, `Elenco`, `Técnico`, `Armador`, `Ala`, `Pivô`,
`Tentar de novo`, `Sem conexão · dados de %s`, `Não foi possível atualizar`, `Nenhum jogo neste dia.`,
`Ainda não começou`, `Transmissão`, `Local`, `Registro`, plus helper plurals for live/finished group
labels. Never put pt-BR copy as Kotlin literals.

## Launcher icon

Replace the placeholder vectors with a proper, constructed adaptive icon (same structure:
`mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml` → `drawable/ic_launcher_foreground.xml`,
`drawable/ic_launcher_monochrome.xml`, ground `#0A0D12`): a basketball-derived mark built from
primitives, mirrored about the centre line, art inside the central 66 dp of the 108 dp viewport,
max 3 colours, monochrome per fold 21. Simple and confident — the owner iterates on brand later.

## Tests (JVM, `app/src/test`, no Robolectric, no Android APIs)

Read fixtures from `src/test/resources/fixtures/`. Minimum:

- Parsing against real fixtures: scoreboard (15 events; `Denver Nuggets at Los Angeles Lakers`
  live, period 4, clock `11:05`; the `STATUS_END_PERIOD` game maps to an "end of period" live
  state; OT final handled; pre fixture 5 events all pre), teams (30), roster (17 athletes, coach
  Mazzulla, height numeric), schedule (83 events; next MIA at BOS `2026-12-25T19:30Z`; played
  game with object score), summary (identities by `team.id`: ATL 12 athletes, DET 13; ATL 5
  starters; leaders PTS/REB/AST for both teams; ATL FG% 59, DET 41; header record `18-11`;
  linescores without period; broadcasts from header; venue `State Farm Arena`).
- NBA-day key: `2026-12-24T00:00:00Z` → `20261223`; `2026-12-23T23:59:59Z` → `20261223`;
  `2026-12-24T05:00:00Z` → `20261224`; summer DST sanity.
- Helpers: status label mapping incl. `STATUS_END_PERIOD`, OT, unknown; score hiding for pre;
  winner emphasis post-only; team colour contrast + lift; height `74.0` → `1,88 m`; schedule
  next/last splitting by status relative to a fixed `now` (injected clock).
- Repository file cache: success writes + returns NETWORK; failure with cache returns CACHE
  with original timestamp; cache miss + failure → error; malformed body → error, not empty.
- ViewModel: loading → content; refresh failure keeps content and sets `refreshFailed`; live
  refresh predicate true only for current NBA day with a live game or a past-start scheduled
  game; outdated response for another day is dropped; poll ticks are serialized (no overlap).
- Boundaries: missing venue/broadcasts/leaders/headshot, empty DNP list; a minimal inline
  pre-game summary parses to a scheduled detail with no boxscore.

## Gates & hand-off

- `ANDROID_HOME=/home/illan/Android/Sdk ./gradlew :app:testDebugUnitTest :app:assembleDebug`
  must pass; report the real counts from `app/build/test-results/` JUnit XML.
- `versionCode` stays `1`, `versionName` `0.1.0`. Do not commit, do not push. Leave all changes
  in the working tree for the orchestrator to review and commit.
- Report at `docs/reports/C1-report.md`. Open with your opinion: is this the right approach,
  what would you do differently, what do you expect to break. Then what you built, the file list,
  test counts, anything you had to interpret, and any deviation from this brief.
