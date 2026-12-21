# STORM MEGA 1.4.13

## Русский (RU)
- **Стабильность Android 13 и плавный старт:** тема интерфейса применяется до `super.onCreate()`, полноэкранный режим откладывается через `decorView.post`, а сканирование томов хранилища выполняется вне главного потока.
- **Аутентичные ТВ-таблицы и живой фон:** обновлены таблицы УЭИТ-0167, ТИТ-0249 бис, SMPTE RP 219, Philips PM5544, EBU, Telefunken FuBK, белый снежок и RCA Indian Head; живой калибровочный фон работает на главном экране, в Настройках, STORM GAMES WORLD и на Windows x64 с полноэкранным просмотрщиком.
- **Двухступенчатая стереопанорама DSP (Android и Windows):** внедрен единый алгоритм с моно-басом 140 Гц, задержкой 12 отсчетов, 2-каскадным фазовым всепропускающим фильтром и мягким лимитером выше 0.85, регулировка 0..12 и статус «Выключено» без сокращений.
- **Улучшенная библиотека и онбординг:** во время сканирования показывается аккуратная карточка прогресса вместо пустого экрана, добавлено компактное состояние для настроенных пустых папок, защищено удаление кэша во время скана, выровнены кнопки (48dp) и кнопки томов памяти.
- **Точное сопоставление и загрузка STORM GAMES WORLD:** объединяются данные всех источников каталога с сохранением MD5, CRC, размера и SHA-1 заголовка CHD v5, исправлен приоритет URL `/dl/<releaseId>`, добавлена очистка устаревших `.part` и проверка размера файла.

## English (EN)
- **Android 13 Startup Stability:** applies theme before `super.onCreate()`, defers immersive fullscreen via `decorView.post`, and moves storage volume enumeration off the main thread.
- **Authentic TV Test Cards & Live Background:** updated UEIT-0167, TIT-0249 bis, SMPTE RP 219, Philips PM5544, EBU, Telefunken FuBK, analog White Snow, and RCA Indian Head assets; live calibration background now renders behind Home, Settings, STORM GAMES WORLD, and Windows x64 with a fullscreen viewer.
- **Dual-Stage Stereo Panorama DSP (Android & Windows):** upgraded DSP with 140 Hz mono-bass anchor, >220 Hz 12-sample delay + 2-stage all-pass pseudo-stereo decorrelator, soft-knee limiter above 0.85, and live 0..12 slider.
- **Library Scan UX & Onboarding Layout:** added centered scanning progress card and compact empty-configured-folders card, guarded cache pruning during active scans, and aligned frosted onboarding buttons (48dp) and storage volume pills.
- **SGW Version Matching & Download Hardening:** merged per-platform and overview translation entries preserving MD5/CRC/size/CHD v5 SHA-1, prioritized `/dl/<releaseId>` download order, fixed base-ROM tuple parsing, cleared stale `.part` files on release change, and verified downloaded byte sizes.

## Español (ES)
- **STORM MEGA 1.4.13:** Inicio estable en Android 13, cartas de ajuste TV autenticas con fondo en vivo y visor a pantalla completa en Android y Windows, DSP de panorama estereo de doble etapa (0..12), tarjeta de escaneo y botones uniformes en biblioteca vacia, y emparejamiento/descarga mejorados de STORM GAMES WORLD con SHA-1 CHD v5.

## Français (FR)
- **STORM MEGA 1.4.13:** Demarrage stable sous Android 13, mires TV authentiques avec arriere-plan anime et visionneuse plein ecran sur Android et Windows, DSP panorama stereo double etage (0..12), carte de progression du scan et onboarding aligne, ainsi que correspondance et telechargement STORM GAMES WORLD renforces avec SHA-1 CHD v5.

## Deutsch (DE)
- **STORM MEGA 1.4.13:** Stabiler Android-13-Start, authentische TV-Testbilder mit Live-Hintergrund und Vollbild-Viewer unter Android und Windows, zweistufiger Stereopanorama-DSP (0..12), Scan-Fortschrittskarte mit einheitlichen Onboarding-Buttons sowie verbessertes STORM GAMES WORLD Matching mit CHD-v5-SHA-1-Pruefung.

## Italiano (IT)
- **STORM MEGA 1.4.13:** Avvio stabile su Android 13, monoscopi TV autentici con sfondo attivo e visualizzatore a schermo intero su Android e Windows, DSP panorama stereo a doppio stadio (0..12), scheda di scansione e onboarding allineato, e corrispondenza/download STORM GAMES WORLD potenziati con SHA-1 CHD v5.

## Português (PT-BR)
- **STORM MEGA 1.4.13:** Inicializacao estavel no Android 13, padroes de teste de TV autenticos com fundo ao vivo e visualizador em tela cheia no Android e Windows, DSP de panorama estereo de estagio duplo (0..12), card de varredura com botoes alinhados e correspondencia/download do STORM GAMES WORLD aprimorados com SHA-1 CHD v5.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.4.13:** Stabilitas startup Android 13, pola uji TV autentik dengan latar aktif dan penampil layar penuh di Android dan Windows, DSP panorama stereo dua tahap (0..12), kartu pemindaian perpustakaan dengan tombol seragam, serta pencocokan dan unduhan STORM GAMES WORLD yang diperkuat dengan SHA-1 CHD v5.

## 日本語 (JA)
- **STORM MEGA 1.4.13:** Android 13起動の安定化、AndroidおよびWindowsでの本格TVテストカードとライブ背景・全画面ビューア、デュアルステージ・ステレオパノラマDSP(0..12)、スキャン進捗カードと均整化されたオンボーディングUI、CHD v5 SHA-1対応のSTORM GAMES WORLD照合・ダウンロード改善を実装しました。

## 한국어 (KO)
- **STORM MEGA 1.4.13:** Android 13 시작 안정화, Android 및 Windows용 정통 TV 테스트 패턴 라이브 배경과 전체 화면 뷰어, 듀얼 스테이지 스테레오 파노라마 DSP(0..12), 스캔 진행 카드 및 정렬된 온보딩 버튼, CHD v5 SHA-1을 지원하는 STORM GAMES WORLD 매칭 및 다운로드 개선을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.4.13:** 提升 Android 13 启动稳定性，为 Android 与 Windows 带来原汁原味的电视测试图实时背景与全屏查看器，升级双阶立体声全景 DSP(0..12)，新增扫描进度卡片与统一对齐的引导按钮，并强化支持 CHD v5 SHA-1 的 STORM GAMES WORLD 版本匹配与下载校验。

