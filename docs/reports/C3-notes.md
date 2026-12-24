# C3 implementation notes

## Opinion

C3 is the right depth-first release for Cestinha. The new data belongs in the existing game,
standings, and team surfaces, and the implementation keeps those additions behind the current
domain/repository boundaries instead of introducing new screens or infrastructure. The most
important architectural improvement is that locale-sensitive presentation is no longer stored in
standings models; retained data can now re-render correctly after AppCompat recreates the activity.

The highest-risk areas on a phone are density and accessibility rather than data correctness: the
season rail, classification card, Prime/status combinations, English expansion, large font scale,
and TalkBack order need the owner-device pass. The code and JVM tests cover the contracts but do
not substitute for those checks.

## What changed

- Bumped the app to `versionCode 4` / `versionName 0.1.3`.
- Added only `androidx.appcompat:appcompat:1.7.0`, changed the activity to
  `AppCompatActivity`, changed the XML parent to `Theme.AppCompat.NoActionBar`, and registered
  AppCompat locale persistence. Existing Compose theming and explicit dark edge-to-edge system
  bars remain in place.
- Added complete `values-en` resources plus a JVM XML parity test. The default `values` table is
  PT-BR. First launch follows the system: English devices select English; Portuguese and all
  unsupported languages use Portuguese. Explicit PT/EN choices persist through AppCompat.
- Added a two-target, selected-semantic PT/EN pill to the Jogos header and kept locale switching
  strictly inside click handlers.
- Added locale-reactive date helpers and dual local/ET tip-off formatting. Standings percentages,
  games behind, decimals, roster heights, ordinals, and dates now format at render time.
- Added season-type fetching, a single `{regular, playIn, playoffs}` raw cache envelope keyed by
  `/season-<year>`, cancellation-safe fallback, phase/countdown/progress helpers, the scrollable
  Tabela season card, and the Chave milestone line.
- Added shared broadcast extraction for `names[]`, `media.shortName`, and `shortName`; Prime
  detection/filtering; the accessible dark-blue Prime badge; schedule/detail placement; and a
  shared Jogo broadcast row for every game state.
- Added division standings from `standings?level=3`, locale-neutral standing fields, deterministic
  division positions, and the Time classification card as the first scrollable Jogos item.
- Added nested injury and win-probability parsing, live-only probability rendering without zero
  weights, and localized known injury statuses.
- Extended Tabela/Chave/Time loading so optional season or standings/division requests do not gate
  their existing primary content. Time state retains per-section failure flags.
- Added C3 fixture, source, repository, helper, ViewModel, routing, polling, probability, ordinal,
  and resource-parity regression coverage while preserving/adapting the original 52 assertions.

## Main files

- Build/app setup: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml`,
  `values/themes.xml`, `MainActivity.kt`.
- Data contracts and helpers: `Models.kt`, `NbaSource.kt`, `EspnNbaSource.kt`, `EspnParser.kt`,
  `NbaRepository.kt`.
- Shared presentation: `ui/Locale.kt`, `ui/components/Common.kt`,
  `ui/components/PrimeVideoBadge.kt`.
- Screens/state: scoreboard, game, standings/bracket, and team screen/ViewModel files.
- Resources: PT `values/strings.xml` and complete EN `values-en/strings.xml`.
- Tests: existing C1/C2 tests plus `C3DomainTest`, `C3ParserTest`, `C3RepositoryTest`,
  `EspnNbaSourceC3Test`, and `StringParityTest`.

## Interpretations

- ESPN season `endDate` values are minute-precision inclusive endpoints. Phase changes occur at
  the next type's real `startDate` (06:59 remains the old phase; 07:00 begins the new one), and
  postseason remains active through 06:59:59 before offseason at 07:00. This avoids the review's
  one-minute early Play-in and any gap.
- The June 26 milestone is rendered only as “Fim dos playoffs” / “Postseason ends”; it is not
  described as the Finals start.
- Missing/null season dates are valid optional data and yield `UNKNOWN`, hiding the card. Invalid
  JSON, malformed envelopes, HTTP failures, and partial three-type requests are failures and use
  repository fallback without overwriting a good envelope.
- Countdown dates use `America/New_York` local dates. A Dec 24 snapshot is 109 days to Play-in and
  114 to Playoffs. Zero/past targets use today/in-progress/completed wording rather than negative
  values.
- Division position uses computed record percentage, then wins, then abbreviation; 0-0 teams sort
  last. Conference `playoffSeed` remains untouched.
- Unknown ESPN injury statuses and injury details remain raw provider data; known statuses are
  localized.
- AppCompat recreation retains `AppNav`, entry-scoped ViewModels, and saveable UI state because
  the activity ViewModel/store ownership and entry IDs are unchanged during configuration
  recreation. Existing route restoration tests still cover encoded routes; owner-device testing
  remains necessary for the real locale recreation path.

## Deliberate deviations and owner checks

- No emulator, adb, browser, screenshot, RTL, font-scale, or TalkBack run was performed, per repo
  policy. Those remain owner-device checks.
- The non-interactive Prime badge uses resource-backed brand text, while ESPN team/player/broadcast
  and unknown injury text remains provider data.
- The runner-owned untracked `docs/reports/C3-report.md` was not edited. This longer report is in
  `docs/reports/C3-notes.md` as requested.

## Verification

The exact requested release gate completed successfully: 80 JVM tests across 14 suites, with zero
failures, errors, or skips, followed by a successful debug APK assembly. Both locales contain 144
`<string>` keys and 6 `<plurals>` keys (150 resource keys per
locale); the JVM parity test also checks plural quantities, placeholder signatures, duplicate keys,
percent/escape validity, and the explicit four-key `translatable=false` exemption set.
