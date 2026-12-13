<p align="center"><a href="../README.md"><img src="assets/header.svg" alt="CALCAION FOR WINDOWS" width="100%"></a></p>

<p align="center"><a href="../README.md"><img src="assets/chip-status.svg" alt="STATUS ACTIVE" height="30"></a> <a href="https://github.com/AION-Industries/calcaion/releases/tag/win-v1.0.0"><img src="assets/chip-platform.svg" alt="PLATFORM WINDOWS 10+ X64" height="30"></a> <a href="https://github.com/AION-Industries/calcaion/releases/tag/win-v1.0.0"><img src="assets/chip-release.svg" alt="RELEASE win-v1.0.0" height="30"></a></p>

<p align="center"><a href="../README.md">ROOT</a> · <a href="../android/README.md">ANDROID</a> · <a href="https://github.com/AION-Industries/calcaion/releases/tag/win-v1.0.0">RELEASES</a> · <a href="https://github.com/AION-Industries/calcaion/issues">ISSUES</a></p>

<img src="assets/sec-01-manifest.svg" alt="01 MANIFEST" width="100%">

```text
NAME     ::  Calcaion
MAKER    ::  Aion Technologies
PLATFORM ::  Windows 10+ (x64)
RELEASE  ::  win-v1.0.0
STACK    ::  .NET 8 · WinForms · Guna UI2
```

Calcaion for Windows is the desktop version of Calcaion — the older sibling of the [Android app](../android/README.md), built with .NET 8 WinForms. It ships from the same GitHub Releases as the Android build, on its own `win-v*` channel, so the two updaters never cross. The [root README](../README.md) carries the cross-platform picture.

<img src="assets/sec-02-arsenal.svg" alt="02 ARSENAL" width="100%">

- **Two calculators.** A standard keypad, and a scientific calculator with powers, roots and trigonometry.
- **Converters & geometry.** Length, area, volume, weight, temperature, time and angle converters, plus a geometry page.
- **Settings & About.** Theme and behaviour settings, the About page, and the update check.
- **Its own updater.** `UpdateService.cs` watches only the `win-v*` channel, verifies the SHA-256 sidecar, and restarts into the new build — completely separate from the Android `v*` releases.
- **Self-contained.** The shipped build is a single-file x64 executable zipped for distribution; no .NET runtime is needed on the user's machine.

```text
Form1                      the shell (menus into the tool pages)
Calculator.cs              the standard-calculator engine
ucStandard                 the standard calculator page
ucScientificCalculator     the scientific calculator page
ucLength / ucArea / ucVolume / ucWeight / ucTemperature /
  ucTime / ucAngleConverter / ucGeometry
                           the converters and geometry pages
ucSettings                 settings, About, update check
UpdateService.cs           the win-v* in-app updater
```

<img src="assets/sec-03-build.svg" alt="03 BUILD" width="100%">

> **Building the Windows app needs a Guna UI2 licence.** The UI controls come from the commercial `Guna.UI2.WinForms` NuGet package (see [`THIRD-PARTY-NOTICES.md`](../THIRD-PARTY-NOTICES.md)): one paid licence per developer, with your own activation code, is required before you can build. Apps built with it may be distributed royalty-free; the Guna binaries themselves are never redistributed and are simply restored from NuGet.

```text
dotnet build -c Release
```

Ship build — the published `Calcaion.exe` is zipped as `Calcaion-win-<version>-x64.zip` plus a `.sha256` sidecar and released as `win-v<version>`:

```text
dotnet publish -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true
```

<img src="assets/sec-04-get-it.svg" alt="04 GET IT" width="100%">

**Windows 10+ (x64)**

1. Download `Calcaion-win-1.0.0-x64.zip` from [the Windows win-v1.0.0 release](https://github.com/AION-Industries/calcaion/releases/tag/win-v1.0.0).
2. Unzip it anywhere and run `Calcaion.exe` — the build is self-contained, no .NET runtime needed.
3. Optional: verify the download against `Calcaion-win-1.0.0-x64.zip.sha256` sitting next to it.

The Windows app updates through its own `win-v*` channel (Settings → **Check for updates**), completely separate from the Android `v*` releases.

<img src="assets/sec-05-signal.svg" alt="05 SIGNAL" width="100%">

Questions, bugs or ideas: open an issue on [this repository](https://github.com/AION-Industries/calcaion). The Android edition lives in [`android/`](../android/README.md), and everything else Aion Technologies builds is on the [organisation page](https://github.com/AION-Industries).

<p align="center"><a href="https://github.com/AION-Industries"><img src="assets/footer.svg" alt="End of transmission" width="100%"></a></p>