## हिन्दी (HI)
- **STORM MEGA 1.4.13:** Android 13 स्टार्टअप स्थिरता, Android और Windows पर प्रामाणिक TV टेस्ट कार्ड लाइव बैकग्राउंड और फुलस्क्रीन व्यूअर, डुअल-स्टेज स्टीरियो पैनोरमा DSP (0..12), स्कैन प्रगति कार्ड व संरेखित ऑनबोर्डिंग बटन, और CHD v5 SHA-1 समर्थन के साथ बेहतर STORM GAMES WORLD मिलान और डाउनलोड जोड़ा गया है।

---

# STORM MEGA 1.4.11

## Русский (RU)
- **Кристально чистый звук и стабильность Android 13 / TV Box:** полностью устранены принудительные глухие low-pass фильтры звука и инверсия Oboe DRC (возвращено чистое звучание эталона 1.3.0), перенесены защита пересоздания Vulkan-семафоров, безопасный жизненный цикл пользовательских ICD-драйверов (`safe_close_vk_lib`), единственная активная видеоповерхность и троттленный ADPF, исключающие белый экран и вылеты на Android 13 и ТВ-приставках.
- **Истинно замедленная перемотка Rewind:** скорость 0.5x откалибрована до плавного покадрового замедления (~6 кадров/сек назад с учетом интервала снимков) для миллисекундного контроля, сохранены единые 3 жеста (короткое нажатие, удержание, двойной клик для кругового меню скорости) для Ускорения и Перемотки.
- **Крупные горячие клавиши и идеальные оверлеи:** горячие клавиши в горизонтальном режиме увеличены в 1.5+ раза (от 44dp) с гарантированным резервом пространства без наложения и обрезки кнопок платформ (MIC, COIN, L/R, ZL/ZR), во всех эмуляторах применена единая прямоугольная портретная панель горячих клавиш и аутентичная ровная геометрия реальных контроллеров без наклонов.
- **Полная унификация главного экрана, Настроек и Windows x64:** внедрена единая строка сортировки в стиле STORM GCW (выпадающий список с иконками A-Z, Недавние, По времени, Платформа + счетчик игр + Сетка/Список), двойные выпадающие фильтры Категорий и Платформ с иконками, единый 12-раздельный хаб Настроек, 5 канонических профилей STORM COMPILER, 4 профиля производительности, очищенные рабочие шейдеры и уникальные безели.
- **Платформенные улучшения STORM MEGA:** Панель горячих клавиш обновлена цветными иконками, плавными анимациями нажатий и подсветкой по эталону STORM NES; в меню паузы добавлены канонические цветные значки и порядок плиток (уникальные настройки Sega в конце); удалена дублирующая плашка обновлений SGW, кнопка выхода скрыта на телефонах и планшетах, добавлены выпадающий фильтр MOD с уникальными иконками и полноширинная панель Сортировки с 4 новыми иконками, уменьшен заголовок (280 правил EQ8 Ultra).

## English (EN)
- **MTK/Mali Vulkan & MaliSX2 Driver Support:** removed SELinux-fragile `/dev/mali0` gate blocking MaliSX2 detection on Android 11+ devices and added `panvkPreferred` library fallback when custom driver packages omit `libraryName` in `meta.json`.
- **Crystal-Clear Audio & Android 13 / TV Box Stability:** eliminated forced muffled audio low-pass filters and Oboe DRC issues (restoring crystal-clear 1.3.0-grade fidelity), deployed Vulkan acquire semaphore recreation, safe custom ICD lifecycle (`safe_close_vk_lib`), single active video surface allocation, and throttled ADPF to eliminate 2-3 minute white-screen exits on Android 13 TV boxes.
- **True Slow-Motion Rewind Calibration:** calibrated 0.5x rewind to smooth millisecond-accurate slow motion (~6 game frames/sec backward, capture-interval compensated) with unified 3-gesture controls (tap toggle, hold momentary, double-tap radial speed wheel) for both Fast-Forward and Rewind.
- **Larger Landscape Hotkeys & Authentic Overlays:** enlarged landscape wing hotkeys by 1.5x+ (>= 44dp) with dedicated clearance preventing MIC/COIN/shoulder overlap, unified edge-to-edge rectangular portrait hotkey bars, and authentic straight real-hardware controller geometry across all platforms.
- **Full Home, Settings & Windows x64 Unification:** unified STORM GCW-style Sort Bar (icon dropdown + game counter + Grid/List toggle), dual Category + Platform icon dropdowns, 12-section Settings hub, 5 canonical STORM COMPILER modes, 4 Performance modes, deduplicated working shaders, and unique platform bezels.
- **STORM MEGA Highlights:** Upgraded in-game hotkey bar with colored icons, press animations, and active glow matching STORM NES; unified Pause Menu colored tile icons and canonical ordering (Sega-specific controls at the end); removed top SGW banner, gated Exit to TV only, added MOD dropdown with unique icons, full-width Sort bar with 4 new icons, compact title, and proper SGW URI encoding (280-rule EQ8 Ultra).

