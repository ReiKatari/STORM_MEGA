# Multi-License Architecture & Core Separation - STORM MEGA

**Version:** 1.4.23
**Original Wrapper & UI License:** MPL-2.0 (Mozilla Public License Version 2.0)
**Bundled Emulation Cores:** Non-Commercial BSD-style + MAME/FM (Genesis Plus GX), MAME-like / GPL / BSD (PicoDrive), LGPL-2.1 (Nuked OPN2, md_ntsc)

---

## 1. License Separation Notice

STORM MEGA is structured with explicit separation between original STORM TEAM application/wrapper code and third-party emulation cores:

1. **Original STORM TEAM Code (`app/`, `core/src/`, `core/include/`, `windows/`)**:
   - Android Jetpack Compose UI, Kotlin runtime bridges, native C++ JNI/audio/shader wrapper layers, and the Rust/WebView2 Windows desktop client are original works licensed under **MPL-2.0** (see [LICENSE](LICENSE)).
2. **Third-Party Emulation Cores (`core/third_party/`)**:
   - Upstream emulation cores remain governed by their respective upstream licenses listed below.
3. **Combined Binary Distributions**:
   - Original STORM MEGA wrapper, Kotlin/Compose UI, and Rust desktop host source files are licensed under MPL-2.0. Bundled Sega emulation cores (Genesis Plus GX and PicoDrive) include non-commercial and MAME-like license terms; combined distributions are strictly non-commercial free software.

---

## 2. Emulation Cores in This Repository

| Core / Engine | Upstream License | Source Directory | Upstream Repository |
| --- | --- | --- | --- |
| Genesis Plus GX | **Non-Commercial / Open-Source (BSD-style + MAME/FM)** | `core/third_party/genesis_plus_gx` | https://github.com/ekeeke/Genesis-Plus-GX |
| PicoDrive | **MAME-like / GPL / BSD-compatible components** | `core/third_party/picodrive` | https://github.com/irixdeveloper/PicoDrive |
| Nuked OPN2 (YM2612) & Blargg md_ntsc | **LGPL-2.1** | `core/third_party/genesis_plus_gx` | https://github.com/nukeykt/Nuked-OPN2 |

---

## 3. Additional Components & Assets

- Hardware bezel packs and RetroArch shader presets are documented in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
- Complete source code for all copyleft and third-party cores is shipped intact under `core/third_party/`.
- STORM MEGA is 100% free software with zero advertisements, zero subscriptions, and zero telemetry.
