#ifndef STORM_MEGA_CORE_H
#define STORM_MEGA_CORE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#if defined(_WIN32)
  #if defined(STORM_MEGA_STATIC)
    #define STORM_MEGA_API
  #elif defined(STORM_MEGA_EXPORTS)
    #define STORM_MEGA_API __declspec(dllexport)
  #else
    #define STORM_MEGA_API __declspec(dllimport)
  #endif
#else
  #define STORM_MEGA_API __attribute__((visibility("default")))
#endif

#define STORM_MEGA_VERSION_STRING "1.4.20"

/* Key bitmask (3-btn / 6-btn / SMS / GG / Pico / Arcade) */
enum {
    STORM_KEY_A         = 1u << 0,
    STORM_KEY_B         = 1u << 1,
    STORM_KEY_SELECT    = 1u << 2,
    STORM_KEY_MODE      = 1u << 2,
    STORM_KEY_START     = 1u << 3,
    STORM_KEY_RIGHT     = 1u << 4,
    STORM_KEY_LEFT      = 1u << 5,
    STORM_KEY_UP        = 1u << 6,
    STORM_KEY_DOWN      = 1u << 7,
    STORM_KEY_R         = 1u << 8,
    STORM_KEY_Z         = 1u << 8,
    STORM_KEY_L         = 1u << 9,
    STORM_KEY_X         = 1u << 9,
    STORM_KEY_C         = 1u << 10,
    STORM_KEY_Y         = 1u << 11,
    STORM_KEY_PAUSE     = 1u << 12,
    STORM_KEY_COIN      = 1u << 13,
    STORM_KEY_PICO_RED  = 1u << 14,
    STORM_KEY_PICO_PEN  = 1u << 15,
    STORM_KEY_PAGE_PREV = 1u << 16,
    STORM_KEY_PAGE_NEXT = 1u << 17,
};

/* Sega Platform identifiers */
enum {
    STORM_PLATFORM_NONE          = 0,
    STORM_PLATFORM_GENESIS       = 1,
    STORM_PLATFORM_MEGA_DRIVE    = 2,
    STORM_PLATFORM_SEGA_CD       = 3,
    STORM_PLATFORM_SEGA_32X      = 4,
    STORM_PLATFORM_MASTER_SYSTEM = 5,
    STORM_PLATFORM_MARK_III      = 6,
    STORM_PLATFORM_GAME_GEAR     = 7,
    STORM_PLATFORM_SG_1000       = 8,
    STORM_PLATFORM_SC_3000       = 9,
    STORM_PLATFORM_PICO          = 10,
    STORM_PLATFORM_NOMAD         = 11,
    STORM_PLATFORM_SEGA_ARCADE   = 12,
    STORM_PLATFORM_MEGA_CD       = 13,
    STORM_PLATFORM_SG_1000_II    = 14,
    STORM_PLATFORM_BEENA         = 15,
    STORM_PLATFORM_TERADRIVE     = 16,
    STORM_PLATFORM_SYSTEM_E      = 17,
    STORM_PLATFORM_SYSTEM_C      = 18,
    STORM_PLATFORM_SYSTEM_C2     = 19,
    STORM_PLATFORM_MEGA_TECH     = 20,
    STORM_PLATFORM_MEGA_PLAY     = 21,
};

/* Unified core routing */
enum {
    STORM_CORE_AUTO      = 0,
    STORM_CORE_UNIFIED   = 0,
    STORM_CORE_GENPLUSGX = 1,
    STORM_CORE_PICODRIVE = 2,
};

/* Region override */
enum {
    STORM_REGION_AUTO = 0,
    STORM_REGION_USA  = 1,
    STORM_REGION_JPN  = 2,
    STORM_REGION_EUR  = 3,
};

/* Pixel output formats for storm_mega_copy_frame */
enum {
    STORM_PIXEL_FORMAT_RGBA8888 = 0,
    STORM_PIXEL_FORMAT_BGRA8888 = 1,
};

