<p align="center"><a href="../README.md"><img src="assets/header.svg" alt="CALCAION FOR ANDROID" width="100%"></a></p>

<p align="center"><a href="../README.md"><img src="assets/chip-status.svg" alt="STATUS ACTIVE" height="30"></a> <a href="https://github.com/AION-Industries/calcaion/releases/tag/v1.0.0"><img src="assets/chip-platform.svg" alt="PLATFORM ANDROID 8.0+" height="30"></a> <a href="https://github.com/AION-Industries/calcaion/releases/tag/v1.0.0"><img src="assets/chip-release.svg" alt="RELEASE v1.0.0" height="30"></a></p>

<p align="center"><a href="../README.md">ROOT</a> · <a href="../windows/README.md">WINDOWS</a> · <a href="https://github.com/AION-Industries/calcaion/releases/latest">RELEASES</a> · <a href="https://github.com/AION-Industries/calcaion/issues">ISSUES</a></p>

<img src="assets/sec-01-manifest.svg" alt="01 MANIFEST" width="100%">

```text
NAME     ::  Calcaion
MAKER    ::  Aion Technologies
PACKAGE  ::  com.aion.calculator
PLATFORM ::  Android 8.0+ (API 26+)
RELEASE  ::  v1.0.0
STACK    ::  Kotlin · Jetpack Compose · Material 3
```

Calcaion for Android is a calculator and mathematical toolkit by Aion Technologies — everyday arithmetic to graphing, in one fast app built for the phone in your pocket. It is written in Kotlin with Jetpack Compose over a pure-Kotlin expression engine. This folder is the Android source; the signed release and the [root README](../README.md) carry the cross-platform picture.

<img src="assets/sec-02-in-hand.svg" alt="02 IN HAND" width="100%">

<table>
<tr>
<td width="33%" valign="top"><a href="../screenshots/calculator.jpg"><img src="../screenshots/calculator.jpg" alt="Calculator" width="100%"></a></td>
<td width="33%" valign="top"><a href="../screenshots/matrix.jpg"><img src="../screenshots/matrix.jpg" alt="Matrix" width="100%"></a></td>
<td width="33%" valign="top"><a href="../screenshots/more.jpg"><img src="../screenshots/more.jpg" alt="More" width="100%"></a></td>
</tr>
</table>

<img src="assets/sec-03-arsenal.svg" alt="03 ARSENAL" width="100%">

- **A real engine, not a string hack.** A tokenizer, parser and evaluator over exact `BigDecimal` arithmetic — `0.1 + 0.2` really is `0.3`, and a pole like `tan(90°)` is an error, not a sixteen-digit lie.
- **Everyday keypads.** Arithmetic, scientific and programmer modes with a proper history.
- **Graphs & geometry.** A graphing core with a sampler, plus shapes, angles and matrices.
- **Numbers, deeply.** Statistics, probability, number theory, calculus, financial and discrete maths.
- **Conversion & time.** Units, currency, date and time, and variables — all in the toolkit.
- **Honest updates.** Optional in-app updates from [these Releases](https://github.com/AION-Industries/calcaion/releases), verified by SHA-256 before install. Android (`v*`) and Windows (`win-v*`) travel on separate channels in the same Releases, so the two updaters never cross.
- **Clean layering.** `:app` → `:core:designsystem` → `:core:engine`. The engine is a pure Kotlin/JVM module with no Android dependency, so its whole test suite runs on the JVM alone.

<img src="assets/sec-04-build.svg" alt="04 BUILD" width="100%">

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :core:engine:test
```

A JDK 21 and an Android SDK are required. A clean clone builds the debug APK as-is; a signed release build reads `keystore.properties` when that file is present, and signing keys are **never** published — see the root [`LICENSE`](../LICENSE) and [`THIRD-PARTY-NOTICES.md`](../THIRD-PARTY-NOTICES.md). The [release checklist](docs/RELEASING.md) in this folder documents how signed builds are produced.

<img src="assets/sec-05-get-it.svg" alt="05 GET IT" width="100%">

**Android 8.0+**

1. Download `calcaion-1.0.0.apk` from [the v1.0.0 release](https://github.com/AION-Industries/calcaion/releases/tag/v1.0.0) (or the [latest release](https://github.com/AION-Industries/calcaion/releases/latest)).
2. Open it on Android 8.0 or newer and follow the standard installer.
3. Optional: verify the download against `calcaion-1.0.0.apk.sha256` sitting next to it.

Already installed? Calcaion checks these Releases for newer signed builds — from Settings → About → **Check for updates**, or automatically at most once a day. Dismissing an update offer snoozes it by your choice: 1 day, 3 days, 1 week, or until the next release.

<img src="assets/sec-06-signal.svg" alt="06 SIGNAL" width="100%">

Questions, bugs or ideas: open an issue on [this repository](https://github.com/AION-Industries/calcaion). The desktop edition lives in [`windows/`](../windows/README.md), and everything else Aion Technologies builds is on the [organisation page](https://github.com/AION-Industries).

<p align="center"><a href="https://github.com/AION-Industries"><img src="assets/footer.svg" alt="End of transmission" width="100%"></a></p>
