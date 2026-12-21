<p align="center">
  <img src="logo.png" width="220" alt="STORM MEGA Logo" />
</p>

<h1 align="center">STORM MEGA</h1>

<p align="center">
  <strong>Флагманский кроссплатформенный эмулятор 20 консольных, портативных и аркадных систем Sega для Android и Windows x64 (Genesis Plus GX + PicoDrive + Nuked OPN2 FM + Blargg NTSC + Vulkan 1.0+ / OpenGL ES 3.2 + шейдеры RetroArch librashader + 12 4K-безелов Duimon + 120 аутентичных 3D-корпусов + адаптивные раскладки 6-Button / 3-Button / 2-Button / Pico / SC-3000 / Arcade + интерфейс STORM AuroraFluid)</strong><br />
  Версия <code>1.4.15</code> | Платформы: <code>Android (arm64-v8a, armeabi-v7a, x86_64)</code> и <code>Windows x64</code>
</p>

<p align="center">
  <a href="https://github.com/ReiKatari/STORM_MEGA">GitHub Repository</a> -
  <a href="https://github.com/ReiKatari/STORM_MEGA/releases/tag/1.4.15">Релиз STORM MEGA 1.4.15</a> -
  <a href="https://stormgamesworld.ru/programs?repo=STORM_MEGA">Страница на STORM GAMES WORLD</a> -
  <a href="PRIVACY_POLICY.md">Политика конфиденциальности (Privacy Policy)</a> -
  <a href="THIRD_PARTY_LICENSES.md">Лицензии и компоненты (Third-Party Licenses)</a>
</p>

---

## О проекте

**STORM MEGA** - это современный 100% бесплатный эмулятор с открытым исходным кодом (без рекламы, подписок и телеметрии) для всех **20 классических консольных, портативных, компьютерных и аркадных платформ Sega** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**:

1. **Sega Genesis** (US) - `.md`, `.gen`, `.smd`, `.bin`
2. **Sega Mega Drive** (JP / EU) - `.md`, `.gen`, `.smd`, `.bin`
3. **Sega CD** (US) - `.chd`, `.cue`, `.iso`, `.m3u` (с декомпрессией `libchdr` + `zstd` и сменой дисков в реальном времени)
4. **Sega Mega-CD** (JP / EU) - `.chd`, `.cue`, `.iso`, `.m3u`
5. **Sega 32X** - `.32x` (высокоскоростной двухпроцессорный конвейер SH-2)
6. **Sega Master System** - `.sms`
7. **Sega Mark III** - `.sms` (с поддержкой FM-модуля YM2413)
8. **Sega Game Gear** - `.gg`
9. **Sega SG-1000** - `.sg`
10. **Sega SG-1000 II** - `.sg`
11. **Sega SC-3000** - `.sc` (с компактной виртуальной клавиатурой SC-3000)
12. **Sega Pico** - `.pico` (с сенсорным пером, перелистыванием страниц и режимами Pad / TV)
13. **Sega Beena** - `.bna`, `.pico`
14. **Sega Nomad** - `.md`, `.gen`
15. **Sega TeraDrive** - `.md`, `.gen`
16. **Sega Mega-Tech** (Arcade) - `.zip`, `.md`, `.sms`
17. **Sega Mega Play** (Arcade) - `.zip`, `.md`
18. **Sega System E** (Arcade) - `.zip`, `.sms`
19. **Sega System C** (Arcade) - `.zip`, `.md`
20. **Sega System C2** (Arcade) - `.zip`, `.md`

---

## Ключевые возможности версии 1.4.15

