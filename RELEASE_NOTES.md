# STORM MEGA 1.3.0

## Русский (RU)
- **Единые оверлеи, 3D-анимации и 8-осевой аркадный рычаг:** обновлена анимация утапливания крестовины во всех эмуляторах, добавлен анимированный 8-осевой рычаг для аркадных платформ, горячие клавиши скрываются по умолчанию в аккуратную 2-рядную панель с быстрой заменой и переменой местами стика и крестовины.
- **Стабильный Vulkan 1.0 и поворот экрана:** устранен ложный откат Vulkan на OpenGL при повороте в ландшафтный режим и добавлены безопасные фоллбэки Vulkan 1.0 для старых устройств.
- **Ядро, производительность и исправления:** добавлен 8-осевой аркадный рычаг и полные английские названия для Sega System E/C/C2, Mega-Tech и Mega Play, плюс исправлен Vulkan 1.0 в ландшафтном режиме.

## English (EN)
- **Unified Overlays, 3D Press Animations & 8-Way Arcade Lever:** upgraded inward-depress D-Pad animations across all emulators, added an animated 8-way arcade lever for arcade systems, and unified hotkeys into a hidden-by-default 2-row drawer with 1-tap D-Pad/Stick toggle and position swap.
- **Stable Vulkan 1.0 & Landscape Rotation:** eliminated false Vulkan-to-OpenGL fallbacks during landscape rotation and added safe Vulkan 1.0 fallbacks for older devices.
- **Core, Performance & Fixes:** added animated 8-way arcade lever and full English titles for Sega System E/C/C2, Mega-Tech, and Mega Play, plus fixed Vulkan 1.0 landscape mode.

## Español (ES)
- **STORM MEGA 1.3.0:** Animaciones unificadas de cruceta hundida, palanca arcade de 8 direcciones, panel desplegable de 2 filas para teclas rapidas con intercambio de cruceta y stick, correccion de Vulkan 1.0 en horizontal y mejoras de rendimiento y estabilidad.

## Français (FR)
- **STORM MEGA 1.3.0:** Animations unifiees de croix directionnelle, levier arcade 8 directions, tiroir de raccourcis sur 2 lignes masque par defaut avec permutation croix/stick, correctif Vulkan 1.0 en mode paysage et optimisations de performances.

## Deutsch (DE)
- **STORM MEGA 1.3.0:** Einheitliche 3D-Steuerkreuz-Animationen, animierter 8-Wege-Arcade-Hebel, standardmaessig ausgeblendete 2-zeilige Hotkey-Leiste mit D-Pad/Stick-Tausch, Vulkan-1.0-Querformat-Fix sowie Leistungs- und Stabilitaetsverbesserungen.

## Italiano (IT)
- **STORM MEGA 1.3.0:** Animazioni unificate del D-Pad, leva arcade a 8 direzioni, pannello tasti rapidi su 2 righe nascosto di default con scambio D-Pad/Stick, correzione Vulkan 1.0 in orizzontale e miglioramenti di prestazioni e stabilita.

## Português (PT-BR)
- **STORM MEGA 1.3.0:** Animacoes unificadas do D-Pad, alavanca arcade de 8 direcoes, painel recolhivel de atalhos em 2 linhas com troca de posicao D-Pad/Stick, correcao do Vulkan 1.0 no modo paisagem e melhorias de desempenho e estabilidade.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.3.0:** Animasi D-Pad terpadu, tuas arkade 8 arah, panel tombol pintas 2 baris tersembunyi secara default dengan penukaran posisi D-Pad/Stick, perbaikan Vulkan 1.0 mode lanskap, serta peningkatan performa dan stabilitas.

## 日本語 (JA)
- **STORM MEGA 1.3.0:** 全エミュレータ共通の十字キー押し込みアニメーション、8方向アーケードレバー、標準非表示の2段ホットキーパネル(十字キー/スティック切替・位置入替対応)、横画面Vulkan 1.0修正、パフォーマンスと安定性の向上を実施しました。

## 한국어 (KO)
- **STORM MEGA 1.3.0:** 통합 십자키 눌림 애니메이션, 8방향 아케이드 레버, 기본 숨김 2줄 단축키 패널(십자키/스틱 전환 및 위치 교환 지원), 가로 화면 Vulkan 1.0 수정 및 성능/안정성 개선을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.3.0:** 统一十字键下沉按压动画与8方向街机摇杆，新增默认隐藏的双行快捷键抽屉(支持十字键与摇杆切换及位置互换)，修复横屏 Vulkan 1.0 回退问题并全面优化核心性能与稳定性。

