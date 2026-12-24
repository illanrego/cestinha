Implemented C2 completely.

- Added Tabela and projected Chave, including the three-game play-in format.
- Added defensive standings parsing, caching, fallback handling, navigation persistence, accessibility semantics, and adversarial tests.
- Bumped version to `3` / `0.1.2`.
- Protected prompts, reviews, and fixtures remain untouched.
- No dependencies added, no commit, no push.

Verification passed:

```text
BUILD SUCCESSFUL in 33s
52 tests, 0 failures, 0 errors, 0 skipped
```

APK: [app-debug.apk](/home/illan/Documents/coding/cestinha/app/build/outputs/apk/debug/app-debug.apk)

Full opinion, implementation details, files, counts, and deviations: [C2-report.md](/home/illan/Documents/coding/cestinha/docs/reports/C2-report.md)

On-device 360 dp, font-scale, TalkBack, rotation, and live-network checks remain for the owner.