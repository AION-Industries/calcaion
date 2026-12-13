# Releasing calcaion — private publishing checklist

This checklist lives in the private repository only. It is the procedure for publishing a
release to the public repository `AION-Industries/calcaion`, whose Releases carry the two
assets named under [Current facts](#current-facts). Follow the steps in order, tick each box
only when its receipt exists, and stop at the first failed gate: record what failed in the
[device-gate log](#device-gate-log), fix it, and restart the checklist from the candidate
check. A release done from memory is how keys get lost.

## Current facts

Verified against source when this doc was written; re-verify before each release.

- `app/build.gradle.kts`, `defaultConfig`: `versionCode = 1`, `versionName = "1.0.0"`. The
  first public release, `v1.0.0`, therefore needs **no bump**. Every later release bumps
  both together (step 2), and the GitHub tag is `v<versionName>`.
- Release assets, exactly two per release: `calcaion-<versionName>.apk` and its sidecar
  `calcaion-<versionName>.apk.sha256`. The build produces `app-release.apk`; the published
  asset is a renamed copy of it, because GitHub names an asset by the basename of the file
  passed to `gh release create`.
- Release signing comes only from the gitignored `keystore.properties` at the repo root
  (`.gitignore` also ignores `keys/`, `*.jks`, `*.keystore`, `*.key`, `*.apk`, `*.sha256`
  and `*.aab`). When that file is absent the release build assembles **unsigned** and prints
  `WARNING: release signing not configured — release build will be unsigned`. An unsigned
  build is never publishable; the `apksigner` step below is what proves a given artifact
  is signed, with the right key.
- **First signed install consequence:** a release-signed APK cannot upgrade-install over
  the debug-signed build — Android refuses it on signature mismatch. Installing the first
  signed release therefore starts with uninstalling the debug-signed build from the device
  (anything held only in that install goes with it). From the first signed release onward,
  updates install in place, provided the certificate never changes.

## Expected release certificate

> `Expected release certificate SHA-256: f4a3bfbc48972edffcb20c129e15220bb6d3fd2710dac39242d7fb64a6057fb0`

Recorded at first signing (2026-12-13) from `apksigner verify --print-certs` on the signed
`1.0.0` release build (certificate DN `CN=Aion Technologies, O=Aion Technologies`).
Every release is compared against
the recorded value. A mismatch means the wrong keystore signed the build: **stop, do not
publish** — publishing under a new key would strand every installed copy with no update
path. Do not record passwords, PINs, or the location of the backup anywhere in this
tracked doc.

## Checklist

- [ ] **1. Owner device check of the candidate build.** The owner installs and uses the
  candidate build on a real device and confirms it is the build they want to ship. Record
  the outcome before proceeding; a failed check ends this attempt here.
- [ ] **2. Bump `versionCode` + `versionName` together** in `app/build.gradle.kts`
  (`defaultConfig`), so the installed app, the `v<versionName>` tag and the asset names all
  say the same version. Skip only when the current values already are the intended release
  (true for `1.0.0` / code 1, above). Commit the bump on its own.
- [ ] **3. Full clean suites green, receipt recorded.** Run:

      .\gradlew.bat :core:engine:cleanTest :core:designsystem:cleanTestDebugUnitTest :app:cleanTestDebugUnitTest :core:engine:test :core:designsystem:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --no-build-cache

  Record the receipt — date, exact command, `BUILD SUCCESSFUL`, per-module test totals
  from the JUnit XML reports, and the lint result — in the release attempt's notes. Any
  failure, error or unexplained skip is a stop.
- [ ] **4. Build the release artifact:**

      .\gradlew.bat :app:assembleRelease --no-build-cache

  This produces `app/build/outputs/apk/release/app-release.apk`. If the log prints the
  unsigned-build warning from [Current facts](#current-facts), stop: there is no signed
  artifact to verify or ship. Then copy `app-release.apk` to `calcaion-<versionName>.apk`
  (APKs are gitignored; keep the copy out of tracked paths) — the rest of the
  checklist, and the published assets, use the renamed file.
- [ ] **5. Verify the signature and certificate:**

      apksigner verify --print-certs calcaion-<versionName>.apk

  Compare the printed SHA-256 certificate fingerprint against the
  [expected value recorded above](#expected-release-certificate). At the first release
  this recorded value does not exist yet: copy the printed fingerprint into that section
  and commit the doc line **before** publishing. On any later release, a mismatch is a
  stop — do not publish under a different key.
- [ ] **6. SHA-256 sidecar.** Generate it from the final renamed APK with PowerShell
  `Get-FileHash`, written as `<lowercase hex>  calcaion-<versionName>.apk` — two spaces,
  bare filename, no path:

      $hash = (Get-FileHash .\calcaion-<versionName>.apk -Algorithm SHA256).Hash.ToLowerInvariant()
      "$hash  calcaion-<versionName>.apk" | Set-Content -Encoding ascii calcaion-<versionName>.apk.sha256
      Get-Content calcaion-<versionName>.apk.sha256

  Confirm the file is that one line and nothing else (64 lowercase hex characters, two
  spaces, `calcaion-<versionName>.apk`). The sidecar is generated after signing, over the
  exact bytes that will be uploaded; regenerating the APK after this step voids it.
- [ ] **7. Keystore gate.** All three must be true before anything is published:
  - [ ] the keystore's **final location outside the repo** is confirmed — it no longer
    sits in the repo's `keys/` staging directory, and the gitignored
    `keystore.properties` `storeFile` points at the final path;
  - [ ] a **backup exists** wherever the owner keeps it (its location and password are
    never written in this repo);
  - [ ] the backup is **restore-verified**: it opens with its password, and a throwaway
    `assembleRelease` signed from the backup path carries the same certificate fingerprint
    recorded above.
  Also confirm no key material is staged or tracked (`git status` clean of `keys/`,
  `keystore.properties` and any `*.jks`/`*.keystore`/`*.key` file). If any part of this
  gate fails, stop — a published release whose only key copy sits in a staging folder is
  one cleanup away from stranding every install.
- [ ] **8. Publish the GitHub Release.** The public repo `AION-Industries/calcaion` must
  already exist (created separately, on explicit owner go-ahead). Then, with real values
  substituted for `<versionName>` and `<notes>`:

      gh release create v<versionName> --repo AION-Industries/calcaion --title "calcaion <versionName>" --notes "<notes>" calcaion-<versionName>.apk calcaion-<versionName>.apk.sha256

  The build output `app-release.apk` from step 4 is uploaded under its renamed copy
  `calcaion-<versionName>.apk`, so the asset name on the Release is the published name,
  not `app-release.apk`.
- [ ] **9. Verify the published assets:**

      gh release view v<versionName> --repo AION-Industries/calcaion --json assets --jq '.assets[].name'

  Both asset names — `calcaion-<versionName>.apk` and `calcaion-<versionName>.apk.sha256`
  — and nothing else must be listed. Anything missing, extra or misnamed is a stop: do
  not announce the release or start the device test from an unverified upload (download
  the assets back and re-check them against the sidecar if in any doubt).
- [ ] **10. Device update test.** Run the steps in the log template below on the owner's
  device, record the outcome in the log, and commit the record. The release is not called
  done until this passes; an update path nobody has installed is a hypothesis.

## Release attempt log

### 2026-12-13 — v1.0.0 published

- Public repository `AION-Industries/calcaion` created (public, default branch `main`, starter README) and release `v1.0.0` (“Calcaion 1.0.0”) published with exactly two assets: `calcaion-1.0.0.apk`, `calcaion-1.0.0.apk.sha256`.
- Suites/lint receipt (checklist step 3): forced command with `:core:engine:test`, `:core:designsystem:testDebugUnitTest`, `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug`, `--no-build-cache` — `BUILD SUCCESSFUL`; JUnit XML totals engine 318 + designsystem 220 + app 756 = 1294 tests, 0 failures/errors/skips; lint 0 errors (21 warnings).
- Release build (step 4): `:app:assembleRelease --no-build-cache` successful, copied to `calcaion-1.0.0.apk`.
- Signature (step 5): `apksigner verify --print-certs` SHA-256 `f4a3bfbc48972edffcb20c129e15220bb6d3fd2710dac39242d7fb64a6057fb0` — matches the expected certificate above.
- Sidecar (step 6): `9f2699a8f30006e0885b6be52855cf29844c860f587528e5e3ceeef335ae2001  calcaion-1.0.0.apk`. Published assets downloaded back and re-checked: the downloaded APK hash equals the sidecar.
- Keystore gate (step 7), as confirmed by the owner at publish time: a backup outside the repo exists and is restore-verified; the working keystore file still sits in the repo's gitignored `keys/` staging directory (`storeFile=keys/calcaion-release.jks`) pending its final transfer. No key material is tracked (`git ls-files` shows no `keys/`, `*.jks`, or `keystore.properties`; working tree clean of them).
- Device visual check (step 1): recorded in the device-gate log below. Device update test (step 10): still pending — no attempt recorded yet.

## Device-gate log

No device update test has been recorded yet. Nothing in this doc claims one.

### 2026-12-13 — v1.0.0 candidate visual check (wordmark/About polish; not a device update test)

- Device: Galaxy A55, owner device.
- Build: signed release `1.0.0` (`versionCode = 1`) at commit `78e2dcb`, installed in place with `adb install -r` over the previously installed signed build.
- Certificate: `apksigner verify --print-certs` SHA-256 matched the expected fingerprint recorded above (`f4a3bfbc…6057fb0`).
- Owner check: the owner confirmed the installed polish on device — “همه چیز حله و دیدم و تایید میکنم” (everything is fine; I saw it and approve).
- Scope note: this records the candidate visual check only. It does **not** satisfy checklist step 10 (the `1.0.0` → `1.0.1` device update test from Releases), for which no attempt is recorded yet.

Copy the template block for each attempt, fill it in, and commit it under this heading.
For the first test update (`1.0.0` → `1.0.1`, code 2) the steps are exactly as listed;
later releases keep the same sequence with their own version numbers substituted.

    ### <date> — v<from> → v<to> (device update test)
    - Device: <e.g. Galaxy A55, owner device>
    - From: calcaion-<from>.apk installed from Releases (after uninstalling the debug-signed build, signature mismatch)
    - [ ] Uninstall the debug-signed build; install calcaion-<from>.apk from Releases
    - [ ] Open the app → automatic update dialog for <to> appears
      (or Settings → About → Check for updates)
    - [ ] Tap Later → snoozed 1 day → reopen: no dialog
    - [ ] Manual check (Settings → About → Check for updates) → dialog again
    - [ ] Download → progress → system installer → app opens as <to>
    - [ ] Settings → About shows Version <to>
    - Result: pass / fail — <what was observed, verbatim where it matters>