## हिन्दी (HI)
- **STORM MEGA 1.3.0:** एकीकृत D-Pad एनिमेशन, 8-दिशा आर्केड लीवर, डिफॉल्ट रूप से छिपा हुआ 2-पंक्ति हॉटकी पैनल (D-Pad/स्टिक स्विच और स्थान अदला-बदली सहित), लैंडस्केप Vulkan 1.0 सुधार तथा प्रदर्शन और स्थिरता अनुकूलन शामिल हैं।

---

# STORM MEGA 1.2.0

## Русский (RU)
- **Vulkan 1.0 и поддержка драйвера MaliSX2 0.7.0:** снижено минимальное требование Vulkan с 1.1 до 1.0 для старых устройств и внедрена полная поддержка драйвера `bmdhacks/malisx2` 0.7.0 (включая GPU Mali 5-го поколения и Android 9+).
- **Гибкая настройка управления и оверлеев:** расширены настройки оверлея (иконки, цветовые акценты, стили стиков и кнопок) и исправлено срабатывание анимации левого стика при нажатии на крестовину.
- **Оптимизация и исправления платформы:** разделены фильтры `SG-1000` / `SG-1000 II` и `Pico` / `Beena`, добавлены индивидуальные стили оверлеев для Genesis / Mega Drive / Nomad / TeraDrive, добавлена кнопка `START` для SG-1000 и расширено сканирование аркадных платформ Sega.

## English (EN)
- **Vulkan 1.0 & MaliSX2 0.7.0 Driver Support:** lowered minimum Vulkan requirement from 1.1 to 1.0 for older devices and integrated full `bmdhacks/malisx2` 0.7.0 driver support (including 5th-gen Mali GPUs and Android 9+).
- **Flexible Controls & Overlay Customization:** expanded touch overlay customization (icons, accent colors, stick and button styles) and fixed D-Pad presses triggering left stick animation.
- **Platform Optimizations & Fixes:** separated `SG-1000` / `SG-1000 II` and `Pico` / `Beena` filters, added distinct overlay styles for Genesis / Mega Drive / Nomad / TeraDrive, added an explicit `START` button for SG-1000, and expanded Sega arcade discovery.

## Español (ES)
- **STORM MEGA 1.2.0:** Soporte completo de Vulkan 1.0 y controlador `bmdhacks/malisx2` 0.7.0, personalizacion flexible de controles y superposiciones, ademas de mejoras de rendimiento y estabilidad de plataforma.

## Français (FR)
- **STORM MEGA 1.2.0:** Prise en charge de Vulkan 1.0 et du pilote `bmdhacks/malisx2` 0.7.0, personnalisation avancee des commandes tactiles, ainsi que des optimisations de performances et correctifs de plateforme.

## Deutsch (DE)
- **STORM MEGA 1.2.0:** Volle Vulkan-1.0-Unterstuetzung und `bmdhacks/malisx2` 0.7.0 Treiberintegration, flexible Overlay- und Steuerungsanpassung sowie Plattform-Optimierungen und Fehlerbehebungen.

## Italiano (IT)
- **STORM MEGA 1.2.0:** Supporto completo Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizzazione avanzata dei controlli e degli overlay, insieme a miglioramenti di prestazioni e stabilita.

## Português (PT-BR)
- **STORM MEGA 1.2.0:** Suporte a Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizacao flexivel de controles e overlays, alem de otimizacoes de desempenho e correcoes de plataforma.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.2.0:** Dukungan penuh Vulkan 1.0 dan driver `bmdhacks/malisx2` 0.7.0, kustomisasi kontrol dan overlay yang fleksibel, serta optimasi performa dan perbaikan platform.

## 日本語 (JA)
- **STORM MEGA 1.2.0:** Vulkan 1.0対応および `bmdhacks/malisx2` 0.7.0 ドライバー統合、柔軟なオーバーレイ・操作カスタマイズ、プラットフォーム最適化と不具合修正を実施しました。

## 한국어 (KO)
- **STORM MEGA 1.2.0:** Vulkan 1.0 지원 및 `bmdhacks/malisx2` 0.7.0 드라이버 통합, 유연한 오버레이 및 컨트롤 사용자 지정, 플랫폼 성능 최적화와 오류 수정을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.2.0:** 完整支持 Vulkan 1.0 与 `bmdhacks/malisx2` 0.7.0 驱动，新增灵活的触控覆盖层与按键定制，并进行平台性能优化与问题修复。

## हिन्दी (HI)
- **STORM MEGA 1.2.0:** Vulkan 1.0 और `bmdhacks/malisx2` 0.7.0 ड्राइवर समर्थन, लचीला कंट्रोल व ओवरले कस्टमाइजेशन, तथा प्लेटफॉर्म प्रदर्शन अनुकूलन और बग सुधार शामिल किए गए हैं।

