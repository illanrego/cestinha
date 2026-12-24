1. **Summary competitors are not scoreboard-shaped.** In [summary.json](/home/illan/Documents/coding/cestinha/app/src/test/resources/fixtures/summary.json), records use `record[]`, logos use `team.logos[]`, and linescores lack `period`. Normalize endpoint-specific DTOs; use array position for summary periods. Read status from `header.competitions[0].status`; clock/period are absent in this final fixture.

2. **Two required assertions are wrong—and expose an ordering trap.** ATL has **12 athletes and FG% 59**; DET has **13 and 41**. Header/leaders order is ATL→DET, but boxscore order is DET→ATL. Join every section by `team.id`, never array index; correct the tests.

3. **Fixture timestamps omit seconds.** Values such as `2026-12-24T00:00Z` fail `Instant.parse`; the proposed date tests all include seconds. Parse with `OffsetDateTime.parse(...).toInstant()` and test actual fixture strings. This uses API-26-compatible `java.time`. [Java formatter contract](https://docs.oracle.com/javase/8/docs/api/java/time/format/DateTimeFormatter.html)

4. **The cache contract cannot be implemented through the specified interface.** `NbaSource` exposes neither cache-only requests nor freshness metadata. Add an explicit fetch policy and a result envelope carrying origin and data timestamp, or move fallback wholly inside the source.

5. **An OkHttp cache does not guarantee offline data.** Fixtures contain no HTTP headers proving cacheability; cache-only requests can return 504. Specify refresh revalidation, cache eligibility and cache-miss behavior; add JVM MockWebServer tests for stored responses, expiration, 304, HTTP errors, offline hits and misses. [HTTP caching rules](https://www.rfc-editor.org/rfc/rfc9111.html)

6. **Refresh failure and disconnected are different states.** HTTP 500 or malformed JSON does not establish lost connectivity. Preserve existing content when both fetch paths fail; distinguish refresh error from stale origin, and retain the original data timestamp—including its date for older snapshots.

7. **Polling can never start—or stop too early.** A loop launched only when the predicate becomes true cannot notice tip-off passing without another state update. Evaluate time periodically while visible/resumed, refresh on resume, and continue polling unfinished games after Eastern midnight; recompute the day strip separately.

8. **Game detail freezes indefinitely.** Only the scoreboard has a refresh policy, so an opened scheduled game never becomes live and a live boxscore never advances. Define detail refresh/manual retry and pre→live→final transitions; retain sections during temporary omissions and cancel polling when hidden.

9. **Default ViewModel scoping can show the wrong game.** In one Activity, unkeyed `viewModel { }` calls reuse the same instance by class. Give navigation entries keyed stores, clear them on pop, replace roots on bottom-tab selection, and save route IDs, selected day, team tab and scroll state for restoration.

10. **Rapid selection permits late-response overwrites.** Day A can complete after day B and replace B’s content. Key state and requests by day/event/team; cancel superseded work or reject outdated results. Serialize manual/automatic refreshes, propagate cancellation, and keep blocking OkHttp work off Main.

11. **Serializer flags do not mean “never throw.”** Missing nullable properties still need defaults; coercion does not repair arbitrary type mismatches. Use explicit defaults, safe collection access and tolerant boundary parsing; roster height is numeric `74.0`. Handle malformed payloads as errors, not valid empty days. [Coercion limits](https://kotlinlang.org/api/kotlinx.serialization/kotlinx-serialization-json/kotlinx.serialization.json/-json-builder/coerce-input-values.html)

12. **Three status buckets lose real fixture meaning.** DAL–SAC is `STATUS_END_PERIOD`, and BOS–POR is final/OT. Preserve status subtype/completion and map them locally; add halftime, postponed, canceled and unknown tests. Hide pre-game `"0"` scores and apply winner/loser emphasis only after completion.

13. **DNP reasons are misleading unless gated.** The summary supplies `reason: "COACH'S DECISION"` even for players who played; actual ATL DNP rows have empty `stats[]`. Gate on `didNotPlay`, safely map values through `names[]`, and test missing/reordered columns. Use `totalRebounds` and explicitly choose `totalTurnovers`—ATL has 13 versus 11 individual turnovers.

14. **Pre-game broadcasts would disappear.** Summary root `broadcasts` is empty while `header.competitions[0].broadcasts[].media.shortName` contains a broadcaster. Normalize that shape separately from scoreboard `broadcasts[].names[]`; an invented minimal pre-game fixture cannot verify real venue, record or broadcast paths.

15. **Schedule splitting needs status, identity and season rules.** Time alone can classify a delayed game as a result or omit a live game. Partition by status, sort explicitly, and calculate W/L from the selected team’s ID. Schedule teams lack colors/name and use `logos[]`; enrich from the catalog. The fixture covers regular season only.

16. **The boxscore requirements conflict at 360 dp.** Screen/card padding leaves roughly 284 dp for a name plus seven statistics. Specify a readable compact table with expandable remaining stats and DNP reasons; do not solve “full boxscore” by shrinking text or silently dropping data. Handle overtime columns similarly.

17. **Seven day pills cannot meet normal touch widths inside the gutters.** Available width is 320 dp; seven 48 dp targets already require 336 dp before gaps. Use a horizontally scrolling strip, distinguish duplicate weekday initials, and provide full-date accessibility labels.

18. **Pin pull-to-refresh to the actual API.** The cached BOM resolves Material 3 **1.3.1**: use `pulltorefresh.PullToRefreshBox` with `ExperimentalMaterial3Api` opt-in and caller-owned refreshing state. Keep empty/error content scrollable so the gesture still works. [Material 3 release notes](https://developer.android.com/jetpack/androidx/releases/compose-material3)

19. **Insets and grid ownership need one explicit arrangement.** Apply and consume Scaffold padding once; stacking it with bar padding creates doubled gaps. Force light system icons for this dark-only UI. Keep `LazyVerticalGrid` height-bounded, outside another vertical scroller, with stable team keys. [Material inset handling](https://developer.android.com/develop/ui/compose/system/material-insets)

20. **Creating an ImageLoader does not install it.** Register `CestinhaApp` in the manifest and configure Coil’s singleton with the shared OkHttp fetcher and a separate image-cache directory. A text monogram needs a painter or composable overlay, including error/null-image fallback. [Coil loader configuration](https://coil-kt.github.io/coil/image_loaders/)

21. **Animating the entire content state makes every refresh a screen transition.** Key `AnimatedContent` by screen/loading branch, not scores or `refreshing`; preserve lazy-list state. Stop the live pulse when data is stale so an old snapshot does not appear actively updating.

22. **The icon and test gates miss visual failures.** The current monochrome vector paints opaque black seams over white; tinting loses those seams. Use transparent geometric cutouts. Add owner-device checks for themed icons, 360 dp/font scaling, insets, rotation and restoration; JVM/build success cannot establish those outcomes.