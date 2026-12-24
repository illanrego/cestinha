# C1 — Cestinha v1: a personal, modern NBA app for Android

Repo: `/home/illan/Documents/coding/cestinha` (read `AGENTS.md` first; the Gradle scaffold
already builds — a placeholder `MainActivity` and placeholder launcher icon are in place and must
be replaced).

## Why

The owner watches NBA games and keeps wanting quick info (today's games, a boxscore, a team's
roster, its next games) without walking to a PC. The official app is disliked. This is his own
minimal app: fast, dark, handsome, PT-BR, no account, no ads, no tracking. One user, sideloaded.

## Scope — three surfaces

1. **Jogos** (home) — scoreboard for an NBA day. A 7-day strip centred on today (today-3 .. today+3)
   selects the day (`?dates=YYYYMMDD`). Games are grouped into sections in this order when
   present: live (`AO VIVO`), scheduled, finished — each group with a small uppercase micro-label.
   Each game card: status, both teams (logo, abbreviation, name), score, winner emphasis.
   Pull-to-refresh. Auto-refresh every 30 s while the screen is resumed, today is selected and any
   game is live or a scheduled game's start time has passed.
2. **Jogo** (detail) — header with both teams, score and status; for finished/live games:
   quarter-by-quarter linescores, leaders (points / rebounds / assists per team), and the full
   boxscore per team (starters first, then bench; DNP rows shown subdued with the reason if
   present) plus a short team-stat comparison. For scheduled games: a clean "not started" state
   with local date/time, venue, broadcasts and each team's season record. No play-by-play, no
   odds, no win probability.
3. **Times** (grid of the 30 teams) → **Time** (header tinted in the team colour, with a
   segmented switch between `Jogos` and `Elenco`):
   - Jogos: next 5 games (`Próximos`) and last 5 results (`Resultados`, W/L chip), each tapping
     into the game detail; a game that has not started may show its detail; game detail must not
     crash when boxscore/leaders are absent (pre-game summary payload).
   - Elenco: roster grouped by position (Guard / Forward / Center → `Armador`, `Ala`, `Pivô`),
     row = headshot, jersey number, name, position, age; height converted to metres (e.g. `1,93 m`).

Bottom navigation with two destinations — `Jogos` and `Times` — visible on those two roots only;
the detail screens are pushed with a back arrow. System back pops the stack; on a root it exits.

## Data source — ESPN site API (keyless, verified live 2026-12-23)

Base: `https://site.api.espn.com/apis/site/v2/sports/basketball/nba`
Send a normal `User-Agent`. Use `Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }`.
All fields below are confirmed against the captured fixtures in `app/src/test/resources/fixtures/`
(do not invent fields; parse defensively anyway — absent values are null, never a crash):

- `GET /scoreboard?dates=YYYYMMDD` → `fixtures/scoreboard.json` (20261223: 12 post + 3 live) and
  `fixtures/scoreboard_pre.json` (20261225: 5 pre).
  `events[].id`, `.date` (UTC ISO), `.status.type.state` ∈ `pre|in|post`, `.status.type.description`,
  `.status.type.shortDetail`, `.status.period`, `.status.displayClock`.
  `events[].competitions[0].competitors[]`: `homeAway` (`home`/`away`), `score` (string),
  `winner` (bool), `linescores[] {displayValue, period}`, `records[] {type:"total", summary}`,
  `team { id, abbreviation, displayName, shortDisplayName, name, location, color, alternateColor, logo }`.
  Venue: `competitions[0].venue.fullName`. Broadcasts: `competitions[0].broadcasts[].names[]`.
- `GET /summary?event={id}` → `fixtures/summary.json` (event `401910172`, final).
  `header.competitions[0].competitors[]` (same shape as scoreboard),
  `boxscore.teams[] { team, statistics[] { name, displayValue, label }, homeAway }`,
  `boxscore.players[] { team, statistics[0] { names[], athletes[] { athlete { displayName, shortName,
  jersey, position { abbreviation, displayName }, headshot { href } }, starter, didNotPlay, reason,
  stats[] } } }` — `stats[]` aligns by index with `names[]`
  (`MIN, PTS, FG, 3PT, FT, REB, AST, TO, STL, BLK, OREB, DREB, PF, +/-`).
  `leaders[] { team, leaders[] { name: "points"|"assists"|"rebounds", leaders[] { athlete { displayName }, displayValue } } }`.
  `gameInfo.venue.fullName`, `gameInfo.attendance`, `broadcasts[]`.
- `GET /teams` → `fixtures/teams.json`: `sports[0].leagues[0].teams[].team { id, slug, abbreviation,
  displayName, shortDisplayName, name, location, color, alternateColor, logos[].href }`.
- `GET /teams/{abbr}/roster` → `fixtures/roster.json` (BOS, 17 athletes): `athletes[] { id, displayName,
  shortName, jersey, position { abbreviation, displayName }, headshot { href }, age, height (inches),
  college?.name }`, `coach[] { firstName, lastName }`.
- `GET /teams/{abbr}/schedule` → `fixtures/schedule.json` (BOS, 83 events: 31 post, 52 pre):
  `events[].id`, `.date`, `competitions[0].competitors[]` with `score` as an **object**
  `{ value, displayValue }` here (not a string — handle both), `winner`, `homeAway`, `team {...}`,
  `status.type.state` inside `competitions[0].status` (season events carry it there, not on the event).

### NBA day = America/New_York

The `dates` parameter is the US Eastern calendar day of the slate, not the phone's day. Derive the
key from `Instant` in `ZoneId.of("America/New_York")` (e.g. `2026-12-24T00:00Z` is `20261223`).
Display tip-off and dates in the device's local zone, pt-BR formatting (24 h, `20:30`, `23 dez`).
"Today" for the day strip and auto-refresh is today in America/New_York.

## Data layer and caching

- `NbaSource` interface (suspend): `scoreboard(dayKey)`, `gameDetail(eventId)`, `teams()`,
  `roster(abbr)`, `schedule(abbr)` → domain models. `EspnNbaSource` implements it with OkHttp +
  kotlinx.serialization; DTOs are private to `data/`. Never leak DTOs or espn field names into UI.
- `NbaRepository` wraps the source with stale fallback: on network failure (IOException, timeout,
  HTTP error), retry the same request cache-only (`CacheControl.FORCE_CACHE` / `only-if-cached`) and
  return the cached result flagged `stale = true`. Surface `stale` in the UI as a single subtle
  banner (`Sem conexão · dados de HH:mm`) above the content; do not blank the screen.
- OkHttp: `Cache(File(cacheDir, "http"), 10 MB)`, connect 8 s, read 15 s. One shared client.
  Enable cache in the ImageLoader for Coil images too (Coil 3 with `coil-network-okhttp`).
- UI state per screen: `Loading` (only before any data exists) / `Content(..., refreshing, stale)` /
  `Error(message)`. Refresh keeps old content visible (no spinner swap). No crashes on any missing
  or unknown field.

## Design direction — "modern, good-looking, not overdone"

Dark-only, single theme. The screen is nearly black, content sits on soft panels, colour comes
from the teams and from one accent. No gradients in body content except the team header wash.
Concrete tokens:

- ground `#0A0D12`, surface `#131A24`, surfaceHigh `#1B2532`, hairline `#26313F`,
  text `#F4F7FA`, textMuted `#8E9BAB`, accent `#FF5C35` (live/selected/focus), win `#3DD68C`,
  danger `#FF6B6B`.
