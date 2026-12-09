<p align="center">
  <img src="logo.png" width="220" alt="STORM MEGA Logo" />
</p>

<h1 align="center">STORM MEGA</h1>

<p align="center">
  <strong>Флагманский кроссплатформенный эмулятор 12 консольных и аркадных систем Sega для Android и Windows x64 (единое оптимизированное ядро STORM CORE + 5-профильный STORM COMPILER + Vulkan 1.1 + шейдеры RetroArch librashader + 120 аутентичных 3D-корпусов + адаптивные раскладки 6-Button / 2-Button / Pico / SC-3000 / Arcade + интерфейс STORM Watermelon / AuroraFluid)</strong><br />
  Версия <code>1.0.0</code> | Платформы: <code>Android (arm64-v8a, armeabi-v7a, x86_64)</code> и <code>Windows x64</code>
</p>

<p align="center">
  <a href="https://github.com/ReiKatari/STORM_MEGA">GitHub Repository</a> -
  <a href="https://github.com/ReiKatari/STORM_MEGA/releases/tag/1.0.0">Релиз STORM MEGA 1.0.0</a> -
  <a href="https://stormgamesworld.ru/programs?repo=STORM_MEGA">Страница на STORM GAMES WORLD</a> -
  <a href="PRIVACY_POLICY.md">Политика конфиденциальности (Privacy Policy)</a> -
  <a href="THIRD_PARTY_LICENSES.md">Лицензии и компоненты (Third-Party Licenses)</a>
</p>

---

## О проекте

**STORM MEGA** - это современный 100% бесплатный эмулятор с открытым исходным кодом (без рекламы, подписок и телеметрии) для всех **12 классических платформ Sega** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**:

1. **Sega Genesis** (US) - `.md`, `.gen`, `.smd`, `.bin`
2. **Sega Mega Drive** (JP / EU) - `.md`, `.gen`, `.smd`, `.bin`
3. **Sega CD / Mega-CD** - `.chd`, `.cue`, `.iso`, `.m3u` (с декомпрессией `libchdr` + `zstd` и сменой дисков в реальном времени)
4. **Sega 32X** - `.32x` (автоматическая маршрутизация в высокоскоростной конвейер SH-2)
5. **Sega Master System** - `.sms`
6. **Sega Mark III** - `.sms` (с поддержкой FM-модуля YM2413)
7. **Sega Game Gear** - `.gg`
8. **Sega SG-1000 / II** - `.sg`
9. **Sega SC-3000** - `.sc` (с компактной экранной клавиатурой SC-3000)
10. **Sega Pico / Beena** - `.pico`, `.bna` (с сенсорным пером и кнопками перелистывания страниц)
11. **Sega Nomad / TeraDrive** - `.md`, `.gen`
12. **Sega Arcade (System E / C / C2, Mega-Tech, Mega Play)** - `.zip`, `.md`, `.sms` (с поддержкой `COIN` + `START`)

---

## Ключевые возможности версии 1.0.0

- **Единое нативное ядро `STORM CORE` + 5-профильный `STORM COMPILER`:** профили `Auto`, `Compatibility`, `Balanced`, `Performance` и `Ultra` с автоматическим выбором оптимального конвейера под 16-битную линейку, Sega CD, 32X и 8-битные системы.
- **120 уникальных 3D-корпусов консолей (по 10 для каждой из 12 платформ Sega) на Android и Windows:** аутентичные модели Model 1/2/3, Mega Drive Ring, Sega CD / CDX / WonderMega M1 & M2 / LaserActive, 32X Mushroom / Neptune / Tower of Power, Master System Grid / II, Mark III + FM Unit, Game Gear, SG-1000 / II / Othello, SC-3000 / SF-7000, Pico / Beena, Nomad / Mega Jet / TeraDrive, Astro City / Mega-Tech и фирменные неоновые издания `STORM STYLE`.
- **Адаптивные неперекрывающиеся сенсорные раскладки (Portrait & Landscape):** 6-кнопочный геймпад (`A/B/C/X/Y/Z + MODE + START`) для Genesis / MD / CD / 32X / Nomad, классические 2 кнопки (`1/2 + PAUSE/START`) для Master System / Mark III / SG-1000 / Game Gear, панель `KEYB` для SC-3000, стилус и перелистывание `< PAGE / PAGE >` для Sega Pico, `COIN + START` для Sega Arcade.
- **Звук и плавная перемотка (Fast-Forward / Rewind):** точный синтез YM2612, YM2413 FM, SN76489 PSG, Sega CD PCM / CD-DA и 32X PWM, плавное изменение темпа звука при ускорении и мгновенная перемотка назад.
- **Графика, апскейл и шейдеры RetroArch:** OpenGL ES 3.2 / Vulkan 1.1 (включая менеджер драйверов Qualcomm Adreno и ARM Mali PanVK на Android), SkSL-движок на Windows, апскейл 1x..4x, FSR1/FSR3, режим CRT NTSC и системные безелы с импортом PNG.
- **RetroAchievements, читы и мультиплеер:** полная поддержка достижений (`Mega Drive`, `Sega CD`, `Sega 32X`, `Master System`, `Game Gear`, `SG-1000`), сканер памяти RAM, читы Game Genie / Pro Action Replay, сетевая игра LAN TCP и 2-игроковый режим.
- **100% локализация на 12 языков:** Русский, English, Deutsch, Francais, Espanol, Italiano, Portugues, 日本語, 简体中文, 한국어, हिन्दी, Bahasa Indonesia.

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