---

# STORM MEGA 1.1.1

## Русский (RU)
- **STORM GAMES WORLD (вкладка «Все» по умолчанию):** фильтр «Все» закреплен первым и открывается по умолчанию при входе в каталог на Android и Windows.
- **Обложки игр, Sega Pico и аркадные системы:** исправлен поиск файлов локального индекса обложек (`32x.txt`, `gg.txt`, `md.txt`, `pico.txt`, `scd.txt`, `sg1000.txt`, `sms.txt`), добавлены обложки Sega Pico (`Sega_-_PICO`) и фолбэк `MAME` / `FBNeo_-_Arcade_Games` для `System E`, `System C`, `System C2`, `Mega Play`, `Mega-Tech`, а также онлайн-подбор Libretro и резервная загрузка обложек с STORM GAMES WORLD.
- **Встроенные BIOS для Sega 32X и аркадных платформ:** добавлено и автоматизировано извлечение/копирование `32X_G_BIOS.BIN`, `32X_M_BIOS.BIN`, `32X_S_BIOS.BIN`, `megaplay.zip`, `megatech.zip` и всех системных файлов BIOS в рабочую директорию ядра на Android и Windows.
- **Единый интерфейс и компактный бейдж RA:** бейдж достижений унифицирован в компактный `RA` во всех карточках и инспекторе, обновлены подписи шейдеров (`STORM LCD`, `RetroArch Shaders`, «Галерея шейдеров и фильтров»).

## English (EN)
- **STORM GAMES WORLD ("All" Filter First & Default):** pinned the "All" filter chip first and made it the default selected tab on Android and Windows.
- **BoxArt Index, Sega Pico & Arcade Covers:** fixed local `boxart_index/*.txt` filename mapping (`32x.txt`, `gg.txt`, `md.txt`, `pico.txt`, `scd.txt`, `sg1000.txt`, `sms.txt`), added Sega Pico (`Sega_-_PICO`) and `MAME` / `FBNeo_-_Arcade_Games` cover fallbacks for `System E`, `System C`, `System C2`, `Mega Play`, `Mega-Tech`, plus online Libretro probing and STORM GAMES WORLD cover fallback.
- **Embedded 32X & Arcade BIOS Auto-Copy:** bundled and wired automatic extraction/copying of `32X_G_BIOS.BIN`, `32X_M_BIOS.BIN`, `32X_S_BIOS.BIN`, `megaplay.zip`, `megatech.zip`, and all system BIOS assets to runtime BIOS directories on Android and Windows.
- **UI Unification & Compact RA Badge:** unified achievement badges to compact `RA` across Android and Windows cards/inspector, and unified shader labels (`STORM LCD`, `RetroArch Shaders`, Shader & Filter Gallery).

## Español (ES)
- **STORM MEGA 1.1.1:** filtro «Todo» primero por defecto en STORM GAMES WORLD, indice de caratulas corregido con soporte de Sega Pico y arcade (`MAME` / `FBNeo`), copia automatica de BIOS 32X y arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), insignia compacta `RA` y etiquetas unificadas `STORM LCD` / `RetroArch Shaders`.

## Français (FR)
- **STORM MEGA 1.1.1:** filtre «Tout» en premier par defaut dans STORM GAMES WORLD, index des jaquettes corrige avec prise en charge Sega Pico et arcade (`MAME` / `FBNeo`), extraction automatique des BIOS 32X et arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), badge compact `RA` et libelles unifies `STORM LCD` / `RetroArch Shaders`.

## Deutsch (DE)
- **STORM MEGA 1.1.1:** Filter „Alle“ standardmaessig zuerst in STORM GAMES WORLD, korrigierter Cover-Index inklusive Sega Pico und Arcade (`MAME` / `FBNeo`), automatisches Kopieren der 32X- und Arcade-BIOS-Dateien (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), kompaktes `RA`-Abzeichen und einheitliche `STORM LCD` / `RetroArch Shaders`-Bezeichnungen.

## Italiano (IT)
- **STORM MEGA 1.1.1:** filtro «Tutti» per primo e predefinito in STORM GAMES WORLD, indice copertine corretto con supporto Sega Pico e arcade (`MAME` / `FBNeo`), copia automatica dei BIOS 32X e arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), badge compatto `RA` ed etichette unificate `STORM LCD` / `RetroArch Shaders`.