## Español (ES)
- **STORM MEGA 1.4.11:** Audio cristalino sin filtro low-pass forzado, estabilidad total en Android 13 y TV Box (semaforos Vulkan y superficie unica), rebobinado 0.5x en camara lenta real, teclas rapidas horizontales 1.5x mas grandes sin solapamiento, barra de ordenacion unificada estilo STORM GCW, 12 secciones de Ajustes y paridad completa en Windows x64. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.4.11:** Audio cristallin sans filtre passe-bas force, stabilite Android 13 / TV Box (semaphores Vulkan et surface unique), rembobinage 0.5x au ralenti precis, raccourcis paysage agrandis 1.5x sans chevauchement, barre de tri unifiee style STORM GCW, 12 sections de Parametres et parite Windows x64 complete. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.4.11:** Kristallklarer Ton ohne erzwungenen Tiefpassfilter, volle Android 13 / TV-Box-Stabilitaet (Vulkan-Semaphoren und Einzelflaeche), echtes Zeitlupen-Rewind bei 0.5x, 1.5x groessere Querformat-Hotkeys ohne Ueberlappung, einheitliche STORM GCW-Sortierleiste, 12 Einstellungsbereiche und Windows x64 Paritaet. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.4.11:** Audio cristallino senza filtro passa-basso forzato, stabilita completa su Android 13 e TV Box (semafori Vulkan e superficie singola), riavvolgimento 0.5x al rallentatore reale, tasti rapidi orizzontali 1.5x piu grandi senza sovrapposizioni, barra ordinamento stile STORM GCW, 12 sezioni Impostazioni e parita Windows x64. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM MEGA 1.4.11:** Audio cristalino sem filtro passa-baixa forcado, estabilidade total no Android 13 e TV Box (semaforos Vulkan e superficie unica), retrocesso 0.5x em camera lenta real, atalhos horizontais 1.5x maiores sem sobreposicao, barra de ordenacao unificada estilo STORM GCW, 12 secoes de Configuracoes e paridade Windows x64. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.4.11:** Audio jernih tanpa filter low-pass paksa, stabilitas penuh Android 13 / TV Box (semafor Vulkan dan permukaan tunggal), rewind 0.5x gerak lambat presisi, tombol pintas lanskap 1.5x lebih besar tanpa tumpang tindih, bilah urut terpadu gaya STORM GCW, 12 halaman Pengaturan, dan paritas Windows x64. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.4.11:** 強制ローパスフィルタを除去したクリアな音質、Android 13 / TV Box向けVulkanセマフォ再生成・単一サーフェスによる安定化、真のスローモーション0.5x巻き戻し、重なりのない1.5倍大型横画面ホットキー、STORM GCW形式の並び替えバー、12カテゴリ統一設定およびWindows x64完全統一を実現しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.4.11:** 강제 로우패스 필터를 제거한 선명한 오디오, Android 13 / TV 박스 안정화(Vulkan 세마포어 재생성 및 단일 서피스), 진정한 슬로우모션 0.5x 되감기, 겹침 없는 1.5배 대형 가로 핫키, STORM GCW 스타일 정렬 바, 12개 통합 설정 페이지 및 Windows x64 완전 통일을 적용했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.4.11:** 彻底移除强制闷音低通滤波并恢复清澈音质，全面加固 Android 13 与电视盒子稳定性（Vulkan 信号量重建与单一画面层），精准校准 0.5x 慢动作倒带，横屏快捷键放大 1.5 倍以上且零重叠，统一 STORM GCW 风格排序栏、12 大设置页面及 Windows x64 完整体验。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM MEGA 1.4.11:** जबरन मफल लो-पास ऑडियो हटाकर साफ ध्वनि, Android 13 और TV Box स्थिरता (Vulkan सेमाफोर और सिंगल सरफेस), सटीक स्लो-मोशन 0.5x रिवाइंड, बिना ओवरलैप 1.5x बड़े लैंडस्केप हॉटकी, STORM GCW शैली की सॉर्ट बार, 12 एकीकृत सेटिंग पेज और Windows x64 पूर्ण समानता जोड़ी गई है। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

---

# STORM MEGA 1.4.4

## Русский (RU)
- **Иконки платформ в STORM GAMES WORLD (Android и Windows):** добавлены фирменные иконки платформ для всех 20 систем Sega и вкладки переводов в фильтрах каталога STORM GAMES WORLD.
- **Безопасное удаление игр с подтверждением:** добавлен пункт удаления игры в контекстное меню (долгое нажатие, кнопка меню и правый клик на Windows) с диалогом подтверждения, очисткой неиспользуемых треков `.cue`, проверкой прав записи SAF и защитой облачных записей SGW от удаления.
- **Полная поддержка MicroSD и USB OTG:** исправлено обнаружение накопителей без UUID, добавлено динамическое обновление подключенных томов, сохранение прав чтения и записи SAF, сохранение библиотеки при отключении съемного носителя и безопасное сканирование корней дисков на Windows (`IgnoreInaccessible`).
- **Прямой запуск игр из STORM GAMES WORLD:** добавлена опциональная настройка показа игр каталога в главной библиотеке с мгновенным запуском через временный LRU-кэш `sgw_stream_cache` без ручной загрузки в папку ROM.

## English (EN)
- **Platform Icons in STORM GAMES WORLD (Android & Windows):** added bespoke platform icons across all 20 Sega systems and translations filters in the STORM GAMES WORLD catalog.
- **Safe Game Deletion with Confirmation:** added Delete Game to long-press, 3-dot, and Windows right-click context menus with confirmation modal, unshared `.cue` track cleanup, SAF write-permission checks, and read-only protection for cloud SGW entries.
- **100% MicroSD & USB OTG Storage Support:** fixed null-UUID removable volume detection, added dynamic hot-plug refresh, persistable SAF READ+WRITE grants, unreachable-folder library preservation, and safe Windows drive-root scanning (`IgnoreInaccessible`).
- **Opt-In Direct Launch from STORM GAMES WORLD:** added a reactive Settings toggle to merge SGW catalog games into the main library and launch them via a temporary LRU `sgw_stream_cache` without manual download.