- **Аутентичное аппаратное звучание и видео Sega:** выбор ядра FM-синтеза (`MAME YM2612` / потактовый `Nuked OPN2` / `YM2413 FM`), видеофильтр `Blargg NTSC` (`Composite` с прозрачностью дизеринга водопадов, `S-Video`, `RGB`, `Monochrome`), режимы чересстрочного вывода (`Bob`, `Weave`, `Progressive`), технология `Lock-On` (`Sonic & Knuckles`, `Game Genie`, `Pro Action Replay`) и гибкий выбор устройств портов (`3-Button`, `6-Button`, `Mega Mouse`, `Lightgun`, `4-Player Multitap`).
- **12 студийных 4K-безелов Duimon + 120 3D-корпусов консолей:** 6 тематических 4K-безелов в ландшафтной и портретной ориентации (`2560x1440` и `1080x2400`, WebP без текстовых водяных знаков с паритетом Android и Windows), встроенный шейдер `storm_mega_crt.glsl` и 120 3D-корпусов классических систем Sega.
- **Профессиональный редактор раскладок и Android TV:** линейки, привязка к сетке, зеркальное отражение L/R, история Отменить/Повторить, режим левши, режимы левого управления (крестовина / виртуальный стик / невидимый плавающий стик), круговое меню выбора скорости ускорения, 8-осевой аркадный рычаг, ТВ-баннер и встроенный файловый выборщик папок без SAF для Android TV.
- **Графика, Vulkan 1.0+ и шейдеры RetroArch:** OpenGL ES 3.2 / Vulkan 1.0+ (с поддержкой менеджера драйверов Qualcomm Adreno Turnip и ARM Mali PanVK / MaliSX2 на Android), Skia / SkSL на Windows, FSR 1 / FSR 3, каталог шейдеров `librashader` в 6 категориях с живым предпросмотром.
- **BIOS-менеджер, RetroAchievements, читы и мультиплеер:** автоматическое распознавание псевдонимов BIOS (`bios_aliases.json`), проверка контрольных сумм, полная поддержка достижений RetroAchievements (`Mega Drive`, `Sega CD`, `Sega 32X`, `Master System`, `Game Gear`, `SG-1000`), сканер памяти RAM, читы Game Genie / Pro Action Replay, сетевая игра LAN TCP и локальный 2-игроковый режим.
- **100% локализация на 12 языков:** Русский, English, Deutsch, Français, Español, Italiano, Português (Brasil), 日本語, 简体中文, 한국어, हिन्दी, Bahasa Indonesia.

---

## Сборка из исходного кода

### Android
```powershell
.\gradlew.bat assembleRelease
```

### Windows x64
```powershell
cmake -S core -B core/build-win64 -A x64
cmake --build core/build-win64 --config Release
dotnet publish windows/src/StormMega.Desktop/StormMega.Desktop.csproj -c Release -r win-x64
```

---

## Благодарности и открытые проекты (Credits)

- **Genesis Plus GX:** Eke-Eke и участники проекта (https://github.com/ekeeke/Genesis-Plus-GX, BSD-style / non-commercial).
- **PicoDrive:** notaz, Dave и участники libretro (MAME-like / GPL / BSD-compatible).
- **Nuked OPN2 (`YM2612`):** Alexey Khokholov / Nuke.YKT (LGPL-2.1).
- **Blargg `md_ntsc`:** Shay Green / blargg (LGPL-2.1).
- **libchdr / Zstandard / zlib / LZMA SDK:** Ryan Holtz, Meta Platforms, Jean-loup Gailly, Mark Adler и Igor Pavlov.
- **Duimon-Mega-Bezel & HSM Mega Bezel:** Duimon и HyperspaceMadness (GPL-3.0).
- **AMD FidelityFX FSR 1.0:** Advanced Micro Devices, Inc. (MIT).
- **Особая благодарность за тестирование:** `master1274` (4PDA - https://4pda.to/forum/index.php?showuser=5042804).
- **RetroAchievements (`rcheevos`):** Jamiras и участники сообщества RetroAchievements (https://github.com/RetroAchievements/rcheevos, MIT).
- **librashader:** Ronny Chan / SnowflakePowered (https://github.com/SnowflakePowered/librashader, MPL-2.0 / MIT) - многопроходной конвейер шейдеров RetroArch `.slang` / `.slangp`.
- **Google Oboe:** Google LLC (https://github.com/google/oboe, Apache-2.0) - низколатентный вывод звука AAudio / OpenSL ES на Android.
- **libadrenotools:** Billy Laws / bylaw и участники (https://github.com/bylaws/libadrenotools, BSD-2-Clause) - загрузка пользовательских драйверов Vulkan / Turnip на arm64-v8a.
- **WatermelonDS:** `SapphireRhodonite` и участники (дизайн-система интерфейса и вдохновение для эргономики Watermelon UI).
- **Avalonia UI и SkiaSharp:** Avalonia Team и Microsoft / Mono (MIT) - кроссплатформенный интерфейс и рендеринг Windows x64.
- **Jetpack Compose, AndroidX и Coil:** Google LLC и Coil Contributors (Apache-2.0) - декларативный UI Android и асинхронная загрузка обложек.
- **Libretro Thumbnails & slang-shaders:** сообщество libretro (MIT / GPL-3.0 / Public Domain) - обложки и шейдерные пресеты.
- **Лицензирование и приватность:** исходный код оболочки распространяется под **MPL-2.0** (без рекламы, без платных подписок, без телеметрии); см. [PRIVACY_POLICY.md](PRIVACY_POLICY.md) и [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