## Português (PT-BR)
- **STORM MEGA 1.1.1:** filtro «Todos» primeiro por padrao no STORM GAMES WORLD, indice de capas corrigido com suporte a Sega Pico e arcade (`MAME` / `FBNeo`), copia automatica dos BIOS 32X e arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), selo compacto `RA` e rotulos unificados `STORM LCD` / `RetroArch Shaders`.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.1.1:** filter "Semua" di posisi pertama dan default di STORM GAMES WORLD, perbaikan indeks sampul termasuk Sega Pico dan arkade (`MAME` / `FBNeo`), salin otomatis BIOS 32X dan arkade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), lencana ringkas `RA`, serta label `STORM LCD` / `RetroArch Shaders` yang seragam.

## 日本語 (JA)
- **STORM MEGA 1.1.1:** STORM GAMES WORLDで「すべて」タブを先頭・デフォルト化、カバーインデックス参照修正とSega Pico・アーケード (`MAME` / `FBNeo`) 対応、32XおよびアーケードBIOS (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`) の自動展開・コピー、コンパクトな `RA` バッジと `STORM LCD` / `RetroArch Shaders` 表記の統一を行いました。

## 한국어 (KO)
- **STORM MEGA 1.1.1:** STORM GAMES WORLD 기본 첫 번째 탭을 '전체'로 설정, Sega Pico 및 아케이드(`MAME` / `FBNeo`) 포함 커버 인덱스 수정 및 SGW 폴백 지원, 32X/아케이드 BIOS(`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`) 자동 복사, `RA` 컴팩트 배지 및 `STORM LCD` / `RetroArch Shaders` UI 통일을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.1.1:** STORM GAMES WORLD 默认首项显示「全部」标签，修复本地封面索引映射并新增 Sega Pico 与街机（`MAME` / `FBNeo`）封面及 SGW 回退加载，自动提取与复制 32X 及街机 BIOS（`32X_*_BIOS.BIN`、`megaplay.zip`、`megatech.zip`），统一精简 `RA` 徽章与 `STORM LCD` / `RetroArch Shaders` 标签。

## हिन्दी (HI)
- **STORM MEGA 1.1.1:** STORM GAMES WORLD में "सभी" टैब को पहला व डिफ़ॉल्ट बनाया गया, Sega Pico व आर्केड (`MAME` / `FBNeo`) सहित कवर इंडेक्स और SGW फ़ॉलबैक ठीक किया गया, 32X व आर्केड BIOS (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`) की स्वतः कॉपी जोड़ी गई, तथा `RA` बैज और `STORM LCD` / `RetroArch Shaders` लेबल एकरूप किए गए।

---

# STORM MEGA 1.1.0

## Русский (RU)
- **Кристально четкое изображение без размытия и сдвига цвета:** по умолчанию включен режим пиксельной резкости, сохранение оригинальной цветопередачи во всех шейдерах/бэкендах и 100% заполнение экрана по высоте в горизонтальной ориентации с сохранением исходных пропорций.
- **Студийные рамки и защита от конфликтов:** добавлены высокодетализированные безелы (альбомный и портретный режимы в стиле Mega Bezel / Duimon) и автоматическая взаимная блокировка конфликтующих опций (3D-скины и рамки, шейдеры и встроенные фильтры, FSR 3.1, соотношение сторон).
- **AMD FSR 3.1 (6 профилей):** добавлен полный 6-уровневый масштабатор AMD FSR 3.1 с режимом «Супер качество (80%)» по умолчанию.
- **STORM GAMES WORLD и платформы:** устранено дублирование карточек обновлений, добавлено мгновенное обновление статуса при установке, обновлении и удалении игр, возвращены полные названия платформ, связанные вкладки фильтров, а также встроенные BIOS-файлы и оптимизации STORM CORE / STORM COMPILER (AVX2/NEON + Lock-Free Triple Buffer).
- **Мультиплеер (4 режима):** полная поддержка локальной игры, локальной сети (LAN), игры через интернет по коду комнаты и режима «Локальный через интернет».

## English (EN)
- **Crisp Zero-Blur Video & Color Fidelity:** pixel-sharp default filtering, color-neutral swapchains/shaders, and full top-to-bottom height scaling in landscape while preserving original aspect ratio.
- **Studio Bezels & Setting Interlocks:** high-resolution landscape and portrait Mega Bezel / Duimon studio bezels plus automatic mutual exclusion for conflicting video/netplay options (including 3D Skin vs Bezel).
- **AMD FSR 3.1 (6 Tiers):** full 6-tier AMD FidelityFX FSR 3.1 pipeline defaulting to Super Quality (80%).
- **STORM GAMES WORLD, Platforms & Core Speed:** canonical update card deduplication, live install/update/delete status sync, full official platform names with linked tabs, embedded BIOS assets, and AVX2/NEON + lock-free Triple Buffer core optimizations.
- **4-Mode Multiplayer:** Local, LAN Discovery/TCP, Internet Room Code Relay, and Local-over-Internet tunneling.