## Español (ES)
- **STORM MEGA 1.4.4:** Iconos de plataforma en STORM GAMES WORLD para los 20 sistemas Sega, eliminación segura de juegos con confirmación y protección para entradas en la nube, soporte completo de MicroSD y USB OTG con conservación de carpetas desconectadas y escaneo seguro en Windows, además de inicio directo opcional desde STORM GAMES WORLD mediante caché LRU temporal. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.4.4:** Icônes de plateforme dans STORM GAMES WORLD pour les 20 systèmes Sega, suppression sécurisée des jeux avec confirmation et blocage des entrées cloud, prise en charge complète MicroSD et USB OTG avec préservation des dossiers déconnectés et analyse sécurisée sous Windows, ainsi que lancement direct optionnel depuis STORM GAMES WORLD via le cache LRU temporaire. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.4.4:** Plattformsymbole in STORM GAMES WORLD für alle 20 Sega-Systeme, sicheres Löschen von Spielen mit Bestätigung und Schreibschutz für Cloud-Einträge, vollständige MicroSD- und USB-OTG-Unterstützung mit Erhalt getrennter Ordner und sicherem Windows-Scan sowie optionaler Direktstart aus STORM GAMES WORLD über den temporären LRU-Cache. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.4.4:** Icone delle piattaforme in STORM GAMES WORLD per tutti i 20 sistemi Sega, eliminazione sicura dei giochi con conferma e protezione per i titoli cloud, supporto completo MicroSD e USB OTG con conservazione delle cartelle scollegate e scansione sicura su Windows, più avvio diretto opzionale da STORM GAMES WORLD tramite cache LRU temporanea. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM MEGA 1.4.4:** Ícones de plataforma no STORM GAMES WORLD para todos os 20 sistemas Sega, exclusão segura de jogos com confirmação e proteção para jogos na nuvem, suporte completo a MicroSD e USB OTG com preservação de pastas desconectadas e varredura segura no Windows, além de inicialização direta opcional pelo STORM GAMES WORLD via cache LRU temporário. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.4.4:** Ikon platform di STORM GAMES WORLD untuk 20 sistem Sega, penghapusan game aman dengan konfirmasi dan perlindungan entri cloud, dukungan penuh MicroSD dan USB OTG dengan pelestarian folder terputus serta pemindaian drive Windows yang aman, dan peluncuran langsung opsional dari STORM GAMES WORLD melalui cache LRU sementara. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.4.4:** STORM GAMES WORLD に全20機種のセガ専用プラットフォームアイコンを追加。確認ダイアログとクラウド保護付きの安全なゲーム削除、UUID未設定ドライブ対応と切断フォルダ保持を含む MicroSD / USB OTG 完全対応、さらに一時 LRU キャッシュ経由で STORM GAMES WORLD から直接起動できる設定を追加しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.4.4:** STORM GAMES WORLD에 20개 세가 플랫폼 아이콘을 추가하고, 확인 창과 클라우드 보호 기능이 포함된 안전한 게임 삭제, null-UUID 감지 및 분리된 폴더 보존을 포함한 MicroSD/USB OTG 완전 지원, 임시 LRU 캐시를 통한 STORM GAMES WORLD 바로 실행 옵션을 추가했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.4.4:** 为 STORM GAMES WORLD 全部 20 款世嘉平台添加专属图标；新增带确认弹窗与云端保护的安全删除游戏功能；完善 MicroSD 与 USB OTG 支持（兼容无 UUID 设备、动态刷新、保留离线文件夹及 Windows 根目录安全扫描）；新增 STORM GAMES WORLD 临时 LRU 缓存直启开关。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM MEGA 1.4.4:** STORM GAMES WORLD में सभी 20 सेगा प्लेटफ़ॉर्म के लिए विशेष आइकन जोड़े गए; पुष्टि संवाद और क्लाउड सुरक्षा के साथ सुरक्षित गेम हटाने की सुविधा; MicroSD और USB OTG का पूर्ण समर्थन (null-UUID, हॉट-प्लग रीफ़्रेश, ऑफ़लाइन फ़ोल्डर संरक्षण और सुरक्षित Windows स्कैन); तथा अस्थायी LRU कैश के माध्यम से STORM GAMES WORLD से सीधे लॉन्च करने का विकल्प जोड़ा गया। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

---

# STORM MEGA 1.4.3

## Русский (RU)
- **Мгновенная реакция переключателей и горячие клавиши геймпада:** исправлена динамическая синхронизация переключателей настройки кнопок меню паузы и всех параметров без переоткрытия окон, а также обеспечена корректная работа кнопки «Назад» и горячих клавиш на стиках и курках.
- **Полноэкранные диалоги и нулевое усечение текста:** редакторы оверлеев и безелов на Android переведены в полноэкранный режим с ровной строкой вкладок без обрезки, равной высотой кнопок и плавной прокруткой сетки без клиппинга сверху.
- **100% локализация значений настроек и стилей (Android и Windows):** переведены все 20 стилей кнопок, безелы (включая «Без безела»), 3D-корпусы, привязки правого стика, пресеты раскладок, регионы и режим YM2413, а из описаний встроенных безелов убраны сторонние упоминания.
- **Уникальные безелы по платформам и единый STORM CORE:** добавлена загрузка безелов для каждой из 20 платформ Sega с точным выравниванием выреза экрана на Android и Windows, а из настроек удалено меню ручного выбора ядра при сохранении благодарностей в разделе «О программе».

## English (EN)
- **Instant Reactive Toggles & Back/Stick Hotkeys:** fixed pause menu tile customizer switches and all settings dialogs to update UI state and live views immediately without reopening, alongside reliable Back button and analog stick/trigger hotkeys.
- **Full-Screen Overlay & Bezel Editors with Zero Truncation:** upgraded Android overlay and bezel dialogs to full-screen layouts with non-truncating tab rows, uniform-height option buttons, and unified grid scrolling without top clipping.
- **100% Localized Setting Values & Styles (Android & Windows):** localized all 20 button themes, bezel styles (including "None"), 3D console shells, right-stick mappings, layout presets, regions, and YM2413 options across all 12 languages, and scrubbed third-party bezel naming.
- **Per-Platform Sega Bezels & Unified STORM CORE:** wired per-platform bezel asset resolution across all 20 Sega systems with manifest-aligned screen cutouts on Android and Windows, and removed the manual core-selector row from Settings while preserving attributions in About -> Credits.

