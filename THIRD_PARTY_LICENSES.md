# Third-Party Licenses & Open-Source Attributions

This application (version **1.4.23**)'s original wrapper and user interface code is distributed under the **Mozilla Public License Version 2.0 (MPL-2.0)** and incorporates open-source emulation cores, artwork, shaders, and supporting libraries listed below. See [LICENSE](LICENSE) and [LICENSES.md](LICENSES.md) for complete terms.

---

## Distribution & Licensing Compliance

- **100% Free and Open-Source Software** across both Android and Windows x64.
- **NO** advertisements, ad SDKs, paid tiers, or in-app purchases.
- All third-party libraries and emulation cores included in this repository are distributed under OSI-approved or permissive open-source licenses with source code intact under `core/third_party/`.

---

## 1. Native Emulation Cores & C/C++ Libraries (`core/third_party/`)

| Component | Purpose | License | Copyright Holder / Maintainers | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Genesis Plus GX** | Genesis / Mega Drive / Sega CD / Master System / Mark III / Game Gear / SG-1000 / SC-3000 / Pico emulation core | **Non-commercial / Open-Source (BSD-style + MAME/FM components)** | Charles MacDonald, Eke-Eke & libretro contributors | https://github.com/ekeeke/Genesis-Plus-GX |
| **PicoDrive** | Sega 32X / Mega Drive / Sega CD dynarec & SH-2 core | **MAME-like / GPL / BSD-compatible components** | notaz, Dave & libretro contributors | https://github.com/irixdeveloper/PicoDrive |
| **Nuked OPN2 (`YM2612`)** | Cycle-accurate Yamaha YM2612 FM sound synthesis core | **LGPL-2.1** | Alexey Khokholov (Nuke.YKT) | https://github.com/nukeykt/Nuked-OPN2 |
| **Blargg `md_ntsc`** | Sega Genesis / Mega Drive composite, S-Video, and RGB NTSC filter | **LGPL-2.1** | Shay Green (blargg) | https://github.com/ekeeke/Genesis-Plus-GX |
| **libchdr** | `.chd` compressed disc image parser | **BSD-3-Clause** | Ryan Holtz & libretro contributors | https://github.com/rtissera/libchdr |
| **Zstandard (`zstd`)** | High-ratio CHD decompression codec | **BSD-3-Clause** | Meta Platforms, Inc. and affiliates | https://github.com/facebook/zstd |
| **zlib** | Deflate / ZIP / CHD decompression | **zlib License** | Jean-loup Gailly & Mark Adler | https://github.com/madler/zlib |
| **LZMA SDK** | 7z / CHD LZMA decompression | **Public Domain** | Igor Pavlov | https://7-zip.org/sdk.html |
| **rcheevos** | RetroAchievements memory hashing & runtime | **MIT** | RetroAchievements.org (Jamiras & contributors) | https://github.com/RetroAchievements/rcheevos |
| **librashader** | Multi-pass Vulkan / GLSL / Slang shader pipeline | **MPL-2.0 / MIT** | Ronny Chan (SnowflakePowered) | https://github.com/SnowflakePowered/librashader |
| **Google Oboe** | Low-latency Android AAudio / OpenSL ES audio stream | **Apache-2.0** | Google LLC | https://github.com/google/oboe |
| **libadrenotools** | Custom Qualcomm Adreno / Vulkan driver loader | **BSD-2-Clause** | Billy Laws & contributors | https://github.com/bylaws/libadrenotools |
| **AMD FidelityFX FSR 1.0 (EASU / RCAS)** | Spatial upscaling and sharpening passes | **MIT** | Advanced Micro Devices, Inc. | https://github.com/GPUOpen-Effects/FidelityFX-FSR |

All unmodified and modified sources for the bundled C/C++ emulation cores and decompression codecs are present directly in `core/third_party/`.

---

## 2. Shaders, Bezels & Artwork Assets

| Component | Purpose | License | Copyright Holder / Maintainers | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Duimon-Mega-Bezel & HSM Mega Bezel** | 4K Sega console hardware bezel graphics (landscape & portrait) | **GPL-3.0** | Duimon & HyperspaceMadness | https://github.com/Duimon/Duimon-Mega-Bezel |
| **Libretro Slang Shaders (`slang-shaders`)** | CRT, handheld LCD, edge-smoothing, and analog shader presets | **GPL-3.0 / MIT / Public Domain** | Libretro & RetroArch shader contributors | https://github.com/libretro/slang-shaders |
| **Libretro Thumbnails** | Public boxart index for classic Sega platforms | **MIT / Public Artwork** | Libretro Contributors | https://github.com/libretro-thumbnails |

---

## 3. Windows Desktop Dependencies (`windows/`)

| Component | Version | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Avalonia UI** (`Avalonia`, `Avalonia.Desktop`, `Avalonia.Skia`, `Avalonia.Themes.Fluent`) | 12.2.x | **MIT** | AvaloniaUI OÜ & contributors | https://github.com/AvaloniaUI/Avalonia |
| **SkiaSharp** | 3.119.4 | **MIT** | Mono / Microsoft Corporation | https://github.com/mono/SkiaSharp |
| **Windows Multimedia Audio (`winmm.dll`)** | Windows OS API | System API | Microsoft Corporation | Built-in OS P/Invoke |

---

## 4. Android Application Dependencies (`app/build.gradle.kts` & `gradle/libs.versions.toml`)

| Component | Version | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Jetpack Compose BOM** (`compose-foundation`, `compose-material`, `compose-material-icons`, `compose-ui`) | 2026.05.00 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Activity, AppCompat, Core KTX, DocumentFile, Lifecycle, Preference, SplashScreen** | Current BOM | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **Material Components for Android** | 1.13.0 | **Apache-2.0** | Google LLC | https://github.com/material-components/material-components-android |
| **Kotlin Coroutines Core & Kotlinx Serialization JSON** | 1.10.2 / 1.11.0 | **Apache-2.0** | JetBrains s.r.o. | https://github.com/Kotlin/kotlinx.coroutines |
| **Coil Compose** | 2.7.0 | **Apache-2.0** | Coil Contributors | https://github.com/coil-kt/coil |
| **OkHttp** | 5.3.2 | **Apache-2.0** | Square, Inc. | https://github.com/square/okhttp |
| **Apache Commons Compress** | 1.27.1 | **Apache-2.0** | The Apache Software Foundation | https://github.com/apache/commons-compress |
| **XZ for Java** | 1.11 | **0BSD (Public Domain)** | Lasse Collin | https://tukaani.org/xz/java.html |
| **Markwon** | 4.6.2 | **Apache-2.0** | Dimitry Ivanov | https://github.com/noties/Markwon |
