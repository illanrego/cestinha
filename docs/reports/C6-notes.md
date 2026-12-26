# C6 notes — public release readiness (0.1.7 / versionCode 8)

Done phase by phase, each committed and pushed to `illanrego/cestinha`:

1. **LICENSE** — MIT for the code, with a carve-out note: no rights to NBA team names/logos, ESPN
   or Prime Video brands, or league data; fixtures are test-only. README gained License sections
   (EN + PT).
2. **Release signing** — `app/build.gradle.kts` reads `~/.android/cestinha-release.properties`
   (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) and signs the release build type;
   missing file falls back to the debug key for contributors. Keystore lives at
   `~/.android/cestinha-release.jks` (alias `cestinha`, CN=Illan Rego), never in the repo
   (`.gitignore` now covers `*.jks`, `*.keystore`, `*-release.properties`). `BuildConfig` enabled.
   Release APK is non-debuggable, v2-signed, 8.8 MB (vs 11.8 MB debug).
3. **Sobre screen** — `Screen.About` (route `about`), info button in the Jogos header.
   `data/UpdateChecker.kt` calls GitHub's latest-release API (User-Agent, 10 s timeout) and
   `parseLatestRelease` + `isNewerVersion` compare `tag_name` with `BuildConfig.VERSION_NAME`;
   the screen shows version (name + code), one-line pitch, update status with a download button
   (stable `cestinha.apk` asset), notification permission status with a shortcut to the system
   settings, data credits (ESPN, Hoops Brasil), the unofficial disclaimer, privacy text (no
   account/ads/tracking; no server of ours), GitHub/issues links and the MIT line. 25 new strings
   in both locales; `UpdateCheckerTest` (5 cases).
4. **Bundled Prime Video Brazil fallback** — `res/raw/prime_br_fallback.json` with the 135 games
   generated from the parsed article. The scraper now rejects a page that yields fewer than
   `MIN_PRIME_BRAZIL_GAMES = 50` entries, and `NbaRepository.primeBrazilGames()` falls back to
   cache first, then to the bundled list (`Origin.CACHE`, timestamp 0). Tests: bundled equals the
   live parse (135), short/broken bundles rejected, repo falls back without cache and fails
   without bundled data.
5. **New launcher icon** — ball dropping through the rim into the net, drawn as vector primitives
   (orange ball with dark seams, white rim/net), mirrored about the center line, inside the
   66 dp safe zone; monochrome variant without seams for themed icons. README placeholder note
   removed.
6. **Landing page** — `site/` (index.html + styles.css + icon-192/512, favicon, apple-touch-icon,
   og.png 1200x630 generated with PIL) with PT/EN toggle (localStorage, browser language first),
   dark tokens matching the app, illustrative phone preview (not a screenshot), feature grid,
   4-step sideload instructions with the Play Protect warning, FAQ (free / unofficial / no League
   Pass needed to read it / privacy / notification delay / what is not included), footer
   disclaimer. Deployed with `.github/workflows/pages.yml` to GitHub Pages:
   https://illanrego.github.io/cestinha/ (Pages enabled via API with `build_type=workflow`; repo
   homepage set). Workflow path filter is `site/**` only.

## Release

`gh release create v0.1.7` with both assets (`cestinha-0.1.7.apk`, `cestinha.apk`, 8,821,749
bytes), signature `CN=Illan Rego` (SHA-256 a715bb54…), stable URL verified, LAN copy served.
108 JVM tests, 0 failures. Keystore + properties are only in `~/.android/` — back them up; losing
the keystore means future APKs cannot install over this one.

Known gaps left for later: no real device screenshots in the LP (illustrative mock instead), no
"Meus times" filter chip, no 30-min tip-off reminder / per-team mute, update check is manual
(About screen) rather than a launch banner.