/* Color correction modes */
enum {
    STORM_COLOR_CORRECTION_DISABLED        = 0,
    STORM_COLOR_CORRECTION_CORRECT_CURVES  = 1,
    STORM_COLOR_CORRECTION_MODERN_BALANCED = 2,
    STORM_COLOR_CORRECTION_MODERN_BOOST    = 3,
    STORM_COLOR_CORRECTION_REDUCE_CONTRAST = 4,
    STORM_COLOR_CORRECTION_LOW_CONTRAST    = 5,
    STORM_COLOR_CORRECTION_MODERN_ACCURATE = 6,
    STORM_COLOR_CORRECTION_CRT_NTSC        = 7,
};

/* Video filter modes */
enum {
    STORM_VIDEO_FILTER_NEAREST        = 0,
    STORM_VIDEO_FILTER_BILINEAR       = 1,
    STORM_VIDEO_FILTER_LCD_GRID       = 2,
    STORM_VIDEO_FILTER_RGB_SUBPIXEL   = 3,
    STORM_VIDEO_FILTER_XBRZ_LITE      = 4,
    STORM_VIDEO_FILTER_CRT_SCANLINES  = 5,
    STORM_VIDEO_FILTER_SHARP_BILINEAR = 6,
    STORM_VIDEO_FILTER_FSR1           = 7,
    STORM_VIDEO_FILTER_FSR3           = 8,
};

/* FSR quality modes */
enum {
    STORM_FSR_QUALITY_QUALITY           = 0,
    STORM_FSR_QUALITY_BALANCED          = 1,
    STORM_FSR_QUALITY_PERFORMANCE       = 2,
    STORM_FSR_QUALITY_ULTRA_PERFORMANCE = 3,
};

/* Audio high-pass filter modes */
enum {
    STORM_AUDIO_HIGHPASS_OFF       = 0,
    STORM_AUDIO_HIGHPASS_ACCURATE  = 1,
    STORM_AUDIO_HIGHPASS_REMOVE_DC = 2,
};

/* Audio interpolation modes */
enum {
    STORM_AUDIO_INTERP_NEAREST = 0,
    STORM_AUDIO_INTERP_LINEAR  = 1,
    STORM_AUDIO_INTERP_HERMITE = 2,
};

/* Cartridge & console hardware capability flags */
enum {
    STORM_HW_6BTN     = 1u << 0,
    STORM_HW_SRAM     = 1u << 1,
    STORM_HW_EEPROM   = 1u << 2,
    STORM_HW_YM2413   = 1u << 3,
    STORM_HW_CD       = 1u << 4,
    STORM_HW_32X      = 1u << 5,
    STORM_HW_SVP      = 1u << 6,
    STORM_HW_PICO_PEN = 1u << 7,
    STORM_HW_KEYBOARD = 1u << 8,
    STORM_HW_LIGHTGUN = 1u << 9,
    STORM_HW_MOUSE    = 1u << 10,
};

/* Memory regions for storm_mega_read_memory */
enum {
    STORM_MEM_CART_ROM    = 0,
    STORM_MEM_CART_RAM    = 1, /* SRAM / CD BRAM */
    STORM_MEM_WRAM        = 2, /* 68K 64KB RAM / Z80 8KB RAM */
    STORM_MEM_CD_PRG_RAM  = 3, /* Sega CD 512KB PRG-RAM */
    STORM_MEM_CD_WORD_RAM = 4, /* Sega CD 256KB Word-RAM */
    STORM_MEM_32X_SDRAM   = 5, /* Sega 32X 256KB SH2 SDRAM */
    STORM_MEM_VRAM        = 6, /* VDP VRAM */
    STORM_MEM_CRAM        = 7, /* VDP CRAM */
    STORM_MEM_SYSTEM_BUS  = 8,
};

/* Resolution upscale algorithms (1x..4x internal upscaling) */
enum {
    STORM_UPSCALE_NONE      = 0,
    STORM_UPSCALE_XBRZ      = 1,
    STORM_UPSCALE_SCALE_EPX = 2,
    STORM_UPSCALE_MMPX      = 3,
    STORM_UPSCALE_LCD_HD    = 4,
    STORM_UPSCALE_CRT_HD    = 5,
};

/* RAM Cheat Finder comparison operators */
enum {
    STORM_SEARCH_EQ        = 0,
    STORM_SEARCH_NEQ       = 1,
    STORM_SEARCH_GT        = 2,
    STORM_SEARCH_LT        = 3,
    STORM_SEARCH_CHANGED   = 4,
    STORM_SEARCH_UNCHANGED = 5,
    STORM_SEARCH_INCREASED = 6,
    STORM_SEARCH_DECREASED = 7,
};