## Español (ES)
- **STORM MEGA 1.1.0:** Video nitido sin desenfoque ni alteracion de color, altura completa en horizontal con proporcion original, biseles HD en vertical y horizontal, AMD FSR 3.1 (Super Quality 80%), bloqueo automatico de ajustes conflictivos, BIOS integrados, mejoras AVX2/NEON y multijugador Local, LAN, Internet y Local por Internet.

## Français (FR)
- **STORM MEGA 1.1.0:** Image nette sans flou ni derive de couleur, hauteur 100% en paysage avec ratio original, bordures HD portrait/paysage, AMD FSR 3.1 (Super Quality 80%), verrouillage mutuel des options conflictuelles, BIOS integres, optimisations AVX2/NEON et multijoueur Local, LAN, Internet et Local sur Internet.

## Deutsch (DE)
- **STORM MEGA 1.1.0:** Gestochen scharfes Bild ohne Unschaerfe oder Farbverschiebung, volle Hoehe im Querformat bei Original-Seitenverhaeltnis, HD-Bezels im Hoch- und Querformat, AMD FSR 3.1 (Super Quality 80%), automatische Konfliktsperre, integrierte BIOS-Dateien, AVX2/NEON-Optimierungen und Mehrspieler (Lokal, LAN, Internet, Lokal ueber Internet).

## Italiano (IT)
- **STORM MEGA 1.1.0:** Video nitido pixel-perfetto senza alterazioni di colore, schermo a tutta altezza in orizzontale con proporzioni originali, cornici HD verticali e orizzontali, AMD FSR 3.1 (Super Quality 80%), blocco automatico delle impostazioni in conflitto, BIOS integrati, ottimizzazioni AVX2/NEON e multigiocatore Locale, LAN, Internet e Locale via Internet.

## Português (PT-BR)
- **STORM MEGA 1.1.0:** Imagem nitida sem desfoque ou desvio de cor, altura total na horizontal mantendo proporcao original, molduras HD em retrato e paisagem, AMD FSR 3.1 (Super Quality 80%), bloqueio mutuo de opcoes conflitantes, BIOS embutidos, otimizacoes AVX2/NEON e multiplayer Local, LAN, Internet e Local pela Internet.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.1.0:** Tampilan tajam tanpa blur atau pergeseran warna, tinggi layar penuh di lanskap dengan rasio asli, bezel HD potret & lanskap, AMD FSR 3.1 (Super Quality 80%), penguncian otomatis pengaturan bentrok, BIOS terintegrasi, optimasi AVX2/NEON, serta multipemain Lokal, LAN, Internet, dan Lokal via Internet.

## 日本語 (JA)
- **STORM MEGA 1.1.0:** 滲み・色ずれゼロの鮮明映像、横向きフルハイト表示 (元アスペクト比維持)、縦横高精細スタジオベゼル、AMD FSR 3.1 (Super Quality 80%)、競合設定の相互ロック、BIOS内蔵、AVX2/NEON最適化、ローカル・LAN・インターネット・インターネット経由ローカルマルチプレイに対応しました。

## 한국어 (KO)
- **STORM MEGA 1.1.0:** 흐림 및 색상 왜곡 없는 선명한 화질, 원본 비율 유지 가로 전체 높이, 가로/세로 고해상도 베젤, AMD FSR 3.1 (Super Quality 80%), 충돌 설정 상호 잠금, BIOS 내장, AVX2/NEON 최적화, 로컬/LAN/인터넷/인터넷 경유 로컬 멀티플레이를 지원합니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.1.0:** 清晰无模糊、无偏色画面输出，横屏全高保持原始比例，横竖屏高分辨率边框，AMD FSR 3.1（80% 超级质量），冲突设置自动互斥锁定，内置 BIOS，AVX2/NEON 性能优化，以及本地、局域网、互联网与互联网联机隧道多人模式。

## हिन्दी (HI)
- **STORM MEGA 1.1.0:** बिना धुंधलापन व रंग बदलाव के स्पष्ट वीडियो, मूल अनुपात में पूर्ण ऊंचाई लैंडस्केप, पोर्ट्रेट/लैंडस्केप HD बेज़ेल, AMD FSR 3.1 (Super Quality 80%), परस्पर विरोधी सेटिंग लॉक, एम्बेडेड BIOS, AVX2/NEON सुधार और लोकल, LAN, इंटरनेट व इंटरनेट-द्वारा-लोकल मल्टीप्लेयर।

---

# STORM MEGA 1.0.2