## Español (ES)
- **STORM MEGA 1.4.3:** Interruptores reactivos instantáneos en la personalización del menú de pausa y en todos los ajustes, además de navegación Atrás y atajos en sticks/gatillos; diálogos a pantalla completa para superposiciones y marcos sin recorte de texto, localización completa al 100% en Android y Windows, marcos por plataforma Sega y unificación en STORM CORE. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.4.3:** Interrupteurs réactifs instantanés dans la personnalisation du menu pause et tous les paramètres, ainsi que navigation Retour et raccourcis sur sticks/gâchettes; fenêtres plein écran sans troncature, traduction intégrale sur Android et Windows, bordures par plateforme Sega et unification STORM CORE. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.4.3:** Sofort reaktive Schalter bei der Anpassung des Pausenmenüs und allen Einstellungen sowie zuverlässige Zurück-Taste und Stick-/Trigger-Hotkeys; Vollbild-Dialoge ohne Textabschneidung, vollständige Lokalisierung unter Android und Windows, plattformspezifische Sega-Rahmen und einheitlicher STORM CORE. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.4.3:** Interruttori reattivi istantanei nella personalizzazione del menu di pausa e in tutte le impostazioni, più tasto Indietro e scorciatoie su stick/grilletti; finestre a schermo intero senza troncamenti, localizzazione completa su Android e Windows, cornici dedicate per piattaforma Sega e unificazione STORM CORE. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM MEGA 1.4.3:** Interruptores reativos instantâneos na personalização do menu de pausa e em todas as configurações, além de botão Voltar e atalhos em analógicos/gatilhos; diálogos em tela cheia sem corte de texto, localização completa no Android e Windows, molduras por plataforma Sega e núcleo unificado STORM CORE. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.4.3:** Sakelar reaktif instan pada penyesuaian menu jeda dan semua pengaturan, serta tombol Kembali dan pintasan stik/pemicu yang andal; dialog layar penuh tanpa pemotongan teks, lokalisasi penuh di Android dan Windows, bingkai khusus per platform Sega, dan inti terpadu STORM CORE. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.4.3:** ポーズメニューのボタン設定および全設定画面のスイッチを即時反映化し、戻るボタンとスティック/トリガーのホットキー操作を改善。オーバーレイ・ベゼルのフルスクリーン化、12言語完全ローカライズ、セガ20機種専用ベゼル、STORM CORE 統合にも対応しています。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.4.3:** 일시정지 메뉴 버튼 설정 및 모든 설정의 스위치가 창을 닫지 않고 즉시 반영되도록 수정하고 뒤로 버튼과 스틱/트리거 단축키 동작을 개선했습니다. 전체 화면 편집기, 12개 언어 완전 번역, 20개 세가 플랫폼 전용 베젤 및 STORM CORE 통합을 포함합니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.4.3:** 修复暂停菜单按钮自定义开关与全部设置项的即时响应同步问题，无需关闭重开即可生效，并完善返回键与摇杆/扳机快捷键；同时包含全屏编辑器、12 语言完整本地化、全 20 款世嘉平台独立边框及 STORM CORE 统一内核。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM MEGA 1.4.3:** पॉज़ मेनू बटन कस्टमाइज़र और सभी सेटिंग्स के स्विच को बिना विंडो बंद किए तुरंत सक्रिय होने के लिए ठीक किया गया, साथ ही बैक बटन और स्टिक/ट्रिगर हॉटकीज़ को बेहतर बनाया गया; इसमें फ़ुल-स्क्रीन संपादक, 12 भाषाओं का पूर्ण स्थानीयकरण, सभी 20 सेगा प्लेटफ़ॉर्म के लिए विशिष्ट बेज़ेल और एकीकृत STORM CORE शामिल हैं। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