#define STORM_CORE_BRAND_NAME     "STORM CORE"
#define STORM_COMPILER_BRAND_NAME "STORM COMPILER"

/* Device Optimization Profiles */
enum {
    STORM_OPT_LITE          = 0,
    STORM_OPT_BALANCED      = 1,
    STORM_OPT_PERFORMANCE   = 2,
    STORM_OPT_HIGH_ACCURACY = 3,
};

/* STORM COMPILER execution modes (5 profiles) */
enum {
    STORM_COMPILER_OFF           = 0,
    STORM_COMPILER_COMPATIBILITY = 0, /* Compatibility (Safe) */
    STORM_COMPILER_BALANCED      = 1, /* Balanced */
    STORM_COMPILER_PERFORMANCE   = 2, /* Performance (Turbo + SH2/dynarec routing) */
    STORM_COMPILER_MAXIMUM       = 3,
    STORM_COMPILER_ULTRA         = 3, /* Ultra */
    STORM_COMPILER_AUTO          = 4, /* Auto (Adaptive) */
};

/* Controller peripheral types for storm_mega_set_peripheral_port */
enum {
    STORM_PERIPHERAL_AUTO        = 0,
    STORM_PERIPHERAL_3BTN        = 1,
    STORM_PERIPHERAL_6BTN        = 2,
    STORM_PERIPHERAL_LIGHT_PHASER = 3,
    STORM_PERIPHERAL_MENACER     = 4,
    STORM_PERIPHERAL_JUSTIFIER   = 5,
    STORM_PERIPHERAL_MOUSE       = 6,
    STORM_PERIPHERAL_TEAM_PLAYER = 7,
};

typedef struct StormMegaContext StormMegaContext;

typedef struct StormMegaRomInfo {
    int      platform;
    char     title[64];
    char     game_code[16];
    char     maker[8];
    char     region[16];
    uint32_t crc32;
    char     md5[33];
    uint32_t rom_size;
    uint32_t hw_flags;
    char     active_core[16];
} StormMegaRomInfo;

typedef struct StormMegaAudioConfig {
    int   highpass_mode;
    int   interp_mode;
    float channel_volumes[6]; /* YM2612, PSG, YM2413, PCM, PWM, CDDA */
    float master_volume;
    int   dynamic_rate_control;
    float drc_max_skew;
    int   target_sample_rate; /* default 48000 */
} StormMegaAudioConfig;

typedef struct StormMegaConfig {
    int      preferred_core;          /* STORM_CORE_AUTO / GENPLUSGX / PICODRIVE */
    int      region_override;         /* STORM_REGION_AUTO / USA / JPN / EUR */
    int      six_button_pad;          /* 0 = 3-button, 1 = 6-button */
    int      ym2413_fm_mode;          /* 0 = Off, 1 = On, 2 = Auto */
    int      overclock_pct;           /* 100..400 */
    int      remove_sprite_limit;     /* 0 or 1 */
    int      color_correction_mode;   /* 0..7 */
    int      lcd_ghosting;            /* 0..100 */
    int      video_filter;            /* 0..8 */
    int      audio_highpass_mode;     /* 0..2 */
    int      audio_interp_mode;       /* 0..2 */
    float    channel_volumes[6];      /* YM2612, PSG, YM2413, PCM, PWM, CDDA */
    float    master_volume;           /* 0.0..2.0 */
    int      run_ahead_frames;        /* 0..2 */
    int      rewind_enabled;          /* 0 or 1 */
    int      rewind_buffer_mb;        /* e.g. 16 */
    int      rewind_interval;         /* frames between snapshots (default 1) */
    char     bios_dir[512];           /* System directory containing bios_CD_U/E/J.bin, bios_E/U/J.sms, 32X_*_BIOS.BIN, etc. */
    int      skip_bios_intro;
    int      dynamic_rate_control;
    float    drc_max_skew;
    int      port_peripherals[2];     /* STORM_PERIPHERAL_* for Port 1 and Port 2 */
} StormMegaConfig;

