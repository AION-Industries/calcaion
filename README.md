<p align="center"><a href="https://github.com/AION-Industries/calcaion"><img src="assets/header.svg" alt="CALCAION" width="100%"></a></p>

<p align="center"><a href="https://github.com/AION-Industries/calcaion"><img src="assets/chip-status.svg" alt="STATUS ACTIVE" height="30"></a> <a href="https://github.com/AION-Industries/calcaion/releases/latest"><img src="assets/chip-platform.svg" alt="PLATFORM ANDROID + WINDOWS" height="30"></a> <a href="https://github.com/AION-Industries/calcaion/releases/tag/v1.0.0"><img src="assets/chip-release.svg" alt="RELEASE v1.0.0" height="30"></a></p>

<img src="assets/sec-01-manifest.svg" alt="01 MANIFEST" width="100%">

```text
NAME     ::  Calcaion
MAKER    ::  Aion Technologies
PACKAGE  ::  com.aion.calculator
PLATFORM ::  Android 8.0+ / Windows 10+ (x64)
RELEASE  ::  Android v1.0.0 · Windows win-v1.0.0
```

Calcaion is a calculator and mathematical toolkit by Aion Technologies — everyday arithmetic to graphing, in one fast app built for the phone in your pocket, with a **Windows desktop version** too. This repository carries the signed releases for both platforms; each app checks its own channel for newer versions by itself, so the Android and Windows updates never cross.

**Source, open.** Both editions' source lives here too — `android/` and `windows/` under the MIT licence (see `LICENSE`), with third-party notices in `THIRD-PARTY-NOTICES.md`. Signing keys are never published, and the Windows build uses the commercial Guna UI2 controls, so building it needs your own Guna licence.

<img src="assets/sec-02-in-hand.svg" alt="02 IN HAND" width="100%">

<table>
<tr>
<td width="33%" valign="top"><a href="screenshots/calculator.jpg"><img src="assets/shot-01-calculator.svg" alt="Calcaion scientific calculator screen" width="100%"></a></td>
<td width="33%" valign="top"><a href="screenshots/matrix.jpg"><img src="assets/shot-02-matrix.svg" alt="Calcaion matrix tools screen" width="100%"></a></td>
<td width="33%" valign="top"><a href="screenshots/more.jpg"><img src="assets/shot-03-more.svg" alt="Calcaion more menu with solver and calculus tools" width="100%"></a></td>
</tr>
</table>

<img src="assets/sec-03-arsenal.svg" alt="03 ARSENAL" width="100%">

- **Everyday keypads.** Arithmetic, scientific and programmer modes with a proper history.
- **Graphs & geometry.** A graphing core with a sampler, plus shapes, angles and matrices.
- **Numbers, deeply.** Statistics, probability, number theory, calculus, financial and discrete maths.
- **Conversion & time.** Units, currency, date and time, and variables — all in the toolkit.
- **Honest updates.** Optional in-app updates from these Releases, verified by SHA-256 before install. Nothing updates behind your back. Android (`v*`) and Windows (`win-v*`) travel on separate channels in the same Releases.

<img src="assets/sec-04-get-it.svg" alt="04 GET IT" width="100%">

**Android 8.0+**

1. Download `calcaion-1.0.0.apk` from [the v1.0.0 release](https://github.com/AION-Industries/calcaion/releases/tag/v1.0.0) (or the [latest release](https://github.com/AION-Industries/calcaion/releases/latest)).
2. Open it on Android 8.0 or newer and follow the standard installer.
3. Optional: verify the download against `calcaion-1.0.0.apk.sha256` sitting next to it.

Already installed? Calcaion checks these Releases for newer signed builds — from Settings → About → **Check for updates**, or automatically at most once a day.

**Windows 10+ (x64)**

1. Download `Calcaion-win-1.0.0-x64.zip` from [the Windows win-v1.0.0 release](https://github.com/AION-Industries/calcaion/releases/tag/win-v1.0.0).
2. Unzip it anywhere and run `Calcaion.exe` — the build is self-contained, no .NET runtime needed.
3. Optional: verify the download against `Calcaion-win-1.0.0-x64.zip.sha256` sitting next to it.

The Windows app updates through its own `win-v*` channel (Settings → **Check for updates**), completely separate from the Android `v*` releases above.

<img src="assets/sec-05-signal.svg" alt="05 SIGNAL" width="100%">

Questions, bugs or ideas: open an issue on this repository. For everything else Aion Technologies builds, visit the [organisation page](https://github.com/AION-Industries).

<p align="center"><a href="https://github.com/AION-Industries"><img src="assets/footer.svg" alt="End of transmission" width="100%"></a></p>
