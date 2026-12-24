# Cestinha — repo guide

Personal NBA companion app for Android. Single user (the owner), sideloaded, PT-BR UI.

- Stack: Kotlin 2.2.10, Jetpack Compose (Material 3, BOM 2024.10.01), AGP 8.7.3, Gradle 8.9, minSdk 26, targetSdk 35, single `:app` module.
- Architecture: no DI framework, no navigation library, no Room. One Activity, a tiny sealed `Screen` back stack in a state holder, view models via `viewModel { }` factories. Manual object graph in `CestinhaApp : Application`.
- Data: ESPN site API (keyless), behind an `NbaSource` interface; DTOs stay private to the data layer; domain models feed the UI. OkHttp disk cache for offline/stale fallback.
- Strings: all user-facing copy in `res/values/strings.xml` in Brazilian Portuguese; never Kotlin literals for UI text. Code, comments, docs, commits in English.
- Privacy: `allowBackup="false"` plus `res/xml/data_extraction_rules.xml` excluding every domain. No analytics, no ads, no accounts.
- Tests: plain JVM JUnit tests (`app/src/test`) against real captured ESPN payloads in `app/src/test/resources/fixtures/`.
- Build (needs `ANDROID_HOME=/home/illan/Android/Sdk`, already in `local.properties`):

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug      # APK at app/build/outputs/apk/debug/app-debug.apk
```

- Bump `versionCode` and `versionName` on every build handed to the device.
- No emulator, no device on adb by default: the owner installs and tests on the phone. The agent verifies via build + JVM tests only.
- Briefs live in `docs/prompts/`, review notes in `docs/reviews/`, implementer reports in `docs/reports/`.

## File map (target)

```
app/src/main/java/br/com/cestinha/
  CestinhaApp.kt          Application + AppContainer (OkHttp, cache dir, source, repository)
  MainActivity.kt         enableEdgeToEdge + setContent + back stack
  data/                   NbaSource, EspnNbaSource, EspnDtos (private), NbaRepository, models
  ui/theme/               Color, Type, Theme
  ui/components/          shared composables (TeamLogo, StatusPill, Skeletons, icons)
  ui/scoreboard/          ScoreboardScreen + ViewModel
  ui/game/                GameScreen + ViewModel
  ui/teams/               TeamsScreen, TeamScreen + ViewModels
  ui/nav/                 Screen sealed interface, AppNav state, back handling
```