/* Lifecycle */
STORM_MEGA_API const char* storm_mega_version(void);
STORM_MEGA_API StormMegaContext* storm_mega_create(void);
STORM_MEGA_API void storm_mega_destroy(StormMegaContext* ctx);
STORM_MEGA_API void storm_mega_reset(StormMegaContext* ctx);

/* Configuration */
STORM_MEGA_API void storm_mega_get_default_config(StormMegaConfig* out_cfg);
STORM_MEGA_API int  storm_mega_set_config(StormMegaContext* ctx, const StormMegaConfig* cfg);
STORM_MEGA_API int  storm_mega_set_audio_config(StormMegaContext* ctx, const StormMegaAudioConfig* cfg);

/* ROM / Disc loading & inspection */
STORM_MEGA_API int  storm_mega_load_rom_file(StormMegaContext* ctx, const char* rom_path);
STORM_MEGA_API int  storm_mega_load_rom_buffer(StormMegaContext* ctx, const void* data, size_t size, const char* virtual_name);
STORM_MEGA_API void storm_mega_unload_rom(StormMegaContext* ctx);
STORM_MEGA_API int  storm_mega_inspect_rom_file(const char* rom_path, StormMegaRomInfo* out_info);
STORM_MEGA_API int  storm_mega_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormMegaRomInfo* out_info);
STORM_MEGA_API int  storm_mega_get_rom_info(const StormMegaContext* ctx, StormMegaRomInfo* out_info);
STORM_MEGA_API int  storm_mega_detect_platform(const uint8_t* data, size_t size, const char* name_hint);

/* IPS/UPS/BPS soft patching */
STORM_MEGA_API int  storm_mega_apply_patch_file(StormMegaContext* ctx, const char* patch_path);
STORM_MEGA_API int  storm_mega_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                  const void* patch_data, size_t patch_size,
                                                  uint8_t** out_patched, size_t* out_size);
STORM_MEGA_API void storm_mega_free_buffer(void* ptr);

/* Execution, Input, Peripherals & Live Core Options */
STORM_MEGA_API void storm_mega_set_keys(StormMegaContext* ctx, uint32_t mask);
STORM_MEGA_API void storm_mega_set_player_keys(StormMegaContext* ctx, int player_idx, uint32_t mask);
STORM_MEGA_API void storm_mega_set_peripheral_port(StormMegaContext* ctx, int port, int peripheral_type);
STORM_MEGA_API void storm_mega_set_pico_pen(StormMegaContext* ctx, float norm_x, float norm_y, int pressed, int on_pad);
STORM_MEGA_API void storm_mega_pico_turn_page(StormMegaContext* ctx, int delta);
STORM_MEGA_API void storm_mega_set_keyboard_key(StormMegaContext* ctx, int scancode, int pressed);
STORM_MEGA_API void storm_mega_set_video_options(StormMegaContext* ctx, int blargg_ntsc, int interlaced_mode, int lcd_filter, int lock_on_mode);
STORM_MEGA_API void storm_mega_set_audio_options(StormMegaContext* ctx, int ym2612_core, int ym2413_core, int lowpass_pct,
                                                 int fm_preamp_pct, int psg_preamp_pct, int cdda_vol_pct, int pcm_vol_pct);
STORM_MEGA_API int  storm_mega_get_color_correction_mode(const StormMegaContext* ctx);
STORM_MEGA_API int  storm_mega_run_frame(StormMegaContext* ctx);
STORM_MEGA_API void storm_mega_set_fast_forward(StormMegaContext* ctx, float mult);

/* Sega CD / Mega-CD Disc Tray & Swap */
STORM_MEGA_API int  storm_mega_cd_set_tray(StormMegaContext* ctx, int ejected);
STORM_MEGA_API int  storm_mega_cd_swap_disc(StormMegaContext* ctx, const char* disc_path);
STORM_MEGA_API int  storm_mega_cd_get_disc_info(const StormMegaContext* ctx, int* out_ejected, int* out_index, int* out_total);