---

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
- **STORM MEGA 1.3.0:** Animaciones unificadas de cruceta hundida, palanca arcade de 8 direcciones, panel desplegable de 2 filas para teclas rapidas con intercambio de cruceta y stick, correccion de Vulkan 1.0 en horizontal y mejoras de rendimiento y estabilidad. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.3.0:** Animations unifiees de croix directionnelle, levier arcade 8 directions, tiroir de raccourcis sur 2 lignes masque par defaut avec permutation croix/stick, correctif Vulkan 1.0 en mode paysage et optimisations de performances. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.3.0:** Einheitliche 3D-Steuerkreuz-Animationen, animierter 8-Wege-Arcade-Hebel, standardmaessig ausgeblendete 2-zeilige Hotkey-Leiste mit D-Pad/Stick-Tausch, Vulkan-1.0-Querformat-Fix sowie Leistungs- und Stabilitaetsverbesserungen. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.3.0:** Animazioni unificate del D-Pad, leva arcade a 8 direzioni, pannello tasti rapidi su 2 righe nascosto di default con scambio D-Pad/Stick, correzione Vulkan 1.0 in orizzontale e miglioramenti di prestazioni e stabilita. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM MEGA 1.3.0:** Animacoes unificadas do D-Pad, alavanca arcade de 8 direcoes, painel recolhivel de atalhos em 2 linhas com troca de posicao D-Pad/Stick, correcao do Vulkan 1.0 no modo paisagem e melhorias de desempenho e estabilidade. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.3.0:** Animasi D-Pad terpadu, tuas arkade 8 arah, panel tombol pintas 2 baris tersembunyi secara default dengan penukaran posisi D-Pad/Stick, perbaikan Vulkan 1.0 mode lanskap, serta peningkatan performa dan stabilitas. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.3.0:** 全エミュレータ共通の十字キー押し込みアニメーション、8方向アーケードレバー、標準非表示の2段ホットキーパネル(十字キー/スティック切替・位置入替対応)、横画面Vulkan 1.0修正、パフォーマンスと安定性の向上を実施しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.3.0:** 통합 십자키 눌림 애니메이션, 8방향 아케이드 레버, 기본 숨김 2줄 단축키 패널(십자키/스틱 전환 및 위치 교환 지원), 가로 화면 Vulkan 1.0 수정 및 성능/안정성 개선을 적용했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.3.0:** 统一十字键下沉按压动画与8方向街机摇杆，新增默认隐藏的双行快捷键抽屉(支持十字键与摇杆切换及位置互换)，修复横屏 Vulkan 1.0 回退问题并全面优化核心性能与稳定性。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM MEGA 1.3.0:** एकीकृत D-Pad एनिमेशन, 8-दिशा आर्केड लीवर, डिफॉल्ट रूप से छिपा हुआ 2-पंक्ति हॉटकी पैनल (D-Pad/स्टिक स्विच और स्थान अदला-बदली सहित), लैंडस्केप Vulkan 1.0 सुधार तथा प्रदर्शन और स्थिरता अनुकूलन शामिल हैं। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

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
- **STORM MEGA 1.2.0:** Soporte completo de Vulkan 1.0 y controlador `bmdhacks/malisx2` 0.7.0, personalizacion flexible de controles y superposiciones, ademas de mejoras de rendimiento y estabilidad de plataforma. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.2.0:** Prise en charge de Vulkan 1.0 et du pilote `bmdhacks/malisx2` 0.7.0, personnalisation avancee des commandes tactiles, ainsi que des optimisations de performances et correctifs de plateforme. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.2.0:** Volle Vulkan-1.0-Unterstuetzung und `bmdhacks/malisx2` 0.7.0 Treiberintegration, flexible Overlay- und Steuerungsanpassung sowie Plattform-Optimierungen und Fehlerbehebungen. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.2.0:** Supporto completo Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizzazione avanzata dei controlli e degli overlay, insieme a miglioramenti di prestazioni e stabilita. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM MEGA 1.2.0:** Suporte a Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizacao flexivel de controles e overlays, alem de otimizacoes de desempenho e correcoes de plataforma. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.2.0:** Dukungan penuh Vulkan 1.0 dan driver `bmdhacks/malisx2` 0.7.0, kustomisasi kontrol dan overlay yang fleksibel, serta optimasi performa dan perbaikan platform. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.2.0:** Vulkan 1.0対応および `bmdhacks/malisx2` 0.7.0 ドライバー統合、柔軟なオーバーレイ・操作カスタマイズ、プラットフォーム最適化と不具合修正を実施しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.2.0:** Vulkan 1.0 지원 및 `bmdhacks/malisx2` 0.7.0 드라이버 통합, 유연한 오버레이 및 컨트롤 사용자 지정, 플랫폼 성능 최적화와 오류 수정을 적용했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.2.0:** 完整支持 Vulkan 1.0 与 `bmdhacks/malisx2` 0.7.0 驱动，新增灵活的触控覆盖层与按键定制，并进行平台性能优化与问题修复。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM MEGA 1.2.0:** Vulkan 1.0 और `bmdhacks/malisx2` 0.7.0 ड्राइवर समर्थन, लचीला कंट्रोल व ओवरले कस्टमाइजेशन, तथा प्लेटफॉर्म प्रदर्शन अनुकूलन और बग सुधार शामिल किए गए हैं। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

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
- **STORM MEGA 1.1.1:** filtro «Todo» primero por defecto en STORM GAMES WORLD, indice de caratulas corregido con soporte de Sega Pico y arcade (`MAME` / `FBNeo`), copia automatica de BIOS 32X y arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), insignia compacta `RA` y etiquetas unificadas `STORM LCD` / `RetroArch Shaders`. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.1.1:** filtre «Tout» en premier par defaut dans STORM GAMES WORLD, index des jaquettes corrige avec prise en charge Sega Pico et arcade (`MAME` / `FBNeo`), extraction automatique des BIOS 32X et arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), badge compact `RA` et libelles unifies `STORM LCD` / `RetroArch Shaders`. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.1.1:** Filter „Alle“ standardmaessig zuerst in STORM GAMES WORLD, korrigierter Cover-Index inklusive Sega Pico und Arcade (`MAME` / `FBNeo`), automatisches Kopieren der 32X- und Arcade-BIOS-Dateien (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), kompaktes `RA`-Abzeichen und einheitliche `STORM LCD` / `RetroArch Shaders`-Bezeichnungen. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.1.1:** filtro «Tutti» per primo e predefinito in STORM GAMES WORLD, indice copertine corretto con supporto Sega Pico e arcade (`MAME` / `FBNeo`), copia automatica dei BIOS 32X e arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), badge compatto `RA` ed etichette unificate `STORM LCD` / `RetroArch Shaders`. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM MEGA 1.1.1:** filtro «Todos» primeiro por padrao no STORM GAMES WORLD, indice de capas corrigido com suporte a Sega Pico e arcade (`MAME` / `FBNeo`), copia automatica dos BIOS 32X e arcade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), selo compacto `RA` e rotulos unificados `STORM LCD` / `RetroArch Shaders`. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.1.1:** filter "Semua" di posisi pertama dan default di STORM GAMES WORLD, perbaikan indeks sampul termasuk Sega Pico dan arkade (`MAME` / `FBNeo`), salin otomatis BIOS 32X dan arkade (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`), lencana ringkas `RA`, serta label `STORM LCD` / `RetroArch Shaders` yang seragam. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.1.1:** STORM GAMES WORLDで「すべて」タブを先頭・デフォルト化、カバーインデックス参照修正とSega Pico・アーケード (`MAME` / `FBNeo`) 対応、32XおよびアーケードBIOS (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`) の自動展開・コピー、コンパクトな `RA` バッジと `STORM LCD` / `RetroArch Shaders` 表記の統一を行いました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.1.1:** STORM GAMES WORLD 기본 첫 번째 탭을 '전체'로 설정, Sega Pico 및 아케이드(`MAME` / `FBNeo`) 포함 커버 인덱스 수정 및 SGW 폴백 지원, 32X/아케이드 BIOS(`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`) 자동 복사, `RA` 컴팩트 배지 및 `STORM LCD` / `RetroArch Shaders` UI 통일을 적용했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.1.1:** STORM GAMES WORLD 默认首项显示「全部」标签，修复本地封面索引映射并新增 Sega Pico 与街机（`MAME` / `FBNeo`）封面及 SGW 回退加载，自动提取与复制 32X 及街机 BIOS（`32X_*_BIOS.BIN`、`megaplay.zip`、`megatech.zip`），统一精简 `RA` 徽章与 `STORM LCD` / `RetroArch Shaders` 标签。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM MEGA 1.1.1:** STORM GAMES WORLD में "सभी" टैब को पहला व डिफ़ॉल्ट बनाया गया, Sega Pico व आर्केड (`MAME` / `FBNeo`) सहित कवर इंडेक्स और SGW फ़ॉलबैक ठीक किया गया, 32X व आर्केड BIOS (`32X_*_BIOS.BIN`, `megaplay.zip`, `megatech.zip`) की स्वतः कॉपी जोड़ी गई, तथा `RA` बैज और `STORM LCD` / `RetroArch Shaders` लेबल एकरूप किए गए। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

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
- **STORM MEGA 1.1.0:** Video nitido sin desenfoque ni alteracion de color, altura completa en horizontal con proporcion original, biseles HD en vertical y horizontal, AMD FSR 3.1 (Super Quality 80%), bloqueo automatico de ajustes conflictivos, BIOS integrados, mejoras AVX2/NEON y multijugador Local, LAN, Internet y Local por Internet. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.1.0:** Image nette sans flou ni derive de couleur, hauteur 100% en paysage avec ratio original, bordures HD portrait/paysage, AMD FSR 3.1 (Super Quality 80%), verrouillage mutuel des options conflictuelles, BIOS integres, optimisations AVX2/NEON et multijoueur Local, LAN, Internet et Local sur Internet. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.1.0:** Gestochen scharfes Bild ohne Unschaerfe oder Farbverschiebung, volle Hoehe im Querformat bei Original-Seitenverhaeltnis, HD-Bezels im Hoch- und Querformat, AMD FSR 3.1 (Super Quality 80%), automatische Konfliktsperre, integrierte BIOS-Dateien, AVX2/NEON-Optimierungen und Mehrspieler (Lokal, LAN, Internet, Lokal ueber Internet). Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.1.0:** Video nitido pixel-perfetto senza alterazioni di colore, schermo a tutta altezza in orizzontale con proporzioni originali, cornici HD verticali e orizzontali, AMD FSR 3.1 (Super Quality 80%), blocco automatico delle impostazioni in conflitto, BIOS integrati, ottimizzazioni AVX2/NEON e multigiocatore Locale, LAN, Internet e Locale via Internet. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM MEGA 1.1.0:** Imagem nitida sem desfoque ou desvio de cor, altura total na horizontal mantendo proporcao original, molduras HD em retrato e paisagem, AMD FSR 3.1 (Super Quality 80%), bloqueio mutuo de opcoes conflitantes, BIOS embutidos, otimizacoes AVX2/NEON e multiplayer Local, LAN, Internet e Local pela Internet. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.1.0:** Tampilan tajam tanpa blur atau pergeseran warna, tinggi layar penuh di lanskap dengan rasio asli, bezel HD potret & lanskap, AMD FSR 3.1 (Super Quality 80%), penguncian otomatis pengaturan bentrok, BIOS terintegrasi, optimasi AVX2/NEON, serta multipemain Lokal, LAN, Internet, dan Lokal via Internet. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.1.0:** 滲み・色ずれゼロの鮮明映像、横向きフルハイト表示 (元アスペクト比維持)、縦横高精細スタジオベゼル、AMD FSR 3.1 (Super Quality 80%)、競合設定の相互ロック、BIOS内蔵、AVX2/NEON最適化、ローカル・LAN・インターネット・インターネット経由ローカルマルチプレイに対応しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.1.0:** 흐림 및 색상 왜곡 없는 선명한 화질, 원본 비율 유지 가로 전체 높이, 가로/세로 고해상도 베젤, AMD FSR 3.1 (Super Quality 80%), 충돌 설정 상호 잠금, BIOS 내장, AVX2/NEON 최적화, 로컬/LAN/인터넷/인터넷 경유 로컬 멀티플레이를 지원합니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM MEGA 1.1.0:** 清晰无模糊、无偏色画面输出，横屏全高保持原始比例，横竖屏高分辨率边框，AMD FSR 3.1（80% 超级质量），冲突设置自动互斥锁定，内置 BIOS，AVX2/NEON 性能优化，以及本地、局域网、互联网与互联网联机隧道多人模式。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM MEGA 1.1.0:** बिना धुंधलापन व रंग बदलाव के स्पष्ट वीडियो, मूल अनुपात में पूर्ण ऊंचाई लैंडस्केप, पोर्ट्रेट/लैंडस्केप HD बेज़ेल, AMD FSR 3.1 (Super Quality 80%), परस्पर विरोधी सेटिंग लॉक, एम्बेडेड BIOS, AVX2/NEON सुधार और लोकल, LAN, इंटरनेट व इंटरनेट-द्वारा-लोकल मल्टीप्लेयर। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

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
- **STORM MEGA 1.0.2:** Actualizacion de estabilidad, ocultacion suave de controles con gamepad y escalado de resolucion real. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.0.2:** Mise a jour de stabilite, masquage fluide de l'overlay avec manette et mise a l'echelle de resolution. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.0.2:** Stabilitaetsupdate mit sanftem Controller-Overlay-Fade und echter Aufloesungsskalierung. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.0.2:** Aggiornamento stabilita con dissolvenza fluida dell'overlay con gamepad e scaling reale della risoluzione. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT)
- **STORM MEGA 1.0.2:** Atualizacao de estabilidade com ocultacao suave do overlay com controle e escala de resolucao real.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.0.2:** Pembaruan stabilitas dengan transisi sembunyi kontrol halus saat gamepad terhubung dan skala resolusi penuh. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.0.2:** 映像描画の安定化、ゲームパッド接続時のオーバーレイ滑らかフェード、解像度スケーリング動作を改善しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.0.2:** 영상 갱신 안정화, 게임패드 연결 시 오버레이 부드러운 페이드 및 해상도 스케일링 동작을 개선했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH)
- **STORM MEGA 1.0.2:** 修复画面刷新与渲染问题，新增手柄连接平滑淡出并完善全平台分辨率缩放功能。