## Русский (RU)
- **Исправление масштаба и цветов видео:** сохранение формата пикселей ядра RGB565/XRGB8888, убраны сжатие кадра в четверть экрана и зелёно-фиолетовые искажения, добавлена очистка буфера кадров.
- **Sega CD BIOS и платформы:** добавлены BIOS Sega CD для всех регионов, объединены Sega Mark III и Sega Master System, улучшено сканирование Nomad, Sega Arcade, SG-1000, SC-3000 и Pico.
- **Оверлей и разрешение:** плавное скрытие сенсорного оверлея при подключении геймпада и работа масштабирования 2x-4x во всех режимах.

## English (EN)
- **RGB565 Video & Quarter-Screen Fix:** stored exact libretro pixel format instead of guessing from pitch, eliminating top-left quarter scaling and green/purple tint.
- **Sega CD BIOS & Unified Platforms:** bundled Sega CD BIOS files for all regions, merged Sega Mark III with Sega Master System, and improved Nomad/Arcade/SG-1000/SC-3000/Pico detection.
- **Overlay Fade & Resolution Scale:** smooth gamepad overlay fade and enabled 2x-4x internal scaling in Nearest mode.

## Español (ES)
- **STORM MEGA 1.0.2:** Actualizacion de estabilidad, ocultacion suave de controles con gamepad y escalado de resolucion real.

## Français (FR)
- **STORM MEGA 1.0.2:** Mise a jour de stabilite, masquage fluide de l'overlay avec manette et mise a l'echelle de resolution.

## Deutsch (DE)
- **STORM MEGA 1.0.2:** Stabilitaetsupdate mit sanftem Controller-Overlay-Fade und echter Aufloesungsskalierung.

## Italiano (IT)
- **STORM MEGA 1.0.2:** Aggiornamento stabilita con dissolvenza fluida dell'overlay con gamepad e scaling reale della risoluzione.

## Português (PT)
- **STORM MEGA 1.0.2:** Atualizacao de estabilidade com ocultacao suave do overlay com controle e escala de resolucao real.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.0.2:** Pembaruan stabilitas dengan transisi sembunyi kontrol halus saat gamepad terhubung dan skala resolusi penuh.

## 日本語 (JA)
- **STORM MEGA 1.0.2:** 映像描画の安定化、ゲームパッド接続時のオーバーレイ滑らかフェード、解像度スケーリング動作を改善しました。

## 한국어 (KO)
- **STORM MEGA 1.0.2:** 영상 갱신 안정화, 게임패드 연결 시 오버레이 부드러운 페이드 및 해상도 스케일링 동작을 개선했습니다.

## 简体中文 (ZH)
- **STORM MEGA 1.0.2:** 修复画面刷新与渲染问题，新增手柄连接平滑淡出并完善全平台分辨率缩放功能。

## हिन्दी (HI)
- **STORM MEGA 1.0.2:** वीडियो रेंडरिंग स्थिरता, गेमपैड कनेक्ट होने पर स्मूद ओवरले फेड और पूर्ण रिज़ॉल्यूशन स्केलिंग में सुधार।
# STORM MEGA 1.0.1

## Русский (RU)
- **Обложки STORM GAMES WORLD и полные названия платформ:** добавлены полные индексы Libretro для Mega Drive, Master System, Game Gear, Sega CD, 32X и SG-1000, обновлены фильтры до полных названий (Sega CD, Sega Master System, Sega Game Gear, Sega SG-1000, Sega Pico, Sega Nomad, Sega Mega-Tech).
- **Поворот экрана и размер кнопок:** исправлен вьюпорт Vulkan/GLES при смене ориентации и увеличены 6-кнопочный блок и крестовина под палец.

## English (EN)
- **STORM GAMES WORLD Covers & Full Platform Names:** bundled Libretro boxart indexes for all Sega platforms and standardized canonical filter labels (Sega CD, Sega Master System, Sega Game Gear, Sega SG-1000, Sega Pico, Sega Nomad, Sega Mega-Tech).
- **Rotation Viewport & Controls:** fixed Vulkan/GLES viewport sync on rotation and enlarged 6-button layout and landscape D-Pad.

## Español (ES)
- **STORM MEGA 1.0.1:** Actualizacion de rendimiento, portadas de STORM GAMES WORLD, rotacion de pantalla, botones comodos y nombres completos de plataformas.

## Français (FR)
- **STORM MEGA 1.0.1:** Mise a jour des performances, jaquettes STORM GAMES WORLD, rotation de l'ecran, boutons tactiles agrandis et noms complets des plateformes.

## Deutsch (DE)
- **STORM MEGA 1.0.1:** Leistungsverbesserungen, STORM GAMES WORLD Cover, stabiler Bildschirm-Drehungs-Viewport, groessere Tasten und vollstaendige Plattformnamen.