/* Video */
STORM_MEGA_API int  storm_mega_get_video_info(const StormMegaContext* ctx, int* out_w, int* out_h, float* out_fps);
STORM_MEGA_API int  storm_mega_copy_frame(StormMegaContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_MEGA_API int  storm_mega_get_raw_frame_rgba(const StormMegaContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h);

/* Audio */
STORM_MEGA_API int  storm_mega_read_audio(StormMegaContext* ctx, int16_t* dst_interleaved, int max_frames);
STORM_MEGA_API void storm_mega_set_audio_buffer_level(StormMegaContext* ctx, float fill_ratio);
STORM_MEGA_API void storm_mega_set_rewind_active(StormMegaContext* ctx, int active);
STORM_MEGA_API void storm_mega_set_audio_latency_ms(StormMegaContext* ctx, int latency_ms);
STORM_MEGA_API void storm_mega_set_audio_stereo_panorama(StormMegaContext* ctx, int level_0_to_12);
STORM_MEGA_API void storm_mega_flush_rewind_audio(StormMegaContext* ctx);

/* Savestates & SRAM/BRAM */
STORM_MEGA_API int  storm_mega_save_state_file(StormMegaContext* ctx, const char* path);
STORM_MEGA_API int  storm_mega_load_state_file(StormMegaContext* ctx, const char* path);
STORM_MEGA_API int  storm_mega_save_state_buffer(StormMegaContext* ctx, void* dst, size_t capacity, size_t* out_size);
STORM_MEGA_API int  storm_mega_load_state_buffer(StormMegaContext* ctx, const void* src, size_t size);
STORM_MEGA_API int  storm_mega_save_sram_file(StormMegaContext* ctx, const char* path);
STORM_MEGA_API int  storm_mega_load_sram_file(StormMegaContext* ctx, const char* path);
STORM_MEGA_API int  storm_mega_is_sram_dirty(const StormMegaContext* ctx);

/* Rewind */
STORM_MEGA_API int  storm_mega_rewind_step(StormMegaContext* ctx);
STORM_MEGA_API int  storm_mega_rewind_available_frames(const StormMegaContext* ctx);

/* Cheats (Game Genie / Pro Action Replay / Action Replay / Raw) */
STORM_MEGA_API void storm_mega_cheats_clear(StormMegaContext* ctx);
STORM_MEGA_API int  storm_mega_cheat_add(StormMegaContext* ctx, const char* name, const char* code, int enabled);

/* Memory & RetroAchievements */
STORM_MEGA_API size_t storm_mega_read_memory(const StormMegaContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len);
STORM_MEGA_API int    storm_mega_write_memory(StormMegaContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len);
STORM_MEGA_API int    storm_mega_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33);
STORM_MEGA_API int    storm_mega_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33);
STORM_MEGA_API int    storm_mega_get_loaded_ra_hash(const StormMegaContext* ctx, char* out_hash_33);

/* Resolution Upscaling & Performance */
STORM_MEGA_API void storm_mega_set_upscale(StormMegaContext* ctx, int scale_1_to_4, int upscale_mode);
STORM_MEGA_API int  storm_mega_get_upscaled_size(const StormMegaContext* ctx, int* out_w, int* out_h);
STORM_MEGA_API int  storm_mega_copy_upscaled_frame(StormMegaContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h);
STORM_MEGA_API void storm_mega_set_performance(StormMegaContext* ctx, int cpu_overclock_pct, int frame_skip);

/* RAM Cheat Finder */
STORM_MEGA_API int  storm_mega_mem_search_reset(StormMegaContext* ctx, int region, int value_size_bytes);
STORM_MEGA_API int  storm_mega_mem_search_filter(StormMegaContext* ctx, int cmp_op, uint32_t target_value);
STORM_MEGA_API int  storm_mega_mem_search_get_results(const StormMegaContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count);

/* Device Optimization, STORM COMPILER Telemetry & Multiplayer */
typedef struct StormMegaCompilerStats {
    int      enabled;
    int      mode;
    int      idle_opt_active;
    int      simd_enabled;
    uint64_t fastmem_hits;
    uint64_t fastmem_misses;
    uint64_t simd_frames_processed;
    uint64_t simd_rewind_blocks_scanned;
    uint64_t zero_copy_frames;
    double   avg_frame_time_us;
    char     compiler_name[32];
    char     core_name[32];
    char     simd_backend[32];
    uint64_t drc_blocks_compiled;
    uint64_t drc_blocks_executed;
    int      drc_fallback_interp;
} StormMegaCompilerStats;