## हिन्दी (HI)
- **STORM MEGA 1.0.2:** वीडियो रेंडरिंग स्थिरता, गेमपैड कनेक्ट होने पर स्मूद ओवरले फेड और पूर्ण रिज़ॉल्यूशन स्केलिंग में सुधार। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।
# STORM MEGA 1.0.1

## Русский (RU)
- **Обложки STORM GAMES WORLD и полные названия платформ:** добавлены полные индексы Libretro для Mega Drive, Master System, Game Gear, Sega CD, 32X и SG-1000, обновлены фильтры до полных названий (Sega CD, Sega Master System, Sega Game Gear, Sega SG-1000, Sega Pico, Sega Nomad, Sega Mega-Tech).
- **Поворот экрана и размер кнопок:** исправлен вьюпорт Vulkan/GLES при смене ориентации и увеличены 6-кнопочный блок и крестовина под палец.

## English (EN)
- **STORM GAMES WORLD Covers & Full Platform Names:** bundled Libretro boxart indexes for all Sega platforms and standardized canonical filter labels (Sega CD, Sega Master System, Sega Game Gear, Sega SG-1000, Sega Pico, Sega Nomad, Sega Mega-Tech).
- **Rotation Viewport & Controls:** fixed Vulkan/GLES viewport sync on rotation and enlarged 6-button layout and landscape D-Pad.

## Español (ES)
- **STORM MEGA 1.0.1:** Actualizacion de rendimiento, portadas de STORM GAMES WORLD, rotacion de pantalla, botones comodos y nombres completos de plataformas. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM MEGA 1.0.1:** Mise a jour des performances, jaquettes STORM GAMES WORLD, rotation de l'ecran, boutons tactiles agrandis et noms complets des plateformes. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM MEGA 1.0.1:** Leistungsverbesserungen, STORM GAMES WORLD Cover, stabiler Bildschirm-Drehungs-Viewport, groessere Tasten und vollstaendige Plattformnamen. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM MEGA 1.0.1:** Miglioramenti delle prestazioni, copertine STORM GAMES WORLD, rotazione schermo stabile, tasti piu comodi e nomi completi delle piattaforme. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT)
- **STORM MEGA 1.0.1:** Melhorias de desempenho, capas STORM GAMES WORLD, rotacao de tela estavel, botoes maiores e nomes completos das plataformas.

## Bahasa Indonesia (ID)
- **STORM MEGA 1.0.1:** Pembaruan performa, sampul STORM GAMES WORLD, rotasi layar stabil, ukuran tombol nyaman, dan nama platform lengkap. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM MEGA 1.0.1:** パフォーマンス改善、STORM GAMES WORLDカバー表示修正、画面回転時のビューポート安定化、ボタンサイズ最適化、プラットフォーム正式名称統一。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM MEGA 1.0.1:** 성능 최적화, STORM GAMES WORLD 커버 표시 수정, 화면 회전 뷰포트 안정화, 버튼 크기 개선 및 정식 플랫폼 명칭 적용. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH)
- **STORM MEGA 1.0.1:** 性能优化、STORM GAMES WORLD封面加载修复、横竖屏旋转视口同步修复、触控按键尺寸优化以及完整平台名称统一。

## हिन्दी (HI)
- **STORM MEGA 1.0.1:** प्रदर्शन सुधार, STORM GAMES WORLD कवर लोडिंग, स्क्रीन रोटेशन व्यूपोर्ट फिक्स, बड़े टच बटन और पूर्ण प्लेटफ़ॉर्म नाम। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।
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
- **Lanzamiento inicial de STORM MEGA 1.0.0 para Android y Windows x64:** motor unificado STORM CORE compatible con las 12 plataformas Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`). Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.
- **120 carcasas 3D unicas:** 10 modelos por plataforma con controles tactiles sin superposiciones, soporte `.chd` (`libchdr` + `zstd`), RetroAchievements, trucos Game Genie / PAR y localizacion completa en 12 idiomas.

## Français (FR)
- **Sortie initiale de STORM MEGA 1.0.0 pour Android et Windows x64 :** moteur unifie STORM CORE prenant en charge les 12 systemes Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`). Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.
- **120 coques 3D uniques :** 10 modeles par console, controles tactiles adaptes sans chevauchement, decompression `.chd` (`libchdr` + `zstd`), RetroAchievements, codes Game Genie / PAR et traduction complete en 12 langues.

## Deutsch (DE)
- **Erste Veroeffentlichung von STORM MEGA 1.0.0 fuer Android und Windows x64:** vereinter STORM CORE fuer alle 12 Sega-Plattformen (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`). Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.
- **120 einzigartige 3D-Konsolen-Skins:** 10 Designs pro Plattform, ueberlappungsfreie Steuerung, `.chd`-Unterstuetzung (`libchdr` + `zstd`), RetroAchievements, Game Genie / PAR Cheats und 12 Sprachen.

## Italiano (IT)
- **Prima versione ufficiale di STORM MEGA 1.0.0 per Android e Windows x64:** motore unificato STORM CORE per tutte le 12 piattaforme Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`). Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.
- **120 skin console 3D uniche:** 10 modelli per sistema, overlay senza sovrapposizioni, supporto `.chd` (`libchdr` + `zstd`), RetroAchievements, trucchi Game Genie / PAR e traduzione in 12 lingue.

## Português (PT)
- **Lancamento inicial do STORM MEGA 1.0.0 para Android e Windows x64:** nucleo unificado STORM CORE com suporte completo as 12 plataformas Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`).
- **120 skins 3D exclusivas:** 10 modelos por plataforma, controles adaptativos sem sobreposicao, `.chd` (`libchdr` + `zstd`), RetroAchievements, codigos Game Genie / PAR e 12 idiomas.

## Bahasa Indonesia (ID)
- **Rilis perdana STORM MEGA 1.0.0 untuk Android dan Windows x64:** mesin terpadu STORM CORE yang mendukung 12 platform Sega (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`). Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.
- **120 Skin Konsol 3D Unik:** 10 desain per platform, tata letak tombol tanpa tumpang tindih, dukungan `.chd` (`libchdr` + `zstd`), RetroAchievements, cheat Game Genie / PAR, dan 12 bahasa.

## 日本語 (JA)
- **Android / Windows x64 版 STORM MEGA 1.0.0 初回リリース:** 統合ネイティブコア STORM CORE によりセガ全12機種（`Genesis` / `Mega Drive` / `Sega CD` / `32X` / `Master System` / `Mark III` / `Game Gear` / `SG-1000` / `SC-3000` / `Pico` / `Nomad` / `Sega Arcade`）に対応。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。
- **120種類の3Dコンソールシェル:** 各プラットフォーム10種類の実機デザイン＆オリジナルスタイル、重なりのない最適レイアウト、`.chd`（`libchdr` + `zstd`）対応、RetroAchievements、Game Genie / PAR チート、12言語完全対応を搭載。

## 한국어 (KO)
- **Android 및 Windows x64용 STORM MEGA 1.0.0 정식 출시:** 통합 STORM CORE 엔진으로 12개 세가 플랫폼(`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`)을 완벽 지원합니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.
- **120종 3D 콘솔 스킨:** 플랫폼별 10개 스킨, 겹침 없는 플랫폼별 터치 오버레이, `.chd` (`libchdr` + `zstd`) 지원, RetroAchievements, Game Genie / PAR 치트 및 12개 언어 현지화를 제공합니다.

## 简体中文 (ZH)
- **STORM MEGA 1.0.0 Android 与 Windows x64 正式发布:** 统一 STORM CORE 核心完整支持全部 12 大世嘉平台（`Genesis`、`Mega Drive`、`Sega CD`、`32X`、`Master System`、`Mark III`、`Game Gear`、`SG-1000`、`SC-3000`、`Pico`、`Nomad`、`Sega Arcade`）。
- **120款3D机身外观:** 每个平台标配10款独特外观，独立防遮挡按键布局，支持 `.chd`（`libchdr` + `zstd`）、RetroAchievements 成就、Game Genie / PAR 金手指与 12 种语言。

## हिन्दी (HI)
- **Android और Windows x64 के लिए STORM MEGA 1.0.0 का पहला रिलीज़:** एकीकृत STORM CORE इंजन सभी 12 सेगा सिस्टम (`Genesis`, `Mega Drive`, `Sega CD`, `32X`, `Master System`, `Mark III`, `Game Gear`, `SG-1000`, `SC-3000`, `Pico`, `Nomad`, `Sega Arcade`) का समर्थन करता है। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।
- **120 अनोखी 3D कंसोल स्किन:** प्रति प्लेटफॉर्म 10 डिज़ाइन, बिना ओवरलैप टच कंट्रोल, `.chd` (`libchdr` + `zstd`) समर्थन, RetroAchievements, Game Genie / PAR चीट्स और 12 भाषाएं शामिल हैं।