## Italiano (IT)
- **STORM MEGA 1.0.1:** Miglioramenti delle prestazioni, copertine STORM GAMES WORLD, rotazione schermo stabile, tasti piu comodi e nomi completi delle piattaforme.

## Português (PT)
- **STORM MEGA 1.0.1:** Melhorias de desempenho, capas STORM GAMES WORLD, rotacao de tela estavel, botoes maiores e nomes completos das plataformas.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.0.1:** Pembaruan performa, sampul STORM GAMES WORLD, rotasi layar stabil, ukuran tombol nyaman, dan nama platform lengkap.

## 日本語 (JA)
- **STORM MEGA 1.0.1:** パフォーマンス改善、STORM GAMES WORLDカバー表示修正、画面回転時のビューポート安定化、ボタンサイズ最適化、プラットフォーム正式名称統一。

## 한국어 (KO)
- **STORM MEGA 1.0.1:** 성능 최적화, STORM GAMES WORLD 커버 표시 수정, 화면 회전 뷰포트 안정화, 버튼 크기 개선 및 정식 플랫폼 명칭 적용.

## 简体中文 (ZH)
- **STORM MEGA 1.0.1:** 性能优化、STORM GAMES WORLD封面加载修复、横竖屏旋转视口同步修复、触控按键尺寸优化以及完整平台名称统一。

## हिन्दी (HI)
- **STORM MEGA 1.0.1:** प्रदर्शन सुधार, STORM GAMES WORLD कवर लोडिंग, स्क्रीन रोटेशन व्यूपोर्ट फिक्स, बड़े टच बटन और पूर्ण प्लेटफ़ॉर्म नाम।
# STORM MEGA 1.0.0

## Русский (RU)
- **Первый официальный релиз STORM MEGA 1.0.0 для Android и Windows x64:** единое нативное ядро STORM CORE с поддержкой всех 12 систем Sega (`Sega Genesis`, `Sega Mega Drive`, `Sega CD / Mega-CD`, `Sega 32X`, `Sega Master System`, `Sega Mark III`, `Sega Game Gear`, `Sega SG-1000 / II`, `Sega SC-3000`, `Sega Pico / Beena`, `Sega Nomad / TeraDrive`, `Sega Arcade`).
- **120 уникальных 3D-корпусов консолей:** по 10 аутентичных моделей и коллекционных изданий STORM STYLE для каждой из 12 платформ на Android и Windows.
- **Уникальные раскладки под каждую платформу:** 6-кнопочный геймпад (`A/B/C/X/Y/Z + MODE + START`), 2-кнопочная классика (`1/2 + PAUSE/START`), стилус и перелистывание страниц для Pico, экранная клавиатура для SC-3000 и аркадные кнопки `COIN + START`.
- **Полный набор функций STORM:** 5-профильный STORM COMPILER, поддержка `.chd` (libchdr + zstd) и смены дисков Sega CD, RetroAchievements для всех поддерживаемых систем Sega, читы Game Genie / PAR, сканер RAM, шейдеры RetroArch, CRT NTSC и 100% перевод на 12 языков.

## English (EN)
- **Initial release of STORM MEGA 1.0.0 for Android & Windows x64:** unified STORM CORE engine supporting all 12 Sega platforms (`Sega Genesis`, `Sega Mega Drive`, `Sega CD / Mega-CD`, `Sega 32X`, `Sega Master System`, `Sega Mark III`, `Sega Game Gear`, `Sega SG-1000 / II`, `Sega SC-3000`, `Sega Pico / Beena`, `Sega Nomad / TeraDrive`, `Sega Arcade`).
- **120 Unique 3D Console Skins:** 10 hardware replicas and STORM STYLE editions per platform across Android and Windows.
- **Per-Platform Non-Overlapping Controls:** 6-button (`A/B/C/X/Y/Z + MODE + START`), 2-button (`1/2 + PAUSE/START`), Pico stylus + page turn, SC-3000 compact keyboard, and Arcade `COIN + START`.
- **Complete STORM Feature Set:** 5-profile STORM COMPILER, `.chd` (`libchdr` + `zstd`) Sega CD disc swapping, RetroAchievements across Sega consoles, Game Genie / PAR cheats, RAM search, RetroArch shaders, CRT NTSC mode, and 12-language localization.

## Español (ES)
- **Lanzamiento inicial de STORM MEGA 1.0.0 para Android y Windows x64:** motor unificado STORM CORE compatible con las 12 plataformas Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`).
- **120 carcasas 3D unicas:** 10 modelos por plataforma con controles tactiles sin superposiciones, soporte `.chd` (`libchdr` + `zstd`), RetroAchievements, trucos Game Genie / PAR y localizacion completa en 12 idiomas.

## Français (FR)
- **Sortie initiale de STORM MEGA 1.0.0 pour Android et Windows x64 :** moteur unifie STORM CORE prenant en charge les 12 systemes Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`).
- **120 coques 3D uniques :** 10 modeles par console, controles tactiles adaptes sans chevauchement, decompression `.chd` (`libchdr` + `zstd`), RetroAchievements, codes Game Genie / PAR et traduction complete en 12 langues.

