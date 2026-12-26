# C7 notes — Times by conference with favorites pinned (0.1.8 / versionCode 9)

- `data/Conferences.kt`: `Conference { EAST, WEST, OTHER }`, `conferenceOf(team)` by ESPN team id
  (falls back to abbreviation so placeholder teams from restored routes still classify), and
  `buildTeamSections(teams, favoriteIds)` → `TeamsSections(favorites, groups)`:
  favorites sorted by location, the rest split East → West → Other, each sorted by location,
  favorites never repeated inside conference groups.
- Conference ids were verified against the committed `standings.json` (all 30 teams mapped, no
  drafts/unknown): tests compare `conferenceOf` with the Eastern/Western Conference children of
  the standings fixture and cover the abbreviation fallback.
- `TeamsScreen`: LazyVerticalGrid with full-width section headers (`Favoritos` when non-empty,
  then `Leste`, `Oeste`, `Outros` if needed). Favorites tiles keep the star and show a meta line
  `Leste · Boston` / `Oeste · Los Angeles` so the conference is not lost while they are pinned.
- Removed `sortTeamsFavoritesFirst` (Times no longer depends on the Jogos "Favoritos primeiro"
  switch; Jogos keeps `prioritizeFavoriteGames`).
- Strings PT/EN: `favorites_title`, `conference_other`, `team_conference_location`
  (`%1$s · %2$s`). Parity test passed.
- Versions/links: version 0.1.8 (code 9), release APK 8,823,033 bytes signed CN=Illan Rego;
  README Times bullets and landing page (meta v0.1.8, f4 card retitled "Times por conferência" /
  "Teams by conference") updated; GitHub release v0.1.8 with `cestinha-0.1.8.apk` + `cestinha.apk`.
- Tests: 109 JVM, 0 failures (C4Test: old favorites-sort test replaced by two section/conference
  tests).