STORM_MEGA_API void storm_mega_set_optimization_profile(StormMegaContext* ctx, int profile);
STORM_MEGA_API void storm_mega_set_compiler_config(StormMegaContext* ctx, int enabled, int mode);
STORM_MEGA_API int  storm_mega_get_compiler_stats(const StormMegaContext* ctx, StormMegaCompilerStats* out_stats);
STORM_MEGA_API int  storm_mega_resolve_compiler_mode(int mode);

/* RetroAchievements Hardcore Gatekeeper & Live Runtime */
#define STORM_ERR_HARDCORE_BLOCKED (-10)

enum {
    STORM_RA_EVENT_NONE             = 0,
    STORM_RA_EVENT_ACH_TRIGGERED    = 1,
    STORM_RA_EVENT_ACH_PRIMED       = 2,
    STORM_RA_EVENT_ACH_UNPRIMED     = 3,
    STORM_RA_EVENT_ACH_MEASURED     = 4,
    STORM_RA_EVENT_LBOARD_STARTED   = 5,
    STORM_RA_EVENT_LBOARD_UPDATED   = 6,
    STORM_RA_EVENT_LBOARD_CANCELED  = 7,
    STORM_RA_EVENT_LBOARD_TRIGGERED = 8,
    STORM_RA_EVENT_ACH_RESET        = 9,
};

typedef struct StormMegaRaEvent {
    int      type;
    uint32_t id;
    int32_t  value;
    int32_t  target;
    char     formatted[64];
} StormMegaRaEvent;

STORM_MEGA_API int  storm_mega_set_hardcore_mode(StormMegaContext* ctx, int enabled);
STORM_MEGA_API int  storm_mega_get_hardcore_mode(const StormMegaContext* ctx);

STORM_MEGA_API void storm_mega_ra_reset(StormMegaContext* ctx);
STORM_MEGA_API void storm_mega_ra_clear_all(StormMegaContext* ctx);
STORM_MEGA_API int  storm_mega_ra_activate_achievement(StormMegaContext* ctx, uint32_t id, const char* memaddr);
STORM_MEGA_API void storm_mega_ra_deactivate_achievement(StormMegaContext* ctx, uint32_t id);
STORM_MEGA_API int  storm_mega_ra_activate_leaderboard(StormMegaContext* ctx, uint32_t id, const char* memaddr, const char* format);
STORM_MEGA_API void storm_mega_ra_deactivate_leaderboard(StormMegaContext* ctx, uint32_t id);
STORM_MEGA_API int  storm_mega_ra_activate_rich_presence(StormMegaContext* ctx, const char* script);
STORM_MEGA_API int  storm_mega_ra_poll_event(StormMegaContext* ctx, StormMegaRaEvent* out_event);
STORM_MEGA_API int  storm_mega_ra_get_rich_presence(StormMegaContext* ctx, char* out_buf, int buf_size);
STORM_MEGA_API int  storm_mega_ra_get_achievement_measured(const StormMegaContext* ctx, uint32_t id, uint32_t* out_val, uint32_t* out_target);
STORM_MEGA_API int  storm_mega_ra_get_achievement_state(const StormMegaContext* ctx, uint32_t id);

STORM_MEGA_API int  storm_mega_ra_serialize_progress(const StormMegaContext* ctx, uint8_t* dst, int capacity);
STORM_MEGA_API int  storm_mega_ra_deserialize_progress(StormMegaContext* ctx, const uint8_t* src, int size);

STORM_MEGA_API int  storm_mega_ra_build_login_request(const char* username, const char* password, const char* api_token,
                                                      char* out_url, int url_cap, char* out_post, int post_cap);
STORM_MEGA_API int  storm_mega_ra_build_start_session_request(const char* username, const char* api_token, uint32_t game_id,
                                                              const char* game_hash, int hardcore,
                                                              char* out_url, int url_cap, char* out_post, int post_cap);
STORM_MEGA_API int  storm_mega_ra_build_award_request(const char* username, const char* api_token, uint32_t achievement_id,
                                                      int hardcore, const char* game_hash,
                                                      char* out_url, int url_cap, char* out_post, int post_cap);