## Deutsch (DE)
- **Erste Veroeffentlichung von STORM MEGA 1.0.0 fuer Android und Windows x64:** vereinter STORM CORE fuer alle 12 Sega-Plattformen (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`).
- **120 einzigartige 3D-Konsolen-Skins:** 10 Designs pro Plattform, ueberlappungsfreie Steuerung, `.chd`-Unterstuetzung (`libchdr` + `zstd`), RetroAchievements, Game Genie / PAR Cheats und 12 Sprachen.

## Italiano (IT)
- **Prima versione ufficiale di STORM MEGA 1.0.0 per Android e Windows x64:** motore unificato STORM CORE per tutte le 12 piattaforme Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`).
- **120 skin console 3D uniche:** 10 modelli per sistema, overlay senza sovrapposizioni, supporto `.chd` (`libchdr` + `zstd`), RetroAchievements, trucchi Game Genie / PAR e traduzione in 12 lingue.

## Português (PT)
- **Lancamento inicial do STORM MEGA 1.0.0 para Android e Windows x64:** nucleo unificado STORM CORE com suporte completo as 12 plataformas Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`).
- **120 skins 3D exclusivas:** 10 modelos por plataforma, controles adaptativos sem sobreposicao, `.chd` (`libchdr` + `zstd`), RetroAchievements, codigos Game Genie / PAR e 12 idiomas.

## Bahasa Indonesia (ID)
- **Rilis perdana STORM MEGA 1.0.0 untuk Android dan Windows x64:** mesin terpadu STORM CORE yang mendukung 12 platform Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`).
- **120 Skin Konsol 3D Unik:** 10 desain per platform, tata letak tombol tanpa tumpang tindih, dukungan `.chd` (`libchdr` + `zstd`), RetroAchievements, cheat Game Genie / PAR, dan 12 bahasa.

## 日本語 (JA)
- **Android / Windows x64 版 STORM MEGA 1.0.0 初回リリース:** 統合ネイティブコア STORM CORE によりセガ全12機種（`Genesis` / `Mega Drive` / `Sega CD` / `32X` / `Master System` / `Mark III` / `Game Gear` / `SG-1000` / `SC-3000` / `Pico` / `Nomad` / `Sega Arcade`）に対応。
- **120種類の3Dコンソールシェル:** 各プラットフォーム10種類の実機デザイン＆オリジナルスタイル、重なりのない最適レイアウト、`.chd`（`libchdr` + `zstd`）対応、RetroAchievements、Game Genie / PAR チート、12言語完全対応を搭載。

## 한국어 (KO)
- **Android 및 Windows x64용 STORM MEGA 1.0.0 정식 출시:** 통합 STORM CORE 엔진으로 12개 세가 플랫폼(`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`)을 완벽 지원합니다.
- **120종 3D 콘솔 스킨:** 플랫폼별 10개 스킨, 겹침 없는 플랫폼별 터치 오버레이, `.chd` (`libchdr` + `zstd`) 지원, RetroAchievements, Game Genie / PAR 치트 및 12개 언어 현지화를 제공합니다.

## 简体中文 (ZH)
- **STORM MEGA 1.0.0 Android 与 Windows x64 正式发布:** 统一 STORM CORE 核心完整支持全部 12 大世嘉平台（`Genesis`、`Mega Drive`、`Sega CD`、`32X`、`Master System`、`Mark III`、`Game Gear`、`SG-1000`、`SC-3000`、`Pico`、`Nomad`、`Sega Arcade`）。
- **120款3D机身外观:** 每个平台标配10款独特外观，独立防遮挡按键布局，支持 `.chd`（`libchdr` + `zstd`）、RetroAchievements 成就、Game Genie / PAR 金手指与 12 种语言。

## हिन्दी (HI)
- **Android और Windows x64 के लिए STORM MEGA 1.0.0 का पहला रिलीज़:** एकीकृत STORM CORE इंजन सभी 12 सेगा सिस्टम (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`) का समर्थन करता है।
- **120 अनोखी 3D कंसोल स्किन:** प्रति प्लेटफॉर्म 10 डिज़ाइन, बिना ओवरलैप टच कंट्रोल, `.chd` (`libchdr` + `zstd`) समर्थन, RetroAchievements, Game Genie / PAR चीट्स और 12 भाषाएं शामिल हैं।
