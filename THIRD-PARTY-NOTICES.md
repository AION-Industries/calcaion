# Third-party notices

Calcaion's own source is MIT-licensed (see `LICENSE`). The components below
keep their own licences; nothing here changes them.

## Android (`android/`)

| Component | Licence |
|---|---|
| Kotlin (language, stdlib, compiler) | Apache-2.0 |
| AndroidX Jetpack Compose, Activity, Lifecycle, Navigation Compose, Room, DataStore | Apache-2.0 |
| Material icons | Apache-2.0 |
| Haze (blur/glass effects) | Apache-2.0 |
| Inter font (`android/core/designsystem/src/main/res/font/`) | SIL Open Font License 1.1 — © 2016 The Inter Project Authors; the full licence text ships with the source at `android/core/designsystem/OFL-Inter.txt` and the OFL notice is announced in-app |

## Windows (`windows/`)

| Component | Licence |
|---|---|
| .NET 8 / Windows Forms runtime libraries | MIT (Microsoft) |
| Guna.UI2.WinForms 2.0.4.7 | **Commercial** — Guna's paid per-developer licence, with a personal activation code per developer. Not MIT, and the Guna binaries are never redistributed in this repository; building the Windows app requires your own Guna licence. Apps built with Guna may be distributed royalty-free under Guna's terms. |
| Fluent icons (`windows/Resources/ic_fluent_*.png`) | MIT (Microsoft Fluent UI icons) |

## Not included

- **Release signing key.** The Android release keystore and its passwords are
  never published. A clone builds debug (or unsigned release) out of the box;
  signed releases can only be produced on the owner's machine.
- **Space-Gome font.** A demo-licensed display font that was evaluated during
  development and is not used by Calcaion; it is excluded from this
  repository. Calcaion ships with Inter only.
