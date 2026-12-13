# Public-release audit — calcaion

Task 8 of the calcaion updater public-release plan. Every claim below is receipted by a
command run, a test, or a named source line. Audit base: `b58464f` (Tasks 1–7) plus the two
Step-4 fix commits `7d2a79c` and `a982566` recorded under [Final review](#final-review).

## Secret scan

Tree scan (tracked files only), exactly as briefed:

    git ls-files | Select-String -Pattern '\.env|\.pem|\.p12|\.pfx|\.jks|\.keystore|keystore\.properties|credentials|\.apk$|\.aab$'

**Zero hits.** No tracked `.env`, certificate, keystore, credential, APK or AAB file exists in
the repository.

History scan, exactly as briefed:

    git log --all -p -G "(api[_-]?key|secret|password\s*=|BEGIN .*PRIVATE KEY|ghp_[A-Za-z0-9]{20,}|AKIA[0-9A-Z]{16})" --stat

The scan touched four commits (`b58464f`, `776dd7b`, `c862e36`, `dd408ba`). Every match is
benign: signing-property *references* in `app/build.gradle.kts`
(`storePassword = releaseSigningProperties.getProperty("storePassword")` — the values live in
the ignored `keystore.properties`, never in git), plan/spec prose containing the word "secret",
and `sha256sum` design prose. No token, key, password value or credential appears anywhere in
history.

Ignore proof:

    git check-ignore -v keys/ keystore.properties keys/test.jks
    → .gitignore:21:keys/        .gitignore:22:keystore.properties

`keys/` and `keystore.properties` do not exist on disk.

Gitleaks was **not** installed (`gitleaks version` → command not found) and nothing was
installed for this audit, per the brief. The regex history scan above is the receipt; a
gitleaks pass remains available to the owner before any source publication.

**Outcome: clean.** No secret in the tree or in history.

## Licence inventory

Direct dependencies from `gradle/libs.versions.toml`, versions confirmed against
`:app:dependencies --configuration debugRuntimeClasspath`.

| Component | Where | Licence | Note |
| --- | --- | --- | --- |
| Kotlin 2.4.21 | `gradle/libs.versions.toml` | Apache-2.0 | Language/stdlib/compiler |
| AndroidX Compose (BOM 2026.11.01), Activity Compose 1.13.0, Lifecycle 2.11.0 | same | Apache-2.0 | UI framework |
| Navigation Compose 2.9.5 | same | Apache-2.0 | Navigation |
| Room 2.7.1 | same | Apache-2.0 | History/database |
| DataStore 1.2.1 | same | Apache-2.0 | Settings/preferences |
| Material icons (via Compose BOM) | same | Apache-2.0 | Icons |
| Haze 2.2.0 | same | Apache-2.0 | Blur/glass effects |
| Inter font (3 tracked TTFs in `core/designsystem/src/main/res/font/`) | `core/designsystem/OFL-Inter.txt` | SIL OFL 1.1 | Copyright 2016 The Inter Project Authors; licence text ships with the source and the OFL notice is announced in-app |
| Space-Gome | `core/designsystem/fonts/space-gome/README.txt` | Demo licence (Koplexs Studio): free only for private non-profit projects, commercial licence otherwise | **No Space-Gome font asset ships** — the only tracked fonts are the three Inter TTFs; `git grep space_gome` hits only a test KDoc comment. The README and any demo asset **stay out of any future source publication** |

Close-out: the repository's own code is **MIT © 2026 Aion Technologies** (`LICENSE`, Task 7).
Every third-party component is Apache-2.0 or SIL OFL 1.1, both redistribution-friendly for APK
distribution. **Nothing in this inventory blocks distributing the APK.**

## Final review

### Clean-suite receipt

Command, exactly as briefed:

    .\gradlew.bat :core:engine:cleanTest :core:designsystem:cleanTestDebugUnitTest :app:cleanTestDebugUnitTest :core:engine:test :core:designsystem:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --no-build-cache

Result: **BUILD SUCCESSFUL**, exit 0. `:app:lintDebug` exists (no "task not found" to record)
and **passes: 0 errors, 20 warnings, 2 hints** (warnings are non-blocking; four are `UseKtx`
suggestions in updater files). `:app:assembleDebug` executed in this run and produced
`app-debug.apk` (26,029,851 bytes).

Test receipt from the JUnit XML reports, summed per module and cross-checked:

    core/engine        318 tests   0 failures  0 errors  0 skipped
    core/designsystem  219 tests   0 failures  0 errors  0 skipped
    app                754 tests   0 failures  0 errors  0 skipped
    TOTAL             1291 tests   0 failures  0 errors  0 skipped

(The `:app` count is 747 pre-audit + 7 new tests from the Step-4 fix below.)

### Bugs found and fixed (Step 4)

The first receipted run's `:app:lintDebug` failed with **9 errors**, all genuine:

1. **Eight `NewApi` errors (minSdk 26 vs API-33 members)** — `BigInteger.TWO` at
   `DiscreteCore.kt:429,478,525` and `DiscreteMath.kt:960`; `BigInteger.sqrt()` at
   `DiscreteMath.kt:1025`; `BigDecimal.sqrt(MathContext)` at `ProbabilityMath.kt:300`,
   `StatisticsMath.kt:146,218`. On an API 26–32 device each is a
   `NoSuchFieldError`/`NoSuchMethodError` on first use — a discrete-log refusal check, the
   baby-step table build, any standard deviation, the regression correlation — while the
   owner's API-34+ phone and every JDK-21 JVM test sail through. **Fix**
   (`7d2a79c fix(core): exact Newton roots instead of API-33 BigInteger/BigDecimal members,
   because …`): new `core/ExactSqrt.kt` (`BigInteger.valueOf(2)`, exact Newton `sqrtFloor()`,
   guard-precision Newton `sqrtRounded()` with an exact-midpoint correction so results are
   correctly rounded, matching the platform member digit-for-digit); `ApiCompatWiringTest`
   (source-needle, project pattern — a behavioural JVM test cannot go red on the host JDK)
   written **first and observed red 3/3**, then green; `ExactSqrtTest` pins both helpers
   against the platform oracle including `9.99999999999999E+999`. All previously pinned
   outputs (`StatisticsCoreTest`, `ProbabilityCoreTest`, `DiscreteCoreTest`) unchanged.
2. **One `PropertyEscape` error** at `gradle.properties:2` (unescaped drive-letter colon).
   **Fix** (`a982566 fix(build): escape the JDK path colon in gradle.properties, because …`):
   `C\:/Users/Admin/.jdks/jdk-21.0.12.1+1`.

No other code was touched; no unaffected area was refactored.

### Manual checklist (each line checked, with evidence)

- [x] **Engine refusals — empty/incomplete input.** `ParserTest` ("empty input is a syntax
  error", `core/engine`), `MatrixTest` ("an empty row or an empty matrix is a syntax error");
  app cores pin their own refusals (`DiscreteCoreTest`, `StatisticsCoreTest`, …) in the green
  754-test `:app` suite.
- [x] **Division by zero and overflow in the evaluator.** `EvaluatorTest` pins `1/0` →
  `DivisionByZero` and overflow refusals; the whole 318-test engine suite is green.
- [x] **DEG/RAD agreement between preview and `=`.** `TrigonometryTest` and
  `CalculatorCoreTest` (DEG/RAD cases) drive both the live preview and the committed
  evaluation through the same core; suite green.
- [x] **Unicode minus/operator input.** `Tokenizer.kt:80` maps `−` (U+2212) to `Ops.MINUS`
  alongside `-`, pinned by `TokenizerTest` (unicode operator cases).
- [x] **Every More tool reachable, back behaviour.** `ToolDestinationTest` pins all fifteen
  tools live with stable routes ("the drawer lists the fifteen tools, in their order",
  "…are all live", route/locale pins); navigation is standard NavHost back-stack, pinned in
  the same suite.
- [x] **Every Settings control writes through (no dead row).** `SettingsRowsTest` pins the six
  rows, each paired with its control kind, and "each writes its own setting";
  `SettingsWriteThroughTest` pins angle/DEG-RAD write-through, no-write on no-change, and
  next-launch precedence; `SettingsScreen.kt` routes every control into `store.update { … }`.
- [x] **Updater Review Focus 1 — truncated/tampered download refuses install.** Read against
  `UpdateController.kt` (hash-verify-then-install; unverified outcome deletes the file),
  `GithubReleaseTransport.kt` (mid-stream failure deletes the partial), `Sha256.kt`
  (64-hex sidecar parse, streamed hashing). Missing sidecar refuses *before* download;
  `installer.install` runs only after case-insensitive hash equality.
- [x] **Review Focus 2 — permission gate before download + FileProvider authority
  byte-match.** `canInstall` checked at `UpdateController.kt:315` before any byte is
  downloaded or deleted; code builds `packageName + ".fileprovider"` (`ApkInstaller.kt:96`)
  matching manifest `${applicationId}.fileprovider`; provider serves only
  `<cache-path path="updates/"/>`; `UpdateWiringTest` needles all of it.
- [x] **Review Focus 3 — GitHub failures silent-auto / explained-manual / never-guessed-URL.**
  Transport maps 404/403/429/offline at the seam; auto-check maps every non-Available to
  silent Idle; manual check surfaces `Failed` + reason in About (`userText()`); the only
  constructed URL is `repos/AION-Industries/calcaion/releases/latest` — asset URLs are used
  verbatim from the payload, and zero/two-APK payloads are refused as MALFORMED
  (`ReleaseParser.kt`).
- [x] **Review Focus 4 — snooze persisted across process death + backwards-clock re-stamp.**
  `snooze()` writes durable SharedPreferences (`UpdateThrottle.kt`); a backwards clock allows
  one check and is re-stamped to `now` before fetching (`UpdateChecker.kt:88`), pinned by
  `UpdateThrottleTest` ("a clock that moved backwards allows one check…").

## Device gate

Not executed by this audit (JVM/CI environment only) and required before calling the release
device-verified:

- Install the signed release APK on a real device and exercise the updater end to end:
  permission prompt → download → `ACTION_VIEW` install via FileProvider.
- Spot-check the ExactSqrt code paths on an API 26–32 device or emulator (discrete log
  refusal, standard deviation, correlation) — the regression class `7d2a79c` closes.
- Confirm the Galaxy A55 (owner device) install/update flow with the real keystore signature.

## Open items

1. **Signed-build verification + keystore generation — deferred, owner-present step.** The
   release build is currently unsigned (`WARNING: release signing not configured` is expected
   behaviour, Task 7): `keys/` and `keystore.properties` are gitignored and do not exist yet.
   Generating the keystore, verifying `assembleRelease` signs, and confirming an upgrade
   install over the debug/previous build all wait for the owner-present session. Nothing in
   this audit creates a keystore or touches signing beyond reading the Task-7 wiring.
2. **Source publication hygiene:** if/when source is published, exclude
   `core/designsystem/fonts/space-gome/` (demo licence restricts free use; no asset ships, so
   exclusion is lossless) and run the optional gitleaks pass noted in [Secret scan](#secret-scan).
3. **Lint warnings (20, non-blocking):** `:app:lintDebug` passes with 0 errors; the warnings
   include four `UseKtx` suggestions in updater files (`ApkInstaller.kt:109`,
   `UpdateThrottle.kt:203,210,223`). Left as-is per "no refactoring unaffected areas".
4. **Device gate items** above remain open until run on hardware.