STORM_MEGA_API int  storm_mega_ra_build_lboard_request(const char* username, const char* api_token, uint32_t lboard_id,
                                                       int32_t score, const char* game_hash,
                                                       char* out_url, int url_cap, char* out_post, int post_cap);
STORM_MEGA_API int  storm_mega_ra_build_ping_request(const char* username, const char* api_token, uint32_t game_id,
                                                     const char* rich_presence, const char* game_hash, int hardcore,
                                                     char* out_url, int url_cap, char* out_post, int post_cap);


/* Step B2 Unified Netplay (Local / LAN / Internet / Local-over-Internet) & SIMD */
enum {
    STORM_NETPLAY_MODE_NONE             = 0,
    STORM_NETPLAY_MODE_LOCAL            = 1,
    STORM_NETPLAY_MODE_LAN_HOST         = 2,
    STORM_NETPLAY_MODE_LAN_CLIENT       = 3,
    STORM_NETPLAY_MODE_INTERNET_HOST    = 4,
    STORM_NETPLAY_MODE_INTERNET_CLIENT  = 5,
    STORM_NETPLAY_MODE_LOCAL_NET_HOST   = 6,
    STORM_NETPLAY_MODE_LOCAL_NET_CLIENT = 7,
};

typedef struct StormNetplayStatus {
    int32_t  mode;
    int32_t  active;
    int32_t  connected;
    int32_t  player_slot;
    int32_t  player_count;
    int32_t  ping_ms;
    uint64_t tx_packets;
    uint64_t rx_packets;
    char     room_code[64];
    char     status_text[64];
} StormNetplayStatus;

typedef struct StormNetplayLanRoom {
    char     host_ip[64];
    uint16_t port;
    char     room_name[64];
    char     emulator[32];
    char     game_title[128];
    int32_t  player_count;
} StormNetplayLanRoom;

typedef int (*StormNetplayRelaySendCallback)(const char* room_code,
                                             uint32_t frame,
                                             uint16_t channel,
                                             uint8_t player_slot,
                                             uint8_t flags,
                                             const uint8_t* payload,
                                             uint16_t payload_len,
                                             void* user_data);

STORM_MEGA_API int  storm_mega_netplay_start_local(StormMegaContext* ctx, const char* game_title);
STORM_MEGA_API int  storm_mega_netplay_start_lan_host(StormMegaContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port);
STORM_MEGA_API int  storm_mega_netplay_start_lan_client(StormMegaContext* ctx, const char* host_ip, uint16_t tcp_port);
STORM_MEGA_API int  storm_mega_netplay_start_internet(StormMegaContext* ctx, int mode, const char* room_code, int player_slot,
                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data);
STORM_MEGA_API int  storm_mega_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms);
STORM_MEGA_API int  storm_mega_netplay_push_relay_packet(StormMegaContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len);
STORM_MEGA_API int  storm_mega_netplay_get_status(const StormMegaContext* ctx, StormNetplayStatus* out_status);
STORM_MEGA_API void storm_mega_netplay_stop(StormMegaContext* ctx);
STORM_MEGA_API int  storm_mega_netplay_send_input(StormMegaContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask);
STORM_MEGA_API int  storm_mega_netplay_poll_input(StormMegaContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask);
STORM_MEGA_API int  storm_mega_netplay_send_state_sync(StormMegaContext* ctx, uint32_t frame);
STORM_MEGA_API int  storm_mega_netplay_poll_state_sync(StormMegaContext* ctx, uint32_t* out_frame);
STORM_MEGA_API int  storm_mega_netplay_set_relay_info(StormMegaContext* ctx, int player_count, int ping_ms);
STORM_MEGA_API int  storm_mega_netplay_poll_outbound(StormMegaContext* ctx, uint32_t* out_frame, uint16_t* out_channel,
                                                    uint8_t* out_player_slot, uint8_t* out_flags,
                                                    uint8_t* out_payload, uint16_t max_payload_len, uint16_t* out_payload_len);

STORM_MEGA_API const char* storm_mega_b2_detect_simd(int* out_hw_simd);
STORM_MEGA_API void storm_mega_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd);
STORM_MEGA_API void storm_mega_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd);

#ifdef __cplusplus
}
#endif

#endif /* STORM_MEGA_CORE_H */