- Radii: cards 22 dp, chips/pills fully rounded, team header band 0 dp (edge-to-edge) or 28 dp bottom.
- Spacing: 20 dp horizontal screen padding, 18 dp card padding, 12 dp between cards, 8 dp grid.
- Type: default Roboto; micro-labels 11 sp, weight 600, letterSpacing 0.08 em, uppercase;
  card team abbr 16 sp/700; team name 13 sp muted; score 30 sp/700 with tabular figures
  (`fontFeatureSettings = "tnum"`); screen title 30 sp/700; section titles 15 sp/600.
- Team colour helper: normalise ESPN hex (6 digits, may be missing/invalid → fallback surfaceHigh),
  pick the readable foreground by WCAG luminance, and lift colours too close to the ground
  (e.g. mix 35 % white) so a dark team bar still reads. Use it for left edge bars on cards, the
  Team header wash (a horizontal/vertical blend of the team colour into ground), and W/L chips.
- Icons: do NOT add `material-icons-extended`. Use the core `Icons.*` set (ArrowBack, Refresh,
  Star, etc.) and hand-write two small `ImageVector`s (basketball, teams/shield) in
  `ui/components/AppIcons.kt`. Bottom `NavigationBar` with two items, tonal, active item accent.
- Motion: content crossfades via `AnimatedContent`; a pulsing dot (`rememberInfiniteTransition`,
  alpha 0.45→1, ~1.2 s) inside the live pill; press ripples are fine; nothing bouncy or confetti.
- Loading: first load shows 3 skeleton cards (rounded surface, subtle alpha shimmer) — not a bare
  spinner. Errors: compact card with one line and a `Tentar de novo` button.
- Empty day: `Nenhum jogo neste dia.` centred, muted, nothing else.
- Edge-to-edge with correct insets: status bar padding on top, nav bar handled by the
  `NavigationBar` / `navigationBarsPadding()` on detail screens. No content under the gesture bar.

Screen specifics:

- Jogos header: title `Jogos`, below it the selected day in pt-BR (`quarta, 23 de dezembro`).
  Day strip: 7 pills, each weekday initial + day number, today with an accent dot; selected pill
  filled with accent and on-accent text.
- Game card: status pill top-right; two team rows: 3 dp team-colour left edge bar, 28 dp logo
  (Coil `AsyncImage`, `contentScale = Fit`, placeholder = abbreviation monogram), abbreviation
  700, short team name muted, score right aligned 30 sp tabular. Winner score full text colour,
  loser score muted. Live pill: accent dot + `AO VIVO · 4º 11:05` (period ≥ 5 → `PROR`,
  clock from `displayClock`). Final: `ENCERRADO`. Scheduled: local `20:30`. Tapping the card opens
  the game; use a real ripple and `clickable` on the card with `Card`/`Surface` shape clipping.
- Jogo detail: pushed screen, top bar with back arrow and the two abbreviations (`ATL × DET`).
  Header panel with a gentle wash in both team colours, logos 56 dp, abbreviations, big scores
  (44 sp), status line. Then `Placar por período` table (quarters from `linescores`, team rows),
  `Líderes` (two columns, one per team, PTS/REB/AST), `Comparação` (FG%, 3PT%, Rebotes, Assistências,
  Erros — paired bars or two-value rows), and `Boxscore` per team (header row + player rows:
  Nome | MIN | PTS | REB | AST | FG | 3PT | +/-; starters first, bench after, DNP rows muted with
  reason). The table must fit a 360 dp-wide screen without horizontal scrolling; drop the least
  important columns or shrink type before clipping. Use `LazyColumn` for the screen; a plain
  `Column` for the fixed boxscore rows is fine.
- Times: 2-column grid (`LazyVerticalGrid`), each tile: 40 dp logo, abbreviation 700, location
  muted, 3 dp top or left colour bar, 20 dp radius. Sorted by location name.
- Time: header band tinted with team colour (readable foreground via the helper), logo 64 dp,
  location muted + `name` large; segmented `Jogos` / `Elenco`. Jogos tab: `Próximos` (next 5,
  `vs`/`@` + opponent logo + abbr + local date/time) and `Resultados` (last 5, W/L chip + score
  `121–113`). Elenco tab: coach line (`Técnico: Joe Mazzulla`) then position groups.

## Strings (pt-BR) — all in `res/values/strings.xml`

`Jogos`, `Times`, `Jogo`, `AO VIVO`, `ENCERRADO`, `Hoje`, `Ontem`, `Amanhã`, `Placar por período`,
`Líderes`, `Comparação`, `Boxscore`, `Pontos`, `Rebotes`, `Assistências`, `Próximos`, `Resultados`,
`Elenco`, `Técnico`, `Armador`, `Ala`, `Pivô`, `Tentar de novo`, `Sem conexão · dados de %s`,
`Nenhum jogo neste dia.`, `Ainda não começou`, `Transmissão`, `Local`, `Registro`, plus what else
the copy needs. Never quote pt-BR strings in chat replies; UI copy lives in the XML.

## Launcher icon

Replace the placeholder vectors with a proper, constructed adaptive icon (same structure:
`mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml` → `drawable/ic_launcher_foreground.xml`,
`drawable/ic_launcher_monochrome.xml`, ground `#0A0D12`): a basketball-derived mark built from
primitives, mirrored about the centre line (no hand-drawn asymmetry), art inside the central 66 dp
of the 108 dp viewport, max 3 colours, monochrome simplified (thick strokes, no hairlines). Keep
it simple and confident — this is a v1 mark, the owner will iterate on brand later.

## Tests (JVM, `app/src/test`, no Robolectric, no Android deps)

Read fixtures from `src/test/resources/fixtures/`. Minimum:

- Parsing: scoreboard (15 events; live game `Denver Nuggets at Los Angeles Lakers`, period 4,
  clock `11:05`, state `in`; a final with winner flag and linescores; the pre fixture has 5 events
  all state `pre`), teams (30), roster (17 athletes, coach Mazzulla), schedule (83 events; BOS
  next game 2026-12-25 vs MIA at 19:30Z; a played game with object scores), summary (boxscore for
  two teams, 13 athletes for ATL, 5 starters, leaders points/assists/rebounds for both teams,
  team stats FG% 41 for ATL, quarter linescores).
- NBA-day key: `2026-12-24T00:00:00Z` → `20261223`; `2026-12-23T23:59:59Z` → `20261223`;
  `2026-12-24T05:00:00Z` → `20261224`; DST edge (July) sanity.
- Domain helpers: status label mapping (live/final/pre, period ≥ 5 → PROR), tabular score text,
  winner selection, team colour contrast + lift, height inches→metres formatting (`74` → `1,88 m`),
  schedule next/last splitting relative to a fixed `now` (deterministic clock passed in).
- Repository stale fallback: fake `NbaSource` that throws on the first call and serves a fake
  cache-only result → `stale = true`; a success → `stale = false`; both paths return data.
- ViewModel: loading → content, refresh failure keeps previous content and sets stale, live
  refresh predicate (true only for today with a live game or a past-start scheduled game).
- Boundary rules: missing optional fields (no venue, no broadcasts, no leaders, no headshot,
  DNP list empty) parse to nulls/empty lists, never throw. A summary for a pre game (fetch event
  `401909098` is NOT required offline — build a minimal pre-game JSON inline in the test) must
  yield a scheduled detail without boxscore.

## Gates & hand-off

- `ANDROID_HOME=/home/illan/Android/Sdk ./gradlew :app:testDebugUnitTest :app:assembleDebug`
  must pass; report the real test counts from `app/build/test-results/`.
- `versionCode` stays `1`, `versionName` `0.1.0` (do not bump, do not commit, do not push). Leave
  the working tree with all changes so the orchestrator can review and commit.
- Report at `docs/reports/C1-report.md`. Open with your opinion: is this the right approach,
  what would you do differently, what do you expect to break. Then what you built, the file list,
  test counts, anything in the brief you had to interpret, and any deviation.
