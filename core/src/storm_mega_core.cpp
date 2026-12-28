#include "storm_mega_core.h"
#include "storm_internal.hpp"
#include "storm_archive_arcade.hpp"
#include "storm_gpgx_bridge.h"
#include "storm_pico_bridge.h"

extern "C" {
#include "libretro.h"
#include "rc_consoles.h"
#include "rc_hash.h"
#include "zlib.h"
}

#include <algorithm>
#include <array>
#include <atomic>
#include <cctype>
#include <chrono>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <deque>
#include <mutex>
#include <string>
#include <vector>

// Prefixed libretro entrypoints from genplusgx_core & picodrive_core
extern "C" {
void gpgx_retro_set_environment(retro_environment_t);
void gpgx_retro_set_video_refresh(retro_video_refresh_t);
void gpgx_retro_set_audio_sample(retro_audio_sample_t);
void gpgx_retro_set_audio_sample_batch(retro_audio_sample_batch_t);
void gpgx_retro_set_input_poll(retro_input_poll_t);
void gpgx_retro_set_input_state(retro_input_state_t);
void gpgx_retro_init(void);
void gpgx_retro_deinit(void);
unsigned gpgx_retro_api_version(void);
void gpgx_retro_get_system_info(struct retro_system_info* info);
void gpgx_retro_get_system_av_info(struct retro_system_av_info* info);
void gpgx_retro_set_controller_port_device(unsigned port, unsigned device);
void gpgx_retro_reset(void);
void gpgx_retro_run(void);
size_t gpgx_retro_serialize_size(void);
bool gpgx_retro_serialize(void* data, size_t size);
bool gpgx_retro_unserialize(const void* data, size_t size);
void gpgx_retro_cheat_reset(void);
void gpgx_retro_cheat_set(unsigned index, bool enabled, const char* code);
bool gpgx_retro_load_game(const struct retro_game_info* game);
void gpgx_retro_unload_game(void);
unsigned gpgx_retro_get_region(void);
void* gpgx_retro_get_memory_data(unsigned id);
size_t gpgx_retro_get_memory_size(unsigned id);

void pico_retro_set_environment(retro_environment_t);
void pico_retro_set_video_refresh(retro_video_refresh_t);
void pico_retro_set_audio_sample(retro_audio_sample_t);
void pico_retro_set_audio_sample_batch(retro_audio_sample_batch_t);
void pico_retro_set_input_poll(retro_input_poll_t);
void pico_retro_set_input_state(retro_input_state_t);
void pico_retro_init(void);
void pico_retro_deinit(void);
unsigned pico_retro_api_version(void);
void pico_retro_get_system_info(struct retro_system_info* info);
void pico_retro_get_system_av_info(struct retro_system_av_info* info);
void pico_retro_set_controller_port_device(unsigned port, unsigned device);
void pico_retro_reset(void);
void pico_retro_run(void);
size_t pico_retro_serialize_size(void);
bool pico_retro_serialize(void* data, size_t size);
bool pico_retro_unserialize(const void* data, size_t size);
void pico_retro_cheat_reset(void);
void pico_retro_cheat_set(unsigned index, bool enabled, const char* code);
bool pico_retro_load_game(const struct retro_game_info* game);
void pico_retro_unload_game(void);
unsigned pico_retro_get_region(void);
void* pico_retro_get_memory_data(unsigned id);
size_t pico_retro_get_memory_size(unsigned id);

void dbp_retro_set_environment(retro_environment_t);
void dbp_retro_set_video_refresh(retro_video_refresh_t);
void dbp_retro_set_audio_sample(retro_audio_sample_t);
void dbp_retro_set_audio_sample_batch(retro_audio_sample_batch_t);
void dbp_retro_set_input_poll(retro_input_poll_t);
void dbp_retro_set_input_state(retro_input_state_t);
void dbp_retro_init(void);
void dbp_retro_deinit(void);
unsigned dbp_retro_api_version(void);
void dbp_retro_get_system_info(struct retro_system_info* info);
void dbp_retro_get_system_av_info(struct retro_system_av_info* info);
void dbp_retro_set_controller_port_device(unsigned port, unsigned device);
void dbp_retro_reset(void);
void dbp_retro_run(void);
size_t dbp_retro_serialize_size(void);
bool dbp_retro_serialize(void* data, size_t size);
bool dbp_retro_unserialize(const void* data, size_t size);
void dbp_retro_cheat_reset(void);
void dbp_retro_cheat_set(unsigned index, bool enabled, const char* code);
bool dbp_retro_load_game(const struct retro_game_info* game);
void dbp_retro_unload_game(void);
unsigned dbp_retro_get_region(void);
void* dbp_retro_get_memory_data(unsigned id);
size_t dbp_retro_get_memory_size(unsigned id);
}

static constexpr int STORM_CORE_TERADRIVE_X86 = 3;

namespace {

static std::mutex g_backend_mu;
static thread_local StormMegaContext* tls_lr_ctx = nullptr;

struct ActiveLrGuard {
    StormMegaContext* prev;
    explicit ActiveLrGuard(StormMegaContext* ctx) : prev(tls_lr_ctx) { tls_lr_ctx = ctx; }
    ~ActiveLrGuard() { tls_lr_ctx = prev; }
};

struct CheatEntry {
    std::string name;
    std::string raw_code;
    std::vector<storm::NormalizedCheatLine> lines;
    bool enabled = true;
};

struct RawFrameSlot {
    std::vector<uint32_t> pixels;
    int w = 0;
    int h = 0;
};

static bool contains_ascii_ci(const uint8_t* data, size_t size, size_t offset, const char* needle) {
    size_t nlen = std::strlen(needle);
    if (!data || offset + nlen > size) return false;
    for (size_t i = 0; i < nlen; ++i) {
        if (std::toupper(static_cast<unsigned char>(data[offset + i])) !=
            std::toupper(static_cast<unsigned char>(needle[i]))) {
            return false;
        }
    }
    return true;
}

static int find_tmr_sega_offset(const uint8_t* data, size_t size) {
    static const size_t offsets[3] = { 0x7FF0, 0x3FF0, 0x1FF0 };
    for (size_t off : offsets) {
        if (off + 16 <= size && std::memcmp(data + off, "TMR SEGA", 8) == 0) {
            return static_cast<int>(off);
        }
    }
    return -1;
}

// Translate libretro RETROK_* / ASCII scancodes to PicoDrive SC-3000 PEVB_KBD_* values
static int translate_retrok_to_pevb(int scancode) {
    if (scancode >= 'A' && scancode <= 'Z') {
        scancode = scancode - 'A' + 'a';
    }
    switch (scancode) {
        case RETROK_1: return 0x16;
        case RETROK_2: return 0x1e;
        case RETROK_3: return 0x26;
        case RETROK_4: return 0x25;
        case RETROK_5: return 0x2e;
        case RETROK_6: return 0x36;
        case RETROK_7: return 0x3d;
        case RETROK_8: return 0x3e;
        case RETROK_9: return 0x46;
        case RETROK_0: return 0x45;
        case RETROK_MINUS: return 0x4e;
        case RETROK_CARET:
        case RETROK_EQUALS: return 0x55;
        case RETROK_BACKSLASH: return 0x6a; // YEN
        case RETROK_ESCAPE: return 0x76;    // BREAK

        case RETROK_q: return 0x15;
        case RETROK_w: return 0x1d;
        case RETROK_e: return 0x24;
        case RETROK_r: return 0x2d;
        case RETROK_t: return 0x2c;
        case RETROK_y: return 0x35;
        case RETROK_u: return 0x3c;
        case RETROK_i: return 0x43;
        case RETROK_o: return 0x44;
        case RETROK_p: return 0x4d;
        case RETROK_AT:
        case RETROK_BACKQUOTE: return 0x54;
        case RETROK_LEFTBRACKET: return 0x5b;

        case RETROK_a: return 0x1c;
        case RETROK_s: return 0x1b;
        case RETROK_d: return 0x23;
        case RETROK_f: return 0x2b;
        case RETROK_g: return 0x34;
        case RETROK_h: return 0x33;
        case RETROK_j: return 0x3b;
        case RETROK_k: return 0x42;
        case RETROK_l: return 0x4b;
        case RETROK_SEMICOLON: return 0x4c;
        case RETROK_COLON:
        case RETROK_QUOTE: return 0x52;
        case RETROK_RIGHTBRACKET: return 0x5d;
        case RETROK_RETURN:
        case RETROK_KP_ENTER: return 0x5a;
        case RETROK_UP: return 0x75;

        case RETROK_z: return 0x1a;
        case RETROK_x: return 0x22;
        case RETROK_c: return 0x21;
        case RETROK_v: return 0x2a;
        case RETROK_b: return 0x32;
        case RETROK_n: return 0x31;
        case RETROK_m: return 0x3a;
        case RETROK_COMMA: return 0x41;
        case RETROK_PERIOD: return 0x49;
        case RETROK_SLASH: return 0x4a;
        case RETROK_DOWN: return 0x72;
        case RETROK_LEFT: return 0x6b;
        case RETROK_RIGHT: return 0x74;

        case RETROK_SPACE: return 0x29;
        case RETROK_HOME: return 0x64;       // CLR/HOME
        case RETROK_BACKSPACE:
        case RETROK_DELETE: return 0x66;     // INS/DEL
        case RETROK_INSERT: return 0x66;

        // SC-3000 modifiers: pico/sms.c maps CAPSLOCK(0x58)->CTL, FUNC(0x11)->FN, SOUND(0x67)->GRAPH, LSHIFT(0x12)/RSHIFT(0x59)->SFT
        case RETROK_LSHIFT: return 0x12;
        case RETROK_RSHIFT: return 0x59;
        case RETROK_LCTRL:
        case RETROK_RCTRL:
        case RETROK_CAPSLOCK: return 0x58;   // CTL
        case RETROK_LALT:
        case RETROK_RALT:
        case RETROK_F1: return 0x11;         // FUNC
        case RETROK_TAB:
        case RETROK_F2: return 0x67;         // GRAPH
        case RETROK_F3: return 0x13;         // ENG/DIER'S (KANA)
        default: return -1;
    }
}

static int detect_platform_from_buffer(const uint8_t* data, size_t size, const char* name_hint) {
    std::string ext = storm::to_lower_ext(name_hint);
    std::string lower_hint = name_hint ? name_hint : "";
    for (char& c : lower_hint) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));

    if (lower_hint.find("sega nomad") != std::string::npos ||
        lower_hint.find("/nomad") != std::string::npos ||
        lower_hint.find("\\nomad") != std::string::npos) {
        return STORM_PLATFORM_NOMAD;
    }
    if (lower_hint.find("teradrive") != std::string::npos ||
        lower_hint.find("tera drive") != std::string::npos ||
        lower_hint.find("tera-drive") != std::string::npos) {
        return STORM_PLATFORM_TERADRIVE;
    }
    if (lower_hint.find("mega play") != std::string::npos ||
        lower_hint.find("megaplay") != std::string::npos ||
        lower_hint.find("mega-play") != std::string::npos ||
        lower_hint.find("mega_play") != std::string::npos) {
        return STORM_PLATFORM_MEGA_PLAY;
    }
    if (lower_hint.find("mega-tech") != std::string::npos ||
        lower_hint.find("megatech") != std::string::npos ||
        lower_hint.find("mega tech") != std::string::npos ||
        lower_hint.find("mega_tech") != std::string::npos) {
        return STORM_PLATFORM_MEGA_TECH;
    }
    if (lower_hint.find("system c2") != std::string::npos ||
        lower_hint.find("system-c2") != std::string::npos ||
        lower_hint.find("system_c2") != std::string::npos ||
        lower_hint.find("system c-2") != std::string::npos) {
        return STORM_PLATFORM_SYSTEM_C2;
    }
    if (lower_hint.find("system c") != std::string::npos ||
        lower_hint.find("system-c") != std::string::npos ||
        lower_hint.find("system_c") != std::string::npos) {
        return STORM_PLATFORM_SYSTEM_C;
    }
    if (lower_hint.find("system e") != std::string::npos ||
        lower_hint.find("system-e") != std::string::npos ||
        lower_hint.find("system_e") != std::string::npos) {
        return STORM_PLATFORM_SYSTEM_E;
    }
    if (lower_hint.find("sega arcade") != std::string::npos) {
        return STORM_PLATFORM_MEGA_TECH;
    }
    if (lower_hint.find("beena") != std::string::npos) {
        return STORM_PLATFORM_BEENA;
    }
    if (lower_hint.find("sega pico") != std::string::npos ||
        lower_hint.find("/pico") != std::string::npos ||
        lower_hint.find("\\pico") != std::string::npos) {
        return STORM_PLATFORM_PICO;
    }
    if (lower_hint.find("sg-1000 ii") != std::string::npos ||
        lower_hint.find("sg1000 ii") != std::string::npos ||
        lower_hint.find("sg-1000_ii") != std::string::npos ||
        lower_hint.find("sg1000_ii") != std::string::npos ||
        lower_hint.find("sg-1000 2") != std::string::npos) {
        return STORM_PLATFORM_SG_1000_II;
    }
    if (lower_hint.find("sg-1000") != std::string::npos ||
        lower_hint.find("sg1000") != std::string::npos) {
        return STORM_PLATFORM_SG_1000;
    }
    if (lower_hint.find("sc-3000") != std::string::npos ||
        lower_hint.find("sc3000") != std::string::npos) {
        return STORM_PLATFORM_SC_3000;
    }
    if (lower_hint.find("mega-cd") != std::string::npos ||
        lower_hint.find("mega_cd") != std::string::npos ||
        lower_hint.find("mega cd") != std::string::npos ||
        lower_hint.find("megacd") != std::string::npos) {
        return STORM_PLATFORM_MEGA_CD;
    }
    if (lower_hint.find("sega cd") != std::string::npos ||
        lower_hint.find("sega-cd") != std::string::npos ||
        lower_hint.find("sega_cd") != std::string::npos ||
        lower_hint.find("segacd") != std::string::npos) {
        return STORM_PLATFORM_SEGA_CD;
    }
    if (lower_hint.find("mark iii") != std::string::npos ||
        lower_hint.find("mark_iii") != std::string::npos ||
        lower_hint.find("mark-iii") != std::string::npos) {
        return STORM_PLATFORM_MARK_III;
    }
    if (lower_hint.find("master system") != std::string::npos ||
        lower_hint.find("master_system") != std::string::npos ||
        lower_hint.find("master-system") != std::string::npos) {
        return STORM_PLATFORM_MASTER_SYSTEM;
    }

    // Known MAME arcade stem prefixes (strip double extensions like hangonjr.zip.sms -> hangonjr)
    std::string stem = storm::extract_stem_part(lower_hint);
    while (stem.size() > 4 &&
           (stem.compare(stem.size() - 4, 4, ".zip") == 0 ||
            stem.compare(stem.size() - 3, 3, ".7z") == 0)) {
        stem = storm::extract_stem_part(stem);
    }
    if (stem.rfind("mp_", 0) == 0) return STORM_PLATFORM_MEGA_PLAY;
    if (stem.rfind("mt_", 0) == 0) return STORM_PLATFORM_MEGA_TECH;
    if (stem == "astrofl" || stem == "hangonjr" || stem == "tetrisse" ||
        stem == "transfmr" || stem == "ridleofp" || stem == "fantzn2" ||
        stem == "opaopa" || stem == "slapshtr") {
        return STORM_PLATFORM_SYSTEM_E;
    }
    if (stem == "bloxeed" || stem == "bloxeedc" || stem == "bloxeedu" ||
        stem == "columns" || stem == "columnsu" || stem == "columnsj" ||
        stem == "columns2" || stem == "borench" || stem == "tfrceac") {
        return STORM_PLATFORM_SYSTEM_C;
    }
    if (stem == "tantr" || stem == "tantrkor" || stem == "twinkle" ||
        stem == "puyo" || stem == "puyoj" || stem == "puyopuy2" ||
        stem == "potopoto" || stem == "stkclmns" || stem == "stkclmnj" ||
        stem == "ichir" || stem == "ichirj" || stem == "ichirk" ||
        stem == "ribbit" || stem == "twinsqua" || stem == "zunkyou") {
        return STORM_PLATFORM_SYSTEM_C2;
    }

    if (ext == ".32x") return STORM_PLATFORM_SEGA_32X;
    if (ext == ".chd" || ext == ".cue" || ext == ".iso" || ext == ".m3u") return STORM_PLATFORM_SEGA_CD;
    if (ext == ".bna") return STORM_PLATFORM_BEENA;
    if (ext == ".pico") return STORM_PLATFORM_PICO;
    if (ext == ".gg") return STORM_PLATFORM_GAME_GEAR;
    if (ext == ".sg") return STORM_PLATFORM_SG_1000;
    if (ext == ".sc") return STORM_PLATFORM_SC_3000;
    if (ext == ".sms") return STORM_PLATFORM_MASTER_SYSTEM;
    if (ext == ".ima" || ext == ".img") return STORM_PLATFORM_TERADRIVE;

    // Hardware signature checks for Beena ARM7 & TeraDrive DOS floppy
    if (storm::is_beena_arm7_rom(data, size)) return STORM_PLATFORM_BEENA;
    if (storm::is_teradrive_dos_floppy(data, size)) return STORM_PLATFORM_TERADRIVE;

    // Header-based detection for .md, .gen, .smd, .bin, etc.
    if (data && size >= 0x200) {
        if (contains_ascii_ci(data, size, 0x100, "SEGA 32X")) return STORM_PLATFORM_SEGA_32X;
        if (contains_ascii_ci(data, size, 0x100, "SEGA BEENA")) return STORM_PLATFORM_BEENA;
        if (contains_ascii_ci(data, size, 0x100, "SEGA PICO")) return STORM_PLATFORM_PICO;
        if (contains_ascii_ci(data, size, 0x000, "SEGADISCSYSTEM") ||
            contains_ascii_ci(data, size, 0x010, "SEGADISCSYSTEM")) {
            return STORM_PLATFORM_SEGA_CD;
        }
        if (contains_ascii_ci(data, size, 0x100, "SEGA MEGA DRIVE") ||
            contains_ascii_ci(data, size, 0x100, "SEGA GENESIS") ||
            contains_ascii_ci(data, size, 0x100, "SEGA")) {
            if (lower_hint.find("sega genesis") != std::string::npos) return STORM_PLATFORM_GENESIS;
            if (lower_hint.find("sega mega drive") != std::string::npos) return STORM_PLATFORM_MEGA_DRIVE;
            if (ext == ".gen") return STORM_PLATFORM_GENESIS;
            if (ext == ".md" || ext == ".smd") {
                bool has_u = false, has_je = false;
                for (size_t i = 0x1F0; i < 0x1F4 && i < size; ++i) {
                    char c = static_cast<char>(std::toupper(data[i]));
                    if (c == 'U' || c == '4') has_u = true;
                    if (c == 'J' || c == 'E' || c == '1' || c == '8') has_je = true;
                }
                if (has_u && !has_je) return STORM_PLATFORM_GENESIS;
                return STORM_PLATFORM_MEGA_DRIVE;
            }
            return (ext == ".gen") ? STORM_PLATFORM_GENESIS : STORM_PLATFORM_MEGA_DRIVE;
        }
        int tmr = find_tmr_sega_offset(data, size);
        if (tmr >= 0) {
            uint8_t rc = (data[tmr + 15] >> 4) & 0x0F;
            if (rc == 5 || rc == 6 || rc == 7) return STORM_PLATFORM_GAME_GEAR;
            return STORM_PLATFORM_MASTER_SYSTEM;
        }
    }

    if (ext == ".gen") return STORM_PLATFORM_GENESIS;
    if (ext == ".md" || ext == ".smd" || ext == ".bin") return STORM_PLATFORM_MEGA_DRIVE;
    if (ext == ".zip" || ext == ".7z" || ext == ".rom") return STORM_PLATFORM_MEGA_TECH;
    return STORM_PLATFORM_NONE;
}

static void compute_md5_hex(const uint8_t* data, size_t size, char out_hex[33]) {
    if (!data || size == 0) {
        std::memset(out_hex, '0', 32);
        out_hex[32] = '\0';
        return;
    }
    if (rc_hash_generate_from_buffer(out_hex, RC_CONSOLE_MEGA_DRIVE, data, size) != 0) {
        return;
    }
    uint64_t h1 = 14695981039346656037ULL, h2 = 1099511628211ULL;
    for (size_t i = 0; i < size; ++i) {
        h1 ^= data[i]; h1 *= 1099511628211ULL;
        h2 ^= static_cast<uint64_t>(data[i]) + i; h2 *= 14695981039346656037ULL;
    }
    std::snprintf(out_hex, 33, "%016llx%016llx",
                  static_cast<unsigned long long>(h1), static_cast<unsigned long long>(h2));
}

static std::string clean_header_str(const uint8_t* p, size_t len) {
    std::string s;
    s.reserve(len);
    for (size_t i = 0; i < len; ++i) {
        char c = static_cast<char>(p[i]);
        if (c >= 0x20 && c < 0x7F) s.push_back(c);
        else s.push_back(' ');
    }
    while (!s.empty() && s.back() == ' ') s.pop_back();
    size_t a = 0;
    while (a < s.size() && s[a] == ' ') ++a;
    return s.substr(a);
}

static bool has_standard_sega_md_header(const uint8_t* data, size_t size) {
    if (!data || size < 0x200) return false;
    return contains_ascii_ci(data, size, 0x100, "SEGA") ||
           contains_ascii_ci(data, size, 0x000, "SEGADISCSYSTEM") ||
           contains_ascii_ci(data, size, 0x010, "SEGADISCSYSTEM");
}

static void fill_rom_info_from_buffer(const uint8_t* data, size_t size, const char* name_hint,
                                        const char* core_name, StormMegaRomInfo* out) {
    std::memset(out, 0, sizeof(*out));
    int plat = detect_platform_from_buffer(data, size, name_hint);
    out->platform = plat;
    out->rom_size = static_cast<uint32_t>(size);
    if (data && size > 0) {
        out->crc32 = storm::calc_crc32(data, size);
        compute_md5_hex(data, size, out->md5);
    }
    if (core_name) {
        std::snprintf(out->active_core, sizeof(out->active_core), "%s", core_name);
    }

    const bool is_md_family =
        (plat == STORM_PLATFORM_GENESIS || plat == STORM_PLATFORM_MEGA_DRIVE ||
         plat == STORM_PLATFORM_SEGA_32X || plat == STORM_PLATFORM_PICO ||
         plat == STORM_PLATFORM_BEENA || plat == STORM_PLATFORM_NOMAD ||
         plat == STORM_PLATFORM_TERADRIVE || plat == STORM_PLATFORM_SEGA_CD ||
         plat == STORM_PLATFORM_MEGA_CD || plat == STORM_PLATFORM_SYSTEM_C ||
         plat == STORM_PLATFORM_SYSTEM_C2 || plat == STORM_PLATFORM_MEGA_TECH ||
         plat == STORM_PLATFORM_MEGA_PLAY);

    if (data && size >= 0x200 && is_md_family && has_standard_sega_md_header(data, size) &&
        !storm::is_beena_arm7_rom(data, size) && !storm::is_teradrive_dos_floppy(data, size)) {
        size_t hdr_base = 0x100;
        if (contains_ascii_ci(data, size, 0x010, "SEGADISCSYSTEM") && size >= 0x210) {
            hdr_base = 0x110;
        }
        if (hdr_base + 0x100 <= size) {
            std::string title = clean_header_str(data + hdr_base + 0x20, 48);
            if (title.empty()) title = clean_header_str(data + hdr_base + 0x50, 48);
            std::snprintf(out->title, sizeof(out->title), "%s", title.c_str());

            std::string code = clean_header_str(data + hdr_base + 0x80, 14);
            std::snprintf(out->game_code, sizeof(out->game_code), "%s", code.c_str());

            std::string maker = clean_header_str(data + hdr_base + 0x10, 6);
            std::snprintf(out->maker, sizeof(out->maker), "%s", maker.c_str());

            std::string reg = clean_header_str(data + hdr_base + 0xF0, 3);
            if (reg.find('U') != std::string::npos) std::snprintf(out->region, sizeof(out->region), "USA");
            else if (reg.find('J') != std::string::npos) std::snprintf(out->region, sizeof(out->region), "JPN");
            else if (reg.find('E') != std::string::npos) std::snprintf(out->region, sizeof(out->region), "EUR");
            else std::snprintf(out->region, sizeof(out->region), "WW");

            for (size_t i = hdr_base + 0x90; i < hdr_base + 0xA0 && i < size; ++i) {
                if (data[i] == '6') out->hw_flags |= STORM_HW_6BTN;
                if (data[i] == 'M') out->hw_flags |= STORM_HW_MOUSE;
                if (data[i] == 'G') out->hw_flags |= STORM_HW_LIGHTGUN;
            }
            if (size >= hdr_base + 0xB2 && data[hdr_base + 0xB0] == 'R' && data[hdr_base + 0xB1] == 'A') {
                out->hw_flags |= STORM_HW_SRAM;
            }
            if (contains_ascii_ci(data, size, hdr_base, "SVP") ||
                (code.find("MK-1229") != std::string::npos)) {
                out->hw_flags |= STORM_HW_SVP;
            }
        }
    } else if (plat == STORM_PLATFORM_BEENA) {
        std::snprintf(out->maker, sizeof(out->maker), "SEGA");
        std::snprintf(out->region, sizeof(out->region), "JPN");
        out->hw_flags |= STORM_HW_PICO_PEN;
    } else if (plat == STORM_PLATFORM_TERADRIVE) {
        std::snprintf(out->maker, sizeof(out->maker), "SEGA");
        std::snprintf(out->region, sizeof(out->region), "JPN");
    } else if (plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD) {
        std::snprintf(out->region, sizeof(out->region), "WW");
        out->hw_flags |= STORM_HW_CD | STORM_HW_6BTN;
    } else if (plat == STORM_PLATFORM_SYSTEM_C || plat == STORM_PLATFORM_SYSTEM_C2 ||
               plat == STORM_PLATFORM_MEGA_PLAY || plat == STORM_PLATFORM_MEGA_TECH) {
        std::snprintf(out->maker, sizeof(out->maker), "SEGA");
        std::snprintf(out->region, sizeof(out->region), "ARC");
    } else {
        int tmr = (data && size > 0) ? find_tmr_sega_offset(data, size) : -1;
        if (tmr >= 0 && static_cast<size_t>(tmr) + 16 <= size) {
            uint8_t rc = (data[tmr + 15] >> 4) & 0x0F;
            if (rc == 3 || rc == 5) std::snprintf(out->region, sizeof(out->region), "JPN");
            else if (rc == 4 || rc == 6) std::snprintf(out->region, sizeof(out->region), "USA");
            else std::snprintf(out->region, sizeof(out->region), "EUR");
        } else {
            std::snprintf(out->region, sizeof(out->region), "WW");
        }
    }

    if (out->title[0] == '\0' && name_hint && name_hint[0]) {
        std::string stem = storm::extract_stem_part(name_hint);
        std::snprintf(out->title, sizeof(out->title), "%s", stem.c_str());
    }

    if (plat == STORM_PLATFORM_SEGA_32X) out->hw_flags |= STORM_HW_32X | STORM_HW_6BTN;
    if (plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD) out->hw_flags |= STORM_HW_CD;
    if (plat == STORM_PLATFORM_PICO || plat == STORM_PLATFORM_BEENA) out->hw_flags |= STORM_HW_PICO_PEN;
    if (plat == STORM_PLATFORM_SC_3000 || plat == STORM_PLATFORM_TERADRIVE) out->hw_flags |= STORM_HW_KEYBOARD;
    if (plat == STORM_PLATFORM_MARK_III || plat == STORM_PLATFORM_SYSTEM_C2) out->hw_flags |= STORM_HW_YM2413;
}

static int platform_to_rc_console(int platform) {
    switch (platform) {
        case STORM_PLATFORM_SEGA_CD:
        case STORM_PLATFORM_MEGA_CD:       return RC_CONSOLE_SEGA_CD;
        case STORM_PLATFORM_SEGA_32X:      return RC_CONSOLE_SEGA_32X;
        case STORM_PLATFORM_MASTER_SYSTEM:
        case STORM_PLATFORM_MARK_III:
        case STORM_PLATFORM_SYSTEM_E:      return RC_CONSOLE_MASTER_SYSTEM;
        case STORM_PLATFORM_GAME_GEAR:     return RC_CONSOLE_GAME_GEAR;
        case STORM_PLATFORM_SG_1000:
        case STORM_PLATFORM_SG_1000_II:
        case STORM_PLATFORM_SC_3000:       return RC_CONSOLE_SG1000;
        case STORM_PLATFORM_PICO:
        case STORM_PLATFORM_BEENA:         return RC_CONSOLE_PICO;
        case STORM_PLATFORM_GENESIS:
        case STORM_PLATFORM_MEGA_DRIVE:
        case STORM_PLATFORM_NOMAD:
        case STORM_PLATFORM_TERADRIVE:
        case STORM_PLATFORM_SYSTEM_C:
        case STORM_PLATFORM_SYSTEM_C2:
        case STORM_PLATFORM_MEGA_TECH:
        case STORM_PLATFORM_MEGA_PLAY:
        case STORM_PLATFORM_SEGA_ARCADE:
        default:                           return RC_CONSOLE_MEGA_DRIVE;
    }
}

static bool is_8bit_sega_platform(int plat) {
    return plat == STORM_PLATFORM_MASTER_SYSTEM ||
           plat == STORM_PLATFORM_MARK_III ||
           plat == STORM_PLATFORM_GAME_GEAR ||
           plat == STORM_PLATFORM_SG_1000 ||
           plat == STORM_PLATFORM_SG_1000_II ||
           plat == STORM_PLATFORM_SC_3000 ||
           plat == STORM_PLATFORM_SYSTEM_E;
}

} // namespace

struct StormMegaContext {
    mutable std::recursive_mutex core_mu;

    StormMegaConfig cfg{};
    StormMegaAudioConfig cached_audio_cfg{};
    StormMegaRomInfo rom_info{};

    // Extended live core video/audio options (MEGA-023, 024, 032, 043, 069)
    std::atomic<bool> core_vars_dirty{false};
    int blargg_ntsc = 0;       // 0=off, 1=mono, 2=composite, 3=svideo, 4=rgb
    int interlaced_mode = 0;   // 0=single field, 1=double field
    int lcd_filter = 0;        // 0=off, 1=on
    int lock_on_mode = 0;      // 0=off, 1=game genie, 2=action replay, 3=sonic & knuckles
    int ym2612_core = 0;       // 0=mame ym2612, 1=mame ym3438, 2=nuked ym2612, 3=nuked ym3438
    int ym2413_core = 0;       // 0=mame, 1=nuked
    int lowpass_pct = 0;       // 0=disabled, 1..90=low-pass range
    int fm_preamp_pct = 100;
    int psg_preamp_pct = 150;
    int cdda_vol_pct = 100;
    int pcm_vol_pct = 100;
    // Cached strings returned via RETRO_ENVIRONMENT_GET_VARIABLE (stable storage)
    std::string var_lowpass_str{"60"};
    std::string var_fm_preamp_str{"100"};
    std::string var_psg_preamp_str{"150"};
    std::string var_cdda_vol_str{"100"};
    std::string var_pcm_vol_str{"100"};
    std::string var_pico_overclock_str{"disabled"};

    std::vector<uint8_t> rom_data;
    std::vector<uint8_t> rom_aux_data;
    std::vector<uint8_t> raw_archive_data;
    std::string teradrive_media_path;
    struct retro_keyboard_callback dbp_keyboard_cb{};
    std::string rom_path;
    std::string rom_virtual_name;
    std::string system_dir;
    std::string save_dir;

    std::atomic<bool> rom_loaded{false};
    bool is_disc_file = false;
    bool is_non_68k_stub_rom = false; // Beena ARM7 / TeraDrive x86 floppy safe frame mode
    int active_backend = STORM_CORE_GENPLUSGX;

    // Libretro extended game info storage (must outlive retro_load_game)
    struct retro_game_info_ext game_info_ext{};
    std::string ext_full_path;
    std::string ext_dir;
    std::string ext_name;
    std::string ext_ext;

    // Lock-free triple-buffered RGBA video frame ring (eliminates raw_fb_rgba UAF, MEGA-027)
    storm::StormTripleBuffer<RawFrameSlot> fb_ring{};
    std::atomic<bool> has_published_frame{false};
    bool publish_video = true;
    int lr_pixel_format = RETRO_PIXEL_FORMAT_RGB565;
    std::atomic<int> fb_w{320};
    std::atomic<int> fb_h{224};
    std::atomic<float> video_fps{59.9227f};
    double audio_src_rate = 48000.0;
    bool collect_audio = true;

    // Libretro memory maps & multi-disc control (MEGA-070)
    std::vector<struct retro_memory_descriptor> mem_descs;
    struct retro_disk_control_callback disk_cb{};
    struct retro_disk_control_ext_callback disk_ext_cb{};
    bool has_disk_cb = false;
    bool has_disk_ext_cb = false;
    bool disc_ejected = false;
    unsigned disc_index = 0;
    unsigned disc_total = 1;
    std::vector<std::string> disc_paths;

    // Input state (4 players for Team Player + Pico pen + SC-3000 full multi-key matrix)
    std::atomic<uint32_t> player_keys[4]{{0}, {0}, {0}, {0}};
    std::atomic<float> fast_forward{1.0f};
    float pico_norm_x = 0.5f;
    float pico_norm_y = 0.5f;
    int pico_pen_x = 160;
    int pico_pen_y = 112;
    bool pico_pen_pressed = false;
    bool pico_on_pad = false;
    int pico_page = 0;
    uint32_t prev_pico_keys = 0;
    std::array<bool, RETROK_LAST> sc3k_keys{};

    // Subsystems
    storm::VideoPostProcessor video_pp;
    storm::AudioDsp audio_dsp;
    storm::RewindRingBuffer rewind;
    storm::MemSearchSession mem_search;
    std::vector<CheatEntry> cheats;
    std::vector<uint8_t> runahead_state;
    std::vector<uint8_t> scratch_state;
    std::vector<uint8_t> last_sram;
    bool sram_dirty = false;
    int upscale_scale = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    std::vector<uint32_t> pp_rgba_buf;
    std::vector<uint32_t> upscaled_rgba_buf;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int frame_skip_counter = 0;
    int optimization_profile = STORM_OPT_BALANCED;
    storm::StormCompiler compiler;
    uint32_t compiler_perf_sample_ctr = 0;
    bool hardcore_mode = false;
    storm::StormRaState* ra_state = nullptr;

    // Step B2 Netplay + channel demux & chunked state sync assembly (MEGA-060, 061)
    storm::StormNetplayTransport netplay{};
    std::mutex net_demux_mu;
    std::deque<storm::StormMpPacket> net_input_q;
    struct StateSyncAssembly {
        uint32_t frame = 0;
        uint16_t total_chunks = 0;
        uint16_t received_chunks = 0;
        std::vector<std::vector<uint8_t>> chunks;
    };
    StateSyncAssembly state_sync_rx{};
    std::deque<std::pair<uint32_t, std::vector<uint8_t>>> ready_state_syncs;
};

namespace {

static std::string resolve_save_path(const StormMegaContext* ctx, const char* path) {
    if (!path || !path[0]) return {};
    std::string p(path);
    bool has_sep = (p.find('/') != std::string::npos || p.find('\\') != std::string::npos);
    if (!has_sep && ctx && !ctx->save_dir.empty() && ctx->save_dir != ".") {
        return ctx->save_dir + "/" + p;
    }
    return p;
}

static const char* map_gpgx_system_hw(const StormMegaContext* ctx) {
    if (!ctx) return "auto";
    switch (ctx->rom_info.platform) {
        case STORM_PLATFORM_SG_1000:       return "sg-1000";
        case STORM_PLATFORM_SG_1000_II:    return "sg-1000 II";
        case STORM_PLATFORM_SC_3000:       return "sg-1000 II + ram ext.";
        case STORM_PLATFORM_MARK_III:      return "mark-III";
        case STORM_PLATFORM_MASTER_SYSTEM:
        case STORM_PLATFORM_SYSTEM_E:      return "master system II";
        case STORM_PLATFORM_GAME_GEAR:     return "game gear";
        case STORM_PLATFORM_GENESIS:
        case STORM_PLATFORM_MEGA_DRIVE:
        case STORM_PLATFORM_NOMAD:
        case STORM_PLATFORM_TERADRIVE:
        case STORM_PLATFORM_SYSTEM_C:
        case STORM_PLATFORM_SYSTEM_C2:
        case STORM_PLATFORM_MEGA_TECH:
        case STORM_PLATFORM_MEGA_PLAY:     return "mega drive / genesis";
        default:                           return "auto";
    }
}

static const char* map_gpgx_region(int r) {
    switch (r) {
        case STORM_REGION_USA: return "ntsc-u";
        case STORM_REGION_JPN: return "ntsc-j";
        case STORM_REGION_EUR: return "pal";
        default:               return "auto";
    }
}

static const char* map_pico_region(int r) {
    switch (r) {
        case STORM_REGION_USA: return "US";
        case STORM_REGION_JPN: return "Japan NTSC";
        case STORM_REGION_EUR: return "Europe";
        default:               return "Auto";
    }
}

static const char* map_gpgx_overclock(int pct) {
    if (pct >= 188) return "200%";
    if (pct >= 163) return "175%";
    if (pct >= 138) return "150%";
    if (pct >= 113) return "125%";
    return "100%";
}

static unsigned map_gpgx_port_device(const StormMegaContext* ctx, int port) {
    const int ptype = (port >= 0 && port < 2) ? ctx->cfg.port_peripherals[port] : STORM_PERIPHERAL_AUTO;
    const int plat = ctx->rom_info.platform;
    switch (ptype) {
        case STORM_PERIPHERAL_3BTN:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 0);
        case STORM_PERIPHERAL_6BTN:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1);
        case STORM_PERIPHERAL_LIGHT_PHASER:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_LIGHTGUN, 0);
        case STORM_PERIPHERAL_MENACER:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_LIGHTGUN, 1);
        case STORM_PERIPHERAL_JUSTIFIER:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_LIGHTGUN, 2);
        case STORM_PERIPHERAL_MOUSE:
            return RETRO_DEVICE_MOUSE;
        case STORM_PERIPHERAL_TEAM_PLAYER:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, ctx->cfg.six_button_pad ? 6 : 5);
        case STORM_PERIPHERAL_AUTO:
        default:
            if (is_8bit_sega_platform(plat)) return RETRO_DEVICE_JOYPAD;
            return ctx->cfg.six_button_pad ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1) : RETRO_DEVICE_JOYPAD;
    }
}

static unsigned map_pico_port_device(const StormMegaContext* ctx, int port) {
    const int ptype = (port >= 0 && port < 2) ? ctx->cfg.port_peripherals[port] : STORM_PERIPHERAL_AUTO;
    const int plat = ctx->rom_info.platform;
    switch (ptype) {
        case STORM_PERIPHERAL_3BTN:
            return RETRO_DEVICE_JOYPAD;
        case STORM_PERIPHERAL_6BTN:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1);
        case STORM_PERIPHERAL_LIGHT_PHASER:
            return RETRO_DEVICE_LIGHTGUN;
        case STORM_PERIPHERAL_MENACER:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_LIGHTGUN, 0);
        case STORM_PERIPHERAL_JUSTIFIER:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_LIGHTGUN, 1);
        case STORM_PERIPHERAL_MOUSE:
            return RETRO_DEVICE_MOUSE;
        case STORM_PERIPHERAL_TEAM_PLAYER:
            return RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 2);
        case STORM_PERIPHERAL_AUTO:
        default:
            if (is_8bit_sega_platform(plat) || plat == STORM_PLATFORM_PICO || plat == STORM_PLATFORM_BEENA) {
                return RETRO_DEVICE_JOYPAD;
            }
            return ctx->cfg.six_button_pad ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1) : RETRO_DEVICE_JOYPAD;
    }
}

static void apply_controller_ports_locked(StormMegaContext* ctx) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom) return;
    const int plat = ctx->rom_info.platform;
    if (plat == STORM_PLATFORM_PICO || plat == STORM_PLATFORM_BEENA) return;
    std::lock_guard<std::mutex> blk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    if (ctx->active_backend == STORM_CORE_TERADRIVE_X86) {
        dbp_retro_set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    } else if (ctx->active_backend == STORM_CORE_PICODRIVE) {
        pico_retro_set_controller_port_device(0, map_pico_port_device(ctx, 0));
        pico_retro_set_controller_port_device(1, map_pico_port_device(ctx, 1));
    } else {
        gpgx_retro_set_controller_port_device(0, map_gpgx_port_device(ctx, 0));
        gpgx_retro_set_controller_port_device(1, map_gpgx_port_device(ctx, 1));
    }
}

static void sync_cached_option_strings(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->var_lowpass_str = std::to_string(std::clamp(ctx->lowpass_pct, 0, 90));
    ctx->var_fm_preamp_str = std::to_string(std::clamp(ctx->fm_preamp_pct, 0, 200));
    ctx->var_psg_preamp_str = std::to_string(std::clamp(ctx->psg_preamp_pct, 0, 200));
    ctx->var_cdda_vol_str = std::to_string(std::clamp(ctx->cdda_vol_pct, 0, 200));
    ctx->var_pcm_vol_str = std::to_string(std::clamp(ctx->pcm_vol_pct, 0, 200));
    if (ctx->cpu_overclock_pct <= 100) {
        ctx->var_pico_overclock_str = "disabled";
    } else {
        ctx->var_pico_overclock_str = "+" + std::to_string(ctx->cpu_overclock_pct - 100);
    }
}

static bool RETRO_CALLCONV lr_environ_cb(unsigned cmd, void* data) {
    StormMegaContext* ctx = tls_lr_ctx;
    if (!ctx) return false;

    switch (cmd) {
        case RETRO_ENVIRONMENT_GET_OVERSCAN:
            if (data) *static_cast<bool*>(data) = false;
            return true;

        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) *static_cast<bool*>(data) = true;
            return true;

        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            enum retro_pixel_format fmt = *static_cast<enum retro_pixel_format*>(data);
            if (fmt == RETRO_PIXEL_FORMAT_RGB565 ||
                fmt == RETRO_PIXEL_FORMAT_XRGB8888 ||
                fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
                ctx->lr_pixel_format = static_cast<int>(fmt);
                return true;
            }
            return false;
        }

        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY: {
            if (!data) return false;
            const char** out = static_cast<const char**>(data);
            if (ctx->cfg.bios_dir[0]) {
                ctx->system_dir = ctx->cfg.bios_dir;
            } else if (!ctx->rom_path.empty()) {
                ctx->system_dir = storm::extract_dir_part(ctx->rom_path);
            } else {
                ctx->system_dir = ".";
            }
            *out = ctx->system_dir.c_str();
            return true;
        }

        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY: {
            if (!data) return false;
            const char** out = static_cast<const char**>(data);
            if (ctx->save_dir.empty()) {
                if (ctx->cfg.bios_dir[0]) {
                    ctx->save_dir = ctx->cfg.bios_dir;
                } else if (!ctx->rom_path.empty()) {
                    ctx->save_dir = storm::extract_dir_part(ctx->rom_path);
                } else {
                    ctx->save_dir = ".";
                }
            }
            *out = ctx->save_dir.c_str();
            return true;
        }

        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;

        case RETRO_ENVIRONMENT_GET_GAME_INFO_EXT: {
            if (!data || ctx->is_disc_file || ctx->rom_data.empty()) return false;
            *static_cast<const struct retro_game_info_ext**>(data) = &ctx->game_info_ext;
            return true;
        }

        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            if (!data) return false;
            auto* var = static_cast<struct retro_variable*>(data);
            if (!var->key) return false;
            const std::string k(var->key);

            // Genesis Plus GX live options
            if (k == "genesis_plus_gx_system_hw") { var->value = map_gpgx_system_hw(ctx); return true; }
            if (k == "genesis_plus_gx_region_detect") {
                if (ctx->cfg.region_override == STORM_REGION_AUTO &&
                    (ctx->rom_info.platform == STORM_PLATFORM_MEGA_PLAY ||
                     ctx->rom_info.platform == STORM_PLATFORM_SYSTEM_C ||
                     ctx->rom_info.platform == STORM_PLATFORM_SYSTEM_C2 ||
                     ctx->rom_info.platform == STORM_PLATFORM_SYSTEM_E)) {
                    var->value = "ntsc-u";
                } else {
                    var->value = map_gpgx_region(ctx->cfg.region_override);
                }
                return true;
            }
            if (k == "genesis_plus_gx_ym2413") {
                if (ctx->rom_info.platform == STORM_PLATFORM_MARK_III ||
                    ctx->rom_info.platform == STORM_PLATFORM_SYSTEM_C2 ||
                    ctx->cfg.ym2413_fm_mode == 1) var->value = "enabled";
                else if (ctx->cfg.ym2413_fm_mode == 0) var->value = "disabled";
                else var->value = "auto";
                return true;
            }
            if (k == "genesis_plus_gx_ym2413_core") {
                var->value = (ctx->ym2413_core == 1) ? "nuked" : "mame";
                return true;
            }
            if (k == "genesis_plus_gx_ym2612") {
                switch (ctx->ym2612_core) {
                    case 1:  var->value = "mame (asic ym3438)"; break;
                    case 2:  var->value = "nuked (ym2612)"; break;
                    case 3:  var->value = "nuked (ym3438)"; break;
                    default: var->value = "mame (ym2612)"; break;
                }
                return true;
            }
            if (k == "genesis_plus_gx_audio_filter") {
                var->value = (ctx->lowpass_pct > 0) ? "low-pass" : "disabled";
                return true;
            }
            if (k == "genesis_plus_gx_lowpass_range") { var->value = ctx->var_lowpass_str.c_str(); return true; }
            if (k == "genesis_plus_gx_fm_preamp")     { var->value = ctx->var_fm_preamp_str.c_str(); return true; }
            if (k == "genesis_plus_gx_psg_preamp")    { var->value = ctx->var_psg_preamp_str.c_str(); return true; }
            if (k == "genesis_plus_gx_cdda_volume")   { var->value = ctx->var_cdda_vol_str.c_str(); return true; }
            if (k == "genesis_plus_gx_pcm_volume")    { var->value = ctx->var_pcm_vol_str.c_str(); return true; }
            if (k == "genesis_plus_gx_overclock")     { var->value = map_gpgx_overclock(ctx->cfg.overclock_pct); return true; }
            if (k == "genesis_plus_gx_frameskip")     { var->value = (ctx->frame_skip > 0) ? "manual" : "disabled"; return true; }
            if (k == "genesis_plus_gx_frameskip_threshold") { var->value = "33"; return true; }
            if (k == "genesis_plus_gx_blargg_ntsc_filter") {
                switch (ctx->blargg_ntsc) {
                    case 1:  var->value = "monochrome"; break;
                    case 2:  var->value = "composite"; break;
                    case 3:  var->value = "svideo"; break;
                    case 4:  var->value = "rgb"; break;
                    default: var->value = "disabled"; break;
                }
                return true;
            }
            if (k == "genesis_plus_gx_render")        { var->value = ctx->interlaced_mode ? "double field" : "single field"; return true; }
            if (k == "genesis_plus_gx_lcd_filter")    { var->value = ctx->lcd_filter ? "enabled" : "disabled"; return true; }
            if (k == "genesis_plus_gx_lock_on") {
                switch (ctx->lock_on_mode) {
                    case 1:  var->value = "game genie"; break;
                    case 2:  var->value = "action replay (pro)"; break;
                    case 3:  var->value = "sonic & knuckles"; break;
                    default: var->value = "disabled"; break;
                }
                return true;
            }
            if (k == "genesis_plus_gx_no_sprite_limit") { var->value = ctx->cfg.remove_sprite_limit ? "enabled" : "disabled"; return true; }
            if (k == "genesis_plus_gx_bios")            { var->value = ctx->cfg.skip_bios_intro ? "disabled" : "enabled"; return true; }
            if (k == "genesis_plus_gx_sound_output")    { var->value = "stereo"; return true; }
            if (k == "genesis_plus_gx_force_dtack")     { var->value = "enabled"; return true; }
            if (k == "genesis_plus_gx_addr_error")      { var->value = "enabled"; return true; }
            if (k == "genesis_plus_gx_system_bram" || k == "genesis_plus_gx_cart_bram" || k == "genesis_plus_gx_bram") {
                var->value = "per game";
                return true;
            }
            if (k == "genesis_plus_gx_gun_input")       { var->value = "touchscreen"; return true; }
            if (k == "genesis_plus_gx_gun_cursor")      { var->value = "disabled"; return true; }

            // PicoDrive live options
            if (k == "picodrive_input1" || k == "picodrive_input2") {
                var->value = ctx->cfg.six_button_pad ? "6 button pad" : "3 button pad";
                return true;
            }
            if (k == "picodrive_region") { var->value = map_pico_region(ctx->cfg.region_override); return true; }
            if (k == "picodrive_smstype") {
                if (ctx->rom_info.platform == STORM_PLATFORM_SC_3000) var->value = "SC-3000";
                else if (ctx->rom_info.platform == STORM_PLATFORM_SG_1000 ||
                         ctx->rom_info.platform == STORM_PLATFORM_SG_1000_II) var->value = "SG-1000";
                else if (ctx->rom_info.platform == STORM_PLATFORM_GAME_GEAR) var->value = "Game Gear";
                else var->value = "Auto";
                return true;
            }
            if (k == "picodrive_smsmapper") { var->value = "Auto"; return true; }
            if (k == "picodrive_smsfm") {
                var->value = (ctx->rom_info.platform == STORM_PLATFORM_MARK_III || ctx->cfg.ym2413_fm_mode == 1) ? "on" : "off";
                return true;
            }
            if (k == "picodrive_drc") {
                int eff = storm_mega_resolve_compiler_mode(ctx->compiler.mode());
                var->value = (ctx->compiler.enabled() && eff >= STORM_COMPILER_BALANCED) ? "enabled" : "disabled";
                return true;
            }
            if (k == "picodrive_sprlim") { var->value = ctx->cfg.remove_sprite_limit ? "enabled" : "disabled"; return true; }
            if (k == "picodrive_overclk68k") { var->value = ctx->var_pico_overclock_str.c_str(); return true; }
            if (k == "picodrive_frameskip") { var->value = (ctx->frame_skip > 0) ? "manual" : "disabled"; return true; }
            if (k == "picodrive_audio_filter") { var->value = (ctx->lowpass_pct > 0) ? "low-pass" : "disabled"; return true; }
            if (k == "picodrive_lowpass_range") { var->value = ctx->var_lowpass_str.c_str(); return true; }
            if (k == "picodrive_fmchip") { var->value = (ctx->ym2612_core == 1 || ctx->ym2612_core == 3) ? "ym3438" : "ym2612"; return true; }
            if (k == "picodrive_ramcart") { var->value = "disabled"; return true; }

            // Sega TeraDrive x86 PC/AT (IBM DOS/V + VGA + Sound Blaster 16) options
            if (k == "dosbox_pure_machine")            { var->value = "svga"; return true; }
            if (k == "dosbox_pure_svga")               { var->value = "svga_s3"; return true; }
            if (k == "dosbox_pure_svgamem")            { var->value = "2"; return true; }
            if (k == "dosbox_pure_voodoo")             { var->value = "off"; return true; }
            if (k == "dosbox_pure_memory_size")        { var->value = "16"; return true; }
            if (k == "dosbox_pure_cpu_type")           { var->value = "auto"; return true; }
            if (k == "dosbox_pure_cpu_core")           { var->value = "auto"; return true; }
            if (k == "dosbox_pure_cycles")             { var->value = "auto"; return true; }
            if (k == "dosbox_pure_cycles_scale")       { var->value = "1.0"; return true; }
            if (k == "dosbox_pure_sblaster_type")      { var->value = "sb16"; return true; }
            if (k == "dosbox_pure_gus")                { var->value = "false"; return true; }
            if (k == "dosbox_pure_mouse_input")        { var->value = "true"; return true; }
            if (k == "dosbox_pure_aspect_correction")  { var->value = "false"; return true; }
            if (k == "dosbox_pure_conf")               { var->value = "inside"; return true; }
            if (k == "dosbox_pure_menu_time")          { var->value = "0"; return true; }
            if (k == "dosbox_pure_force60fps")         { var->value = "on"; return true; }
            if (k == "dosbox_pure_auto_mapping")       { var->value = "true"; return true; }
            return false;
        }

        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: {
            if (data) {
                *static_cast<bool*>(data) = ctx->core_vars_dirty.exchange(false, std::memory_order_acq_rel);
            }
            return true;
        }

        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            if (!data) return false;
            if (cmd == RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO) {
                const auto* av = static_cast<const struct retro_system_av_info*>(data);
                if (av->geometry.base_width > 0 && av->geometry.base_height > 0) {
                    ctx->fb_w.store(static_cast<int>(av->geometry.base_width), std::memory_order_release);
                    ctx->fb_h.store(static_cast<int>(av->geometry.base_height), std::memory_order_release);
                }
                if (av->timing.fps > 1.0) ctx->video_fps.store(static_cast<float>(av->timing.fps), std::memory_order_release);
                if (av->timing.sample_rate > 1000.0) ctx->audio_src_rate = av->timing.sample_rate;
            } else {
                const auto* geom = static_cast<const struct retro_game_geometry*>(data);
                if (geom->base_width > 0 && geom->base_height > 0) {
                    ctx->fb_w.store(static_cast<int>(geom->base_width), std::memory_order_release);
                    ctx->fb_h.store(static_cast<int>(geom->base_height), std::memory_order_release);
                }
            }
            return true;
        }

        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS: {
            if (!data) return false;
            const auto* mm = static_cast<const struct retro_memory_map*>(data);
            ctx->mem_descs.clear();
            if (mm->descriptors && mm->num_descriptors > 0) {
                ctx->mem_descs.assign(mm->descriptors, mm->descriptors + mm->num_descriptors);
            }
            return true;
        }

        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
            if (!data) return false;
            ctx->disk_cb = *static_cast<const struct retro_disk_control_callback*>(data);
            ctx->has_disk_cb = true;
            return true;

        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
            if (!data) return false;
            ctx->disk_ext_cb = *static_cast<const struct retro_disk_control_ext_callback*>(data);
            ctx->has_disk_ext_cb = true;
            return true;

        case RETRO_ENVIRONMENT_SET_KEYBOARD_CALLBACK:
            if (!data) return false;
            ctx->dbp_keyboard_cb = *static_cast<const struct retro_keyboard_callback*>(data);
            return true;

        default:
            return false;
    }
}


#if defined(__ARM_NEON)
#include <arm_neon.h>
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_IX86)
#include <emmintrin.h>
#endif

static inline void storm_convert_rgb565_row_simd(const uint16_t* p16, uint32_t* dst, unsigned width) {
    unsigned x = 0;
#if defined(__ARM_NEON)
    const uint16x8_t m5 = vdupq_n_u16(0x1Fu);
    const uint16x8_t m6 = vdupq_n_u16(0x3Fu);
    const uint8x8_t a8 = vdup_n_u8(0xFFu);
    for (; x + 8 <= width; x += 8) {
        uint16x8_t v = vld1q_u16(p16 + x);
        uint16x8_t r5 = vshrq_n_u16(v, 11);
        uint16x8_t g6 = vandq_u16(vshrq_n_u16(v, 5), m6);
        uint16x8_t b5 = vandq_u16(v, m5);
        uint8x8x4_t rgba;
        rgba.val[0] = vmovn_u16(vorrq_u16(vshlq_n_u16(r5, 3), vshrq_n_u16(r5, 2)));
        rgba.val[1] = vmovn_u16(vorrq_u16(vshlq_n_u16(g6, 2), vshrq_n_u16(g6, 4)));
        rgba.val[2] = vmovn_u16(vorrq_u16(vshlq_n_u16(b5, 3), vshrq_n_u16(b5, 2)));
        rgba.val[3] = a8;
        vst4_u8(reinterpret_cast<uint8_t*>(dst + x), rgba);
    }
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_IX86)
    const __m128i m5 = _mm_set1_epi32(0x1F);
    const __m128i m6 = _mm_set1_epi32(0x3F);
    const __m128i a_mask = _mm_set1_epi32(static_cast<int>(0xFF000000u));
    const __m128i zero = _mm_setzero_si128();
    for (; x + 4 <= width; x += 4) {
        __m128i v16 = _mm_loadl_epi64(reinterpret_cast<const __m128i*>(p16 + x));
        __m128i v = _mm_unpacklo_epi16(v16, zero);
        __m128i r5 = _mm_srli_epi32(v, 11);
        __m128i g6 = _mm_and_si128(_mm_srli_epi32(v, 5), m6);
        __m128i b5 = _mm_and_si128(v, m5);
        __m128i r = _mm_or_si128(_mm_slli_epi32(r5, 3), _mm_srli_epi32(r5, 2));
        __m128i g = _mm_or_si128(_mm_slli_epi32(g6, 2), _mm_srli_epi32(g6, 4));
        __m128i b = _mm_or_si128(_mm_slli_epi32(b5, 3), _mm_srli_epi32(b5, 2));
        __m128i out = _mm_or_si128(_mm_or_si128(a_mask, _mm_slli_epi32(b, 16)), _mm_or_si128(_mm_slli_epi32(g, 8), r));
        _mm_storeu_si128(reinterpret_cast<__m128i*>(dst + x), out);
    }
#endif
    for (; x < width; ++x) {
        const uint16_t v = p16[x];
        const uint32_t r5 = (v >> 11) & 0x1Fu;
        const uint32_t g6 = (v >> 5) & 0x3Fu;
        const uint32_t b5 = v & 0x1Fu;
        const uint32_t r = (r5 << 3) | (r5 >> 2);
        const uint32_t g = (g6 << 2) | (g6 >> 4);
        const uint32_t b = (b5 << 3) | (b5 >> 2);
        dst[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
    }
}

static void RETRO_CALLCONV lr_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch) {
    StormMegaContext* ctx = tls_lr_ctx;
    if (!ctx || !data || width == 0 || height == 0) return;
    if (!ctx->publish_video) return;

    const int iw = static_cast<int>(width);
    const int ih = static_cast<int>(height);
    RawFrameSlot& slot = ctx->fb_ring.begin_write();
    slot.w = iw;
    slot.h = ih;
    slot.pixels.resize(static_cast<size_t>(iw) * static_cast<size_t>(ih));

    const uint8_t* src_bytes = static_cast<const uint8_t*>(data);
    const int fmt = ctx->lr_pixel_format;

    if (fmt == RETRO_PIXEL_FORMAT_XRGB8888) {
        storm::StormCompiler::blit_xrgb8888_to_rgba(
            src_bytes, pitch, slot.pixels.data(), iw, ih, ctx->compiler.simd_active());
    } else if (fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
        for (int y = 0; y < ih; ++y) {
            uint32_t* dst = slot.pixels.data() + static_cast<size_t>(y) * static_cast<size_t>(iw);
            const uint16_t* row = reinterpret_cast<const uint16_t*>(src_bytes + static_cast<size_t>(y) * pitch);
            for (int x = 0; x < iw; ++x) {
                uint16_t p = row[x];
                uint32_t r5 = (p >> 10) & 0x1Fu;
                uint32_t g5 = (p >> 5) & 0x1Fu;
                uint32_t b5 = p & 0x1Fu;
                uint32_t r = (r5 << 3) | (r5 >> 2);
                uint32_t g = (g5 << 3) | (g5 >> 2);
                uint32_t b = (b5 << 3) | (b5 >> 2);
                dst[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    } else {
        for (int y = 0; y < ih; ++y) {
            storm_convert_rgb565_row_simd(
                reinterpret_cast<const uint16_t*>(src_bytes + static_cast<size_t>(y) * pitch),
                slot.pixels.data() + static_cast<size_t>(y) * static_cast<size_t>(iw),
                static_cast<unsigned>(iw));
        }
    }

    ctx->fb_w.store(iw, std::memory_order_release);
    ctx->fb_h.store(ih, std::memory_order_release);
    ctx->fb_ring.publish_write();
    ctx->has_published_frame.store(true, std::memory_order_release);
}

static void RETRO_CALLCONV lr_audio_sample_cb(int16_t left, int16_t right) {
    StormMegaContext* ctx = tls_lr_ctx;
    if (!ctx || !ctx->collect_audio) return;
    int16_t frame[2] = { left, right };
    ctx->audio_dsp.push_source_frames(frame, 1, ctx->audio_src_rate, ctx->cached_audio_cfg);
}

static size_t RETRO_CALLCONV lr_audio_batch_cb(const int16_t* data, size_t frames) {
    StormMegaContext* ctx = tls_lr_ctx;
    if (!ctx || !data || frames == 0) return frames;
    if (ctx->collect_audio) {
        ctx->audio_dsp.push_source_frames(data, static_cast<int>(frames), ctx->audio_src_rate, ctx->cached_audio_cfg);
    }
    return frames;
}

static void RETRO_CALLCONV lr_input_poll_cb(void) {}

static int16_t RETRO_CALLCONV lr_input_state_cb(unsigned port, unsigned device, unsigned index, unsigned id) {
    (void)index;
    StormMegaContext* ctx = tls_lr_ctx;
    if (!ctx) return 0;

    const uint32_t mask = (port < 4) ? ctx->player_keys[port].load(std::memory_order_acquire) : 0u;
    const int plat = ctx->rom_info.platform;

    if (device == RETRO_DEVICE_JOYPAD) {
        uint16_t ret = 0;
        const bool is_8bit = is_8bit_sega_platform(plat);
        if (mask & STORM_KEY_UP)     ret |= (1u << RETRO_DEVICE_ID_JOYPAD_UP);
        if (mask & STORM_KEY_DOWN)   ret |= (1u << RETRO_DEVICE_ID_JOYPAD_DOWN);
        if (mask & STORM_KEY_LEFT)   ret |= (1u << RETRO_DEVICE_ID_JOYPAD_LEFT);
        if (mask & STORM_KEY_RIGHT)  ret |= (1u << RETRO_DEVICE_ID_JOYPAD_RIGHT);
        if (is_8bit) {
            // SMS/GG/SG/System E: Button 1 -> JOYPAD_B, Button 2 -> JOYPAD_A, Pause/Start -> JOYPAD_START, Coin -> SELECT
            if (mask & STORM_KEY_A) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
            if (mask & STORM_KEY_B) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_A);
            if (mask & (STORM_KEY_START | STORM_KEY_PAUSE)) {
                ret |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
                if (plat == STORM_PLATFORM_SG_1000 || plat == STORM_PLATFORM_SG_1000_II) {
                    ret |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
                }
            }
            if (mask & (STORM_KEY_SELECT | STORM_KEY_COIN)) {
                ret |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
                if (plat == STORM_PLATFORM_SYSTEM_E && (mask & STORM_KEY_COIN)) {
                    // System E coin switch also maps onto SMS Pause/NMI line for credit insertion
                    ret |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
                }
            }
        } else {
            // Mega Drive / Genesis / CD / 32X / Nomad / Mega Play / Mega-Tech / System C / C2 / Pico
            if (mask & STORM_KEY_A) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_Y);
            if (mask & STORM_KEY_B) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
            if (mask & STORM_KEY_C) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_A);
            if (mask & STORM_KEY_X) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_L);
            if (mask & STORM_KEY_Y) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_X);
            if (mask & STORM_KEY_Z) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_R);
            if (mask & (STORM_KEY_MODE | STORM_KEY_COIN | STORM_KEY_SELECT)) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
            if (mask & STORM_KEY_START) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
        }
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(ret);
        return (id < 16 && (ret & (1u << id))) ? 1 : 0;
    }

    if (device == RETRO_DEVICE_KEYBOARD) {
        if (id < RETROK_LAST) {
            return ctx->sc3k_keys[id] ? 1 : 0;
        }
        return 0;
    }

    if (device == RETRO_DEVICE_LIGHTGUN) {
        const int max_y = std::clamp(ctx->fb_h.load(std::memory_order_relaxed) - 1, 191, 239);
        int32_t px = static_cast<int32_t>(std::lround(ctx->pico_norm_x * 65534.0f)) - 0x7FFF;
        int32_t py = static_cast<int32_t>(std::lround(ctx->pico_norm_y * 65534.0f)) - 0x7FFF;
        (void)max_y;
        switch (id) {
            case RETRO_DEVICE_ID_LIGHTGUN_SCREEN_X: return static_cast<int16_t>(std::clamp<int32_t>(px, -0x7FFF, 0x7FFF));
            case RETRO_DEVICE_ID_LIGHTGUN_SCREEN_Y: return static_cast<int16_t>(std::clamp<int32_t>(py, -0x7FFF, 0x7FFF));
            case RETRO_DEVICE_ID_LIGHTGUN_TRIGGER:  return (ctx->pico_pen_pressed || (mask & STORM_KEY_A)) ? 1 : 0;
            case RETRO_DEVICE_ID_LIGHTGUN_AUX_A:    return (mask & STORM_KEY_B) ? 1 : 0;
            case RETRO_DEVICE_ID_LIGHTGUN_AUX_B:    return (mask & STORM_KEY_C) ? 1 : 0;
            case RETRO_DEVICE_ID_LIGHTGUN_START:    return (mask & STORM_KEY_START) ? 1 : 0;
            case RETRO_DEVICE_ID_LIGHTGUN_RELOAD:   return (mask & STORM_KEY_R) ? 1 : 0;
            case RETRO_DEVICE_ID_LIGHTGUN_IS_OFFSCREEN: return 0;
            default: return 0;
        }
    }

    if (device == RETRO_DEVICE_POINTER && port == 0) {
        const int max_y = std::clamp(ctx->fb_h.load(std::memory_order_relaxed) - 1, 191, 239);
        int32_t px = (ctx->pico_pen_x * 0xFFFE / 319) - 0x7FFF;
        // For GPGX Sega Pico: bottom half of pointer Y selects TV/storypad region based on on_pad
        int32_t py = (ctx->pico_pen_y * 0xFFFE / std::max(1, max_y)) - 0x7FFF;
        if (plat == STORM_PLATFORM_PICO || plat == STORM_PLATFORM_BEENA) {
            if (ctx->pico_on_pad) {
                py = -0x7FFF + static_cast<int32_t>(std::lround(ctx->pico_norm_y * 32767.0f));
            } else {
                py = static_cast<int32_t>(std::lround(ctx->pico_norm_y * 32767.0f));
            }
        }
        if (id == RETRO_DEVICE_ID_POINTER_X) return static_cast<int16_t>(std::clamp<int32_t>(px, -0x7FFF, 0x7FFF));
        if (id == RETRO_DEVICE_ID_POINTER_Y) return static_cast<int16_t>(std::clamp<int32_t>(py, -0x7FFF, 0x7FFF));
        if (id == RETRO_DEVICE_ID_POINTER_PRESSED) return ctx->pico_pen_pressed ? 1 : 0;
        if (id == RETRO_DEVICE_ID_POINTER_COUNT) return ctx->pico_pen_pressed ? 1 : 0;
        return 0;
    }

    if (device == RETRO_DEVICE_MOUSE) {
        if (id == RETRO_DEVICE_ID_MOUSE_LEFT) return (ctx->pico_pen_pressed || (mask & (STORM_KEY_PICO_PEN | STORM_KEY_B))) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_RIGHT) return (mask & (STORM_KEY_PICO_RED | STORM_KEY_C)) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_MIDDLE) return (mask & STORM_KEY_START) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_WHEELUP) return (mask & STORM_KEY_PAGE_PREV) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_WHEELDOWN) return (mask & STORM_KEY_PAGE_NEXT) ? 1 : 0;
        return 0;
    }

    return 0;
}

static StormMegaAudioConfig make_audio_cfg(const StormMegaConfig& c) {
    StormMegaAudioConfig ac{};
    ac.highpass_mode = c.audio_highpass_mode;
    ac.interp_mode = c.audio_interp_mode;
    for (int i = 0; i < 6; ++i) ac.channel_volumes[i] = c.channel_volumes[i];
    ac.master_volume = c.master_volume;
    ac.dynamic_rate_control = c.dynamic_rate_control;
    ac.drc_max_skew = c.drc_max_skew;
    ac.target_sample_rate = 48000;
    return ac;
}

static int choose_backend(const StormMegaContext* ctx, int plat) {
    if (plat == STORM_PLATFORM_SEGA_32X) return STORM_CORE_PICODRIVE;
    // Native arcade drivers (Mega Play, System C / C2, System E) run in GenPlusGX
    if (plat == STORM_PLATFORM_MEGA_PLAY ||
        plat == STORM_PLATFORM_SYSTEM_C ||
        plat == STORM_PLATFORM_SYSTEM_C2 ||
        plat == STORM_PLATFORM_SYSTEM_E) {
        return STORM_CORE_GENPLUSGX;
    }
    if (ctx->cfg.preferred_core == STORM_CORE_PICODRIVE) return STORM_CORE_PICODRIVE;
    if (ctx->cfg.preferred_core == STORM_CORE_GENPLUSGX) return STORM_CORE_GENPLUSGX;
    if (plat == STORM_PLATFORM_SC_3000 || plat == STORM_PLATFORM_PICO) return STORM_CORE_PICODRIVE;
    return STORM_CORE_GENPLUSGX;
}

static void sync_drc_telemetry(StormMegaContext* ctx) {
    if (!ctx) return;
    if (ctx->rom_loaded.load(std::memory_order_acquire) &&
        ctx->active_backend == STORM_CORE_PICODRIVE &&
        !ctx->is_non_68k_stub_rom) {
        int active = 0, fb = 0;
        uint64_t compiled = 0, executed = 0;
        storm_pico_get_drc_stats(&active, &fb, &compiled, &executed);
        ctx->compiler.set_drc_telemetry(active != 0, fb != 0, compiled, executed);
    } else {
        ctx->compiler.set_drc_telemetry(false, false, 0, 0);
    }
}

static void rebind_fastmem(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->compiler.fastmem().invalidate();
    if (!ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return;
    void* ptr = nullptr;
    size_t sz = 0;
    auto fetch = [&](int reg, int slot) {
        ptr = nullptr; sz = 0;
        int rc = (ctx->active_backend == STORM_CORE_PICODRIVE)
            ? storm_pico_get_memory(reg, &ptr, &sz)
            : storm_gpgx_get_memory(reg, &ptr, &sz);
        if (rc == 0 && ptr && sz > 0) {
            ctx->compiler.fastmem().bind(slot, ptr, sz);
        }
    };
    fetch(STORM_MEM_WRAM, storm::FASTMEM_SLOT_0);
    fetch(STORM_MEM_CART_RAM, storm::FASTMEM_SLOT_1);
    fetch(STORM_MEM_VRAM, storm::FASTMEM_SLOT_2);
    fetch(STORM_MEM_CD_PRG_RAM, storm::FASTMEM_SLOT_3);
    fetch(STORM_MEM_CD_WORD_RAM, storm::FASTMEM_SLOT_4);
    fetch(STORM_MEM_32X_SDRAM, storm::FASTMEM_SLOT_5);
}

static void rebuild_cheats_on_core(StormMegaContext* ctx) {
    if (!ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return;
    std::lock_guard<std::mutex> lk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    if (ctx->active_backend == STORM_CORE_PICODRIVE) {
        pico_retro_cheat_reset();
    } else {
        gpgx_retro_cheat_reset();
    }
    unsigned idx = 0;
    for (const auto& c : ctx->cheats) {
        if (!c.enabled) continue;
        for (const auto& ln : c.lines) {
            if (ctx->active_backend == STORM_CORE_TERADRIVE_X86) {
        dbp_retro_run();
    } else if (ctx->active_backend == STORM_CORE_PICODRIVE) {
                pico_retro_cheat_set(idx++, true, ln.code.c_str());
            } else {
                gpgx_retro_cheat_set(idx++, true, ln.code.c_str());
            }
        }
    }
}

static void render_safe_stub_frame(StormMegaContext* ctx) {
    // Clean deterministic visual frame + silent audio for non-68K Beena ARM7 / TeraDrive x86 DOS floppy images
    constexpr int w = 320, h = 224;
    RawFrameSlot& slot = ctx->fb_ring.begin_write();
    slot.w = w;
    slot.h = h;
    slot.pixels.assign(static_cast<size_t>(w) * static_cast<size_t>(h), 0xFF18100Cu);
    for (int y = 0; y < h; ++y) {
        uint32_t bg = (ctx->rom_info.platform == STORM_PLATFORM_BEENA)
            ? (0xFF000000u | (static_cast<uint32_t>(40 + y / 4) << 16) | (static_cast<uint32_t>(18 + y / 8) << 8) | 20u)
            : (0xFF000000u | (static_cast<uint32_t>(26 + y / 6) << 16) | (static_cast<uint32_t>(22 + y / 8) << 8) | 12u);
        for (int x = 0; x < w; ++x) {
            slot.pixels[static_cast<size_t>(y) * w + x] = bg;
        }
    }
    ctx->fb_w.store(w, std::memory_order_release);
    ctx->fb_h.store(h, std::memory_order_release);
    ctx->fb_ring.publish_write();
    ctx->has_published_frame.store(true, std::memory_order_release);
    if (ctx->collect_audio) {
        int16_t silence[800 * 2] = {};
        ctx->audio_dsp.push_source_frames(silence, 800, 48000.0, ctx->cached_audio_cfg);
    }
}

static void unload_active_cores(StormMegaContext* ctx) {
    if (!ctx) return;
    if (ctx->rom_loaded.load(std::memory_order_acquire) && !ctx->is_non_68k_stub_rom) {
        std::lock_guard<std::mutex> lk(g_backend_mu);
        ActiveLrGuard guard(ctx);
        if (ctx->active_backend == STORM_CORE_TERADRIVE_X86) {
            dbp_retro_unload_game();
            dbp_retro_deinit();
            ctx->dbp_keyboard_cb.callback = nullptr;
        } else if (ctx->active_backend == STORM_CORE_PICODRIVE) {
            storm_pico_clear_keyboard();
            pico_retro_unload_game();
            pico_retro_deinit();
        } else {
            gpgx_retro_unload_game();
            gpgx_retro_deinit();
            storm_gpgx_set_arcade_mode(0, nullptr, nullptr, 0);
        }
    }
    ctx->rom_loaded.store(false, std::memory_order_release);
    ctx->is_non_68k_stub_rom = false;
    ctx->mem_descs.clear();
    ctx->has_disk_cb = false;
    ctx->has_disk_ext_cb = false;
    ctx->disc_ejected = false;
    ctx->has_published_frame.store(false, std::memory_order_release);
    ctx->fb_ring.reset();
    ctx->sc3k_keys.fill(false);
    ctx->video_pp.reset();
    ctx->audio_dsp.reset();
    ctx->rewind.reset();
    ctx->last_sram.clear();
    ctx->sram_dirty = false;
    ctx->compiler.fastmem().invalidate();
    ctx->compiler.set_drc_telemetry(false, false, 0, 0);
}

static int init_core_with_loaded_rom(StormMegaContext* ctx) {
    if (!ctx) return -1;
    if (!ctx->is_disc_file && ctx->rom_data.empty()) return -1;

    int plat = detect_platform_from_buffer(
        ctx->rom_data.empty() ? nullptr : ctx->rom_data.data(),
        ctx->rom_data.size(),
        ctx->rom_virtual_name.c_str());
    if (plat == STORM_PLATFORM_NONE) return -1;

    ctx->lr_pixel_format = RETRO_PIXEL_FORMAT_RGB565;
    ctx->rom_info.platform = plat;
    sync_cached_option_strings(ctx);

    // Real x86 IBM PC/AT DOS/V boot engine (DOSBox-Pure) for Sega TeraDrive floppy/disk images (.zip/.img/.ima)
    if (!ctx->is_disc_file && storm::is_teradrive_dos_floppy(ctx->rom_data.data(), ctx->rom_data.size())) {
        std::string media_path = ctx->rom_path;
        if (media_path.empty()) {
            const std::vector<uint8_t>& blob = !ctx->raw_archive_data.empty() ? ctx->raw_archive_data : ctx->rom_data;
            std::string base_dir = !ctx->save_dir.empty() ? ctx->save_dir : (ctx->cfg.bios_dir[0] ? std::string(ctx->cfg.bios_dir) : std::string("."));
            std::string ext_out = (!ctx->raw_archive_data.empty() && ctx->raw_archive_data.size() >= 4 &&
                                   ctx->raw_archive_data[0] == 0x50 && ctx->raw_archive_data[1] == 0x4B) ? ".zip" : ".img";
            media_path = base_dir + "/teradrive_media" + ext_out;
            if (FILE* fp = std::fopen(media_path.c_str(), "wb")) {
                std::fwrite(blob.data(), 1, blob.size(), fp);
                std::fclose(fp);
            }
        }
        ctx->teradrive_media_path = media_path;
        ctx->active_backend = STORM_CORE_TERADRIVE_X86;
        ctx->is_non_68k_stub_rom = false;
        ctx->lr_pixel_format = RETRO_PIXEL_FORMAT_XRGB8888;
        ctx->dbp_keyboard_cb.callback = nullptr;

        struct retro_game_info dbp_gi{};
        dbp_gi.path = ctx->teradrive_media_path.c_str();
        dbp_gi.data = nullptr;
        dbp_gi.size = 0;
        dbp_gi.meta = "";

        bool dbp_ok = false;
        {
            std::lock_guard<std::mutex> lk(g_backend_mu);
            ActiveLrGuard guard(ctx);
            dbp_retro_set_environment(lr_environ_cb);
            dbp_retro_set_video_refresh(lr_video_refresh_cb);
            dbp_retro_set_audio_sample(lr_audio_sample_cb);
            dbp_retro_set_audio_sample_batch(lr_audio_batch_cb);
            dbp_retro_set_input_poll(lr_input_poll_cb);
            dbp_retro_set_input_state(lr_input_state_cb);
            dbp_retro_init();
            dbp_ok = dbp_retro_load_game(&dbp_gi);
            if (dbp_ok) {
                dbp_retro_set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
                struct retro_system_av_info av{};
                dbp_retro_get_system_av_info(&av);
                if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
                    ctx->fb_w.store(static_cast<int>(av.geometry.base_width), std::memory_order_release);
                    ctx->fb_h.store(static_cast<int>(av.geometry.base_height), std::memory_order_release);
                } else {
                    ctx->fb_w.store(640, std::memory_order_release);
                    ctx->fb_h.store(400, std::memory_order_release);
                }
                ctx->video_fps.store(av.timing.fps > 1.0 ? static_cast<float>(av.timing.fps) : 60.0f, std::memory_order_release);
                ctx->audio_src_rate = (av.timing.sample_rate > 1000.0) ? av.timing.sample_rate : 48000.0;
            } else {
                dbp_retro_deinit();
            }
        }
        if (dbp_ok) {
            ctx->rom_loaded.store(true, std::memory_order_release);
            fill_rom_info_from_buffer(ctx->rom_data.data(), ctx->rom_data.size(),
                                      ctx->rom_virtual_name.c_str(), STORM_CORE_BRAND_NAME, &ctx->rom_info);
            ctx->rom_info.platform = STORM_PLATFORM_TERADRIVE;
            ctx->compiler.set_backend_profile_label("TeraDrive x86");
            ctx->compiler.reset_session_stats();
            ctx->rewind.configure(false, 0, 1);
            ctx->rewind.reset();
            ctx->audio_dsp.reset();
            ctx->video_pp.reset();
            return 0;
        }
    }

    // Safe non-crashing handling for Beena ARM7TDMI binaries
    if (!ctx->is_disc_file && storm::is_beena_arm7_rom(ctx->rom_data.data(), ctx->rom_data.size())) {
        ctx->is_non_68k_stub_rom = true;
        ctx->active_backend = STORM_CORE_GENPLUSGX;
        ctx->fb_w.store(320, std::memory_order_release);
        ctx->fb_h.store(224, std::memory_order_release);
        ctx->video_fps.store(59.9227f, std::memory_order_release);
        ctx->audio_src_rate = 48000.0;
        ctx->rom_loaded.store(true, std::memory_order_release);
        fill_rom_info_from_buffer(ctx->rom_data.data(), ctx->rom_data.size(),
                                  ctx->rom_virtual_name.c_str(), STORM_CORE_BRAND_NAME, &ctx->rom_info);
        ctx->compiler.set_backend_profile_label("Beena ARM7");
        ctx->compiler.reset_session_stats();
        render_safe_stub_frame(ctx);
        return 0;
    }

    const int backend = choose_backend(ctx, plat);
    ctx->active_backend = backend;
    ctx->is_non_68k_stub_rom = false;
    ctx->core_vars_dirty.store(false, std::memory_order_release);

    std::string vname = ctx->rom_virtual_name.empty() ? "game.md" : ctx->rom_virtual_name;
    ctx->ext_full_path = !ctx->rom_path.empty() ? ctx->rom_path : vname;
    ctx->ext_dir = storm::extract_dir_part(ctx->ext_full_path);
    ctx->ext_name = storm::extract_stem_part(vname);
    std::string ext = storm::to_lower_ext(vname.c_str());
    ctx->ext_ext = (!ext.empty() && ext[0] == '.') ? ext.substr(1) : "md";
    if (plat == STORM_PLATFORM_SYSTEM_E) {
        ctx->ext_ext = "sms";
    }

    std::memset(&ctx->game_info_ext, 0, sizeof(ctx->game_info_ext));
    ctx->game_info_ext.full_path = ctx->ext_full_path.c_str();
    ctx->game_info_ext.dir = ctx->ext_dir.c_str();
    ctx->game_info_ext.name = ctx->ext_name.c_str();
    ctx->game_info_ext.ext = ctx->ext_ext.c_str();
    ctx->game_info_ext.data = ctx->is_disc_file ? nullptr : ctx->rom_data.data();
    ctx->game_info_ext.size = ctx->is_disc_file ? 0 : ctx->rom_data.size();
    ctx->game_info_ext.file_in_archive = (plat == STORM_PLATFORM_SYSTEM_E);

    struct retro_game_info gi{};
    gi.path = ctx->ext_full_path.c_str();
    gi.data = ctx->is_disc_file ? nullptr : ctx->rom_data.data();
    gi.size = ctx->is_disc_file ? 0 : ctx->rom_data.size();
    gi.meta = "";

    bool loaded = false;
    {
        std::lock_guard<std::mutex> lk(g_backend_mu);
        ActiveLrGuard guard(ctx);
        if (backend == STORM_CORE_PICODRIVE) {
            pico_retro_set_environment(lr_environ_cb);
            pico_retro_set_video_refresh(lr_video_refresh_cb);
            pico_retro_set_audio_sample(lr_audio_sample_cb);
            pico_retro_set_audio_sample_batch(lr_audio_batch_cb);
            pico_retro_set_input_poll(lr_input_poll_cb);
            pico_retro_set_input_state(lr_input_state_cb);
            pico_retro_init();
            loaded = pico_retro_load_game(&gi);
            if (loaded) {
                pico_retro_set_controller_port_device(0, map_pico_port_device(ctx, 0));
                pico_retro_set_controller_port_device(1, map_pico_port_device(ctx, 1));
                struct retro_system_av_info av{};
                pico_retro_get_system_av_info(&av);
                if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
                    ctx->fb_w.store(static_cast<int>(av.geometry.base_width), std::memory_order_release);
                    ctx->fb_h.store(static_cast<int>(av.geometry.base_height), std::memory_order_release);
                }
                if (av.timing.fps > 1.0) ctx->video_fps.store(static_cast<float>(av.timing.fps), std::memory_order_release);
                if (av.timing.sample_rate > 1000.0) ctx->audio_src_rate = av.timing.sample_rate;
            } else {
                pico_retro_deinit();
            }
        } else {
            int arcade_mode = 0;
            if (plat == STORM_PLATFORM_MEGA_PLAY) arcade_mode = 1;
            else if (plat == STORM_PLATFORM_SYSTEM_C) arcade_mode = 2;
            else if (plat == STORM_PLATFORM_SYSTEM_C2) arcade_mode = 3;
            else if (plat == STORM_PLATFORM_SYSTEM_E) arcade_mode = 4;
            std::string arc_hint = ctx->ext_name;
            while (arc_hint.size() > 4 &&
                   (arc_hint.compare(arc_hint.size() - 4, 4, ".zip") == 0 ||
                    arc_hint.compare(arc_hint.size() - 3, 3, ".7z") == 0)) {
                arc_hint = storm::extract_stem_part(arc_hint);
            }
            storm_gpgx_set_arcade_mode(
                arcade_mode,
                arc_hint.c_str(),
                ctx->rom_aux_data.empty() ? nullptr : ctx->rom_aux_data.data(),
                ctx->rom_aux_data.size());
            gpgx_retro_set_environment(lr_environ_cb);
            gpgx_retro_set_video_refresh(lr_video_refresh_cb);
            gpgx_retro_set_audio_sample(lr_audio_sample_cb);
            gpgx_retro_set_audio_sample_batch(lr_audio_batch_cb);
            gpgx_retro_set_input_poll(lr_input_poll_cb);
            gpgx_retro_set_input_state(lr_input_state_cb);
            gpgx_retro_init();
            loaded = gpgx_retro_load_game(&gi);
            if (loaded) {
                if (plat != STORM_PLATFORM_PICO && plat != STORM_PLATFORM_BEENA) {
                    gpgx_retro_set_controller_port_device(0, map_gpgx_port_device(ctx, 0));
                    gpgx_retro_set_controller_port_device(1, map_gpgx_port_device(ctx, 1));
                }
                struct retro_system_av_info av{};
                gpgx_retro_get_system_av_info(&av);
                if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
                    ctx->fb_w.store(static_cast<int>(av.geometry.base_width), std::memory_order_release);
                    ctx->fb_h.store(static_cast<int>(av.geometry.base_height), std::memory_order_release);
                }
                if (av.timing.fps > 1.0) ctx->video_fps.store(static_cast<float>(av.timing.fps), std::memory_order_release);
                if (av.timing.sample_rate > 1000.0) ctx->audio_src_rate = av.timing.sample_rate;
            } else {
                gpgx_retro_deinit();
                storm_gpgx_set_arcade_mode(0, nullptr, nullptr, 0);
            }
        }
    }

    if (!loaded) return -1;

    ctx->rom_loaded.store(true, std::memory_order_release);
    if (ctx->is_disc_file) {
        std::vector<uint8_t> disc_hdr;
        uint64_t disc_fsz = 0;
        storm::read_disc_boot_header(ctx->rom_path.c_str(), disc_hdr, &disc_fsz);
        fill_rom_info_from_buffer(disc_hdr.empty() ? nullptr : disc_hdr.data(), disc_hdr.size(),
                                  vname.c_str(), STORM_CORE_BRAND_NAME, &ctx->rom_info);
        if (disc_fsz > 0) ctx->rom_info.rom_size = static_cast<uint32_t>(disc_fsz);
        if (ctx->rom_info.platform != STORM_PLATFORM_MEGA_CD) ctx->rom_info.platform = STORM_PLATFORM_SEGA_CD;
        ctx->rom_info.hw_flags |= STORM_HW_CD;

        ctx->disc_paths.clear();
        if (storm::to_lower_ext(ctx->rom_path.c_str()) == ".m3u") {
            ctx->disc_paths = storm::parse_m3u_disc_paths(ctx->rom_path.c_str());
        }
        if (ctx->disc_paths.empty()) {
            ctx->disc_paths.push_back(ctx->rom_path);
        }
        ctx->disc_index = 0;
        ctx->disc_total = static_cast<unsigned>(ctx->disc_paths.size());
        ctx->disc_ejected = false;
    } else {
        fill_rom_info_from_buffer(
            ctx->rom_data.empty() ? nullptr : ctx->rom_data.data(),
            ctx->rom_data.size(),
            vname.c_str(),
            STORM_CORE_BRAND_NAME,
            &ctx->rom_info);
    }

    ctx->compiler.set_backend_profile_label(backend == STORM_CORE_PICODRIVE ? "PicoDrive DRC" : "Genesis Plus GX");
    ctx->compiler.reset_session_stats();
    sync_drc_telemetry(ctx);
    rebind_fastmem(ctx);
    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb,
                          ctx->cfg.rewind_interval);
    ctx->rewind.reset();
    ctx->audio_dsp.reset();
    ctx->video_pp.reset();
    rebuild_cheats_on_core(ctx);
    return 0;
}

static bool save_raw_state(StormMegaContext* ctx, std::vector<uint8_t>& out) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return false;
    if (ctx->is_non_68k_stub_rom) {
        out.assign(64, 0x5Au);
        return true;
    }
    std::lock_guard<std::mutex> lk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    size_t sz = (ctx->active_backend == STORM_CORE_TERADRIVE_X86)
        ? dbp_retro_serialize_size()
        : ((ctx->active_backend == STORM_CORE_PICODRIVE)
            ? pico_retro_serialize_size()
            : gpgx_retro_serialize_size());
    if (sz == 0) return false;
    out.resize(sz);
    return (ctx->active_backend == STORM_CORE_TERADRIVE_X86)
        ? dbp_retro_serialize(out.data(), sz)
        : ((ctx->active_backend == STORM_CORE_PICODRIVE)
            ? pico_retro_serialize(out.data(), sz)
            : gpgx_retro_serialize(out.data(), sz));
}

static bool load_raw_state(StormMegaContext* ctx, const uint8_t* data, size_t size) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || !data || size == 0) return false;
    if (ctx->is_non_68k_stub_rom) return size >= 64;
    std::lock_guard<std::mutex> lk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    return (ctx->active_backend == STORM_CORE_TERADRIVE_X86)
        ? dbp_retro_unserialize(data, size)
        : ((ctx->active_backend == STORM_CORE_PICODRIVE)
            ? pico_retro_unserialize(data, size)
            : gpgx_retro_unserialize(data, size));
}

static void run_single_core_frame(StormMegaContext* ctx, bool collect_audio, bool publish_video) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return;
    if (ctx->is_non_68k_stub_rom) {
        ctx->collect_audio = collect_audio;
        if (publish_video) render_safe_stub_frame(ctx);
        ctx->collect_audio = true;
        return;
    }
    std::lock_guard<std::mutex> lk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    ctx->collect_audio = collect_audio;
    ctx->publish_video = publish_video;

    if (ctx->active_backend == STORM_CORE_TERADRIVE_X86) {
        dbp_retro_run();
    } else if (ctx->active_backend == STORM_CORE_PICODRIVE) {
        if (ctx->rom_info.platform == STORM_PLATFORM_PICO || ctx->rom_info.platform == STORM_PLATFORM_BEENA) {
            uint32_t k = ctx->player_keys[0].load(std::memory_order_acquire);
            uint32_t newly = k & ~ctx->prev_pico_keys;
            ctx->prev_pico_keys = k;
            if (newly & STORM_KEY_PAGE_PREV) ctx->pico_page = std::max(0, ctx->pico_page - 1);
            if (newly & STORM_KEY_PAGE_NEXT) ctx->pico_page = std::min(7, ctx->pico_page + 1);
            const int max_y = std::clamp(ctx->fb_h.load(std::memory_order_relaxed) - 1, 191, 239);
            ctx->pico_pen_y = static_cast<int>(std::lround(ctx->pico_norm_y * static_cast<float>(max_y)));
            storm_pico_set_pico_state(ctx->pico_pen_x, ctx->pico_pen_y, max_y,
                                      ctx->pico_pen_pressed ? 1 : 0, ctx->pico_on_pad ? 1 : 0, ctx->pico_page);
        }
        pico_retro_run();
    } else {
        if (ctx->rom_info.platform == STORM_PLATFORM_PICO || ctx->rom_info.platform == STORM_PLATFORM_BEENA) {
            uint32_t k = ctx->player_keys[0].load(std::memory_order_acquire);
            uint32_t newly = k & ~ctx->prev_pico_keys;
            ctx->prev_pico_keys = k;
            if (newly & STORM_KEY_PAGE_PREV) ctx->pico_page = std::max(0, ctx->pico_page - 1);
            if (newly & STORM_KEY_PAGE_NEXT) ctx->pico_page = std::min(7, ctx->pico_page + 1);
            storm_gpgx_set_pico_page(ctx->pico_page);
        }
        storm_gpgx_set_arcade_inputs(
            ctx->player_keys[0].load(std::memory_order_acquire),
            ctx->player_keys[1].load(std::memory_order_acquire));
        gpgx_retro_run();
    }
    ctx->collect_audio = true;
    ctx->publish_video = true;
}

static void drain_netplay_rx(StormMegaContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::mutex> lk(ctx->net_demux_mu);
    storm::StormMpPacket pkt;
    while (ctx->netplay.poll_packet(pkt)) {
        if (pkt.channel == 0 && pkt.payload.size() >= 4) {
            ctx->net_input_q.push_back(std::move(pkt));
            if (ctx->net_input_q.size() > 512) ctx->net_input_q.pop_front();
        } else if (pkt.channel == 5 && pkt.payload.size() >= 4) {
            const uint16_t chunk_idx = static_cast<uint16_t>(pkt.payload[0]) |
                                       (static_cast<uint16_t>(pkt.payload[1]) << 8);
            const uint16_t chunk_tot = static_cast<uint16_t>(pkt.payload[2]) |
                                       (static_cast<uint16_t>(pkt.payload[3]) << 8);
            if (chunk_tot == 0 || chunk_tot > 256 || chunk_idx >= chunk_tot) continue;
            auto& asm_st = ctx->state_sync_rx;
            if (asm_st.frame != pkt.frame || asm_st.total_chunks != chunk_tot) {
                asm_st.frame = pkt.frame;
                asm_st.total_chunks = chunk_tot;
                asm_st.received_chunks = 0;
                asm_st.chunks.assign(chunk_tot, {});
            }
            if (asm_st.chunks[chunk_idx].empty()) {
                asm_st.chunks[chunk_idx].assign(pkt.payload.begin() + 4, pkt.payload.end());
                asm_st.received_chunks++;
            }
            if (asm_st.received_chunks == asm_st.total_chunks) {
                std::vector<uint8_t> combined;
                for (const auto& ch : asm_st.chunks) {
                    combined.insert(combined.end(), ch.begin(), ch.end());
                }
                ctx->ready_state_syncs.emplace_back(asm_st.frame, std::move(combined));
                if (ctx->ready_state_syncs.size() > 4) ctx->ready_state_syncs.pop_front();
                asm_st = {};
            }
        }
    }
}

} // namespace

extern "C" {

STORM_MEGA_API const char* storm_mega_version(void) {
    return STORM_MEGA_VERSION_STRING;
}

STORM_MEGA_API void storm_mega_get_default_config(StormMegaConfig* out_cfg) {
    if (!out_cfg) return;
    std::memset(out_cfg, 0, sizeof(*out_cfg));
    out_cfg->preferred_core = STORM_CORE_AUTO;
    out_cfg->region_override = STORM_REGION_AUTO;
    out_cfg->six_button_pad = 1;
    out_cfg->ym2413_fm_mode = 2; // Auto
    out_cfg->overclock_pct = 100;
    out_cfg->remove_sprite_limit = 0;
    out_cfg->color_correction_mode = STORM_COLOR_CORRECTION_DISABLED;
    out_cfg->lcd_ghosting = 0;
    out_cfg->video_filter = STORM_VIDEO_FILTER_NEAREST;
    out_cfg->audio_highpass_mode = STORM_AUDIO_HIGHPASS_REMOVE_DC;
    out_cfg->audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
    for (int i = 0; i < 6; ++i) out_cfg->channel_volumes[i] = 1.0f;
    out_cfg->master_volume = 1.0f;
    out_cfg->run_ahead_frames = 0;
    out_cfg->rewind_enabled = 1;
    out_cfg->rewind_buffer_mb = 16;
    out_cfg->rewind_interval = 1;
    out_cfg->skip_bios_intro = 0;
    out_cfg->dynamic_rate_control = 1;
    out_cfg->drc_max_skew = 0.005f;
    out_cfg->port_peripherals[0] = STORM_PERIPHERAL_AUTO;
    out_cfg->port_peripherals[1] = STORM_PERIPHERAL_AUTO;
}

STORM_MEGA_API StormMegaContext* storm_mega_create(void) {
    auto* ctx = new StormMegaContext();
    storm_mega_get_default_config(&ctx->cfg);
    ctx->cached_audio_cfg = make_audio_cfg(ctx->cfg);
    ctx->ra_state = storm::ra_create();
    ctx->compiler.configure(true, STORM_COMPILER_AUTO);
    sync_cached_option_strings(ctx);
    return ctx;
}

STORM_MEGA_API void storm_mega_destroy(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
    {
        std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
        unload_active_cores(ctx);
        if (ctx->ra_state) {
            storm::ra_destroy(ctx->ra_state);
            ctx->ra_state = nullptr;
        }
    }
    delete ctx;
}

STORM_MEGA_API void storm_mega_reset(StormMegaContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (!ctx->rom_loaded.load(std::memory_order_acquire)) return;
    if (!ctx->is_non_68k_stub_rom) {
        std::lock_guard<std::mutex> blk(g_backend_mu);
        ActiveLrGuard guard(ctx);
        if (ctx->active_backend == STORM_CORE_TERADRIVE_X86) dbp_retro_reset();
        else if (ctx->active_backend == STORM_CORE_PICODRIVE) pico_retro_reset();
        else gpgx_retro_reset();
    }
    ctx->rewind.reset();
    ctx->audio_dsp.clear_ring();
    ctx->video_pp.reset();
    rebind_fastmem(ctx);
    if (ctx->ra_state) storm_mega_ra_reset(ctx);
}

STORM_MEGA_API int storm_mega_set_config(StormMegaContext* ctx, const StormMegaConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->cfg = *cfg;
    ctx->cpu_overclock_pct = std::clamp(cfg->overclock_pct, 50, 400);
    ctx->cached_audio_cfg = make_audio_cfg(ctx->cfg);
    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb,
                          ctx->cfg.rewind_interval);
    sync_cached_option_strings(ctx);
    ctx->core_vars_dirty.store(true, std::memory_order_release);
    apply_controller_ports_locked(ctx);
    return 0;
}

STORM_MEGA_API int storm_mega_set_audio_config(StormMegaContext* ctx, const StormMegaAudioConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->cached_audio_cfg = *cfg;
    ctx->cfg.audio_highpass_mode = cfg->highpass_mode;
    ctx->cfg.audio_interp_mode = cfg->interp_mode;
    ctx->cfg.master_volume = cfg->master_volume;
    ctx->cfg.dynamic_rate_control = cfg->dynamic_rate_control;
    ctx->cfg.drc_max_skew = cfg->drc_max_skew;
    for (int i = 0; i < 6; ++i) ctx->cfg.channel_volumes[i] = cfg->channel_volumes[i];
    // Mirror channel volumes into core preamp percentages (YM2612=0, PSG=1, PCM=3, CDDA=5)
    ctx->fm_preamp_pct = std::clamp(static_cast<int>(std::lround(cfg->channel_volumes[0] * 100.0f)), 0, 200);
    ctx->psg_preamp_pct = std::clamp(static_cast<int>(std::lround(cfg->channel_volumes[1] * 150.0f)), 0, 200);
    ctx->pcm_vol_pct = std::clamp(static_cast<int>(std::lround(cfg->channel_volumes[3] * 100.0f)), 0, 200);
    ctx->cdda_vol_pct = std::clamp(static_cast<int>(std::lround(cfg->channel_volumes[5] * 100.0f)), 0, 200);
    sync_cached_option_strings(ctx);
    ctx->core_vars_dirty.store(true, std::memory_order_release);
    return 0;
}

STORM_MEGA_API void storm_mega_set_video_options(StormMegaContext* ctx, int blargg_ntsc, int interlaced_mode,
                                                 int lcd_filter, int lock_on_mode) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->blargg_ntsc = std::clamp(blargg_ntsc, 0, 4);
    ctx->interlaced_mode = interlaced_mode ? 1 : 0;
    ctx->lcd_filter = lcd_filter ? 1 : 0;
    ctx->lock_on_mode = std::clamp(lock_on_mode, 0, 3);
    ctx->core_vars_dirty.store(true, std::memory_order_release);
}

STORM_MEGA_API void storm_mega_set_audio_options(StormMegaContext* ctx, int ym2612_core, int ym2413_core, int lowpass_pct,
                                                 int fm_preamp_pct, int psg_preamp_pct, int cdda_vol_pct, int pcm_vol_pct) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->ym2612_core = std::clamp(ym2612_core, 0, 3);
    ctx->ym2413_core = std::clamp(ym2413_core, 0, 1);
    ctx->lowpass_pct = std::clamp(lowpass_pct, 0, 90);
    ctx->fm_preamp_pct = std::clamp(fm_preamp_pct, 0, 200);
    ctx->psg_preamp_pct = std::clamp(psg_preamp_pct, 0, 200);
    ctx->cdda_vol_pct = std::clamp(cdda_vol_pct, 0, 200);
    ctx->pcm_vol_pct = std::clamp(pcm_vol_pct, 0, 200);
    sync_cached_option_strings(ctx);
    ctx->core_vars_dirty.store(true, std::memory_order_release);
}

STORM_MEGA_API int storm_mega_get_color_correction_mode(const StormMegaContext* ctx) {
    if (!ctx) return STORM_COLOR_CORRECTION_DISABLED;
    return ctx->cfg.color_correction_mode;
}

STORM_MEGA_API void storm_mega_set_peripheral_port(StormMegaContext* ctx, int port, int peripheral_type) {
    if (!ctx || port < 0 || port > 1) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->cfg.port_peripherals[port] = std::clamp(peripheral_type,
                                                 static_cast<int>(STORM_PERIPHERAL_AUTO),
                                                 static_cast<int>(STORM_PERIPHERAL_TEAM_PLAYER));
    ctx->core_vars_dirty.store(true, std::memory_order_release);
    apply_controller_ports_locked(ctx);
}

STORM_MEGA_API int storm_mega_load_rom_file(StormMegaContext* ctx, const char* rom_path) {
    if (!ctx || !rom_path || !rom_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    unload_active_cores(ctx);
    ctx->rom_data.clear();
    ctx->rom_aux_data.clear();
    ctx->raw_archive_data.clear();
    ctx->rom_path = rom_path;

    std::string ext = storm::to_lower_ext(rom_path);
    if (storm::is_disc_extension(ext)) {
        ctx->is_disc_file = true;
        ctx->rom_virtual_name = rom_path;
        return init_core_with_loaded_rom(ctx);
    }

    ctx->is_disc_file = false;
    if (ext == ".zip") {
        std::string inner_name;
        if (!storm::extract_rom_from_zip(rom_path, ctx->rom_data, inner_name, &ctx->rom_aux_data)) return -1;
        std::string iext = storm::to_lower_ext(inner_name.c_str());
        ctx->rom_virtual_name = storm::is_sega_rom_ext(iext) ? (std::string(rom_path) + iext) : std::string(rom_path);
    } else if (ext == ".7z") {
        std::string inner_name;
        if (!storm::extract_rom_from_7z(rom_path, ctx->rom_data, inner_name, &ctx->rom_aux_data)) return -1;
        std::string iext = storm::to_lower_ext(inner_name.c_str());
        ctx->rom_virtual_name = storm::is_sega_rom_ext(iext) ? (std::string(rom_path) + iext) : std::string(rom_path);
    } else {
        if (!storm::read_file_bytes(rom_path, ctx->rom_data)) return -1;
        ctx->rom_virtual_name = rom_path;
    }
    return init_core_with_loaded_rom(ctx);
}

STORM_MEGA_API int storm_mega_load_rom_buffer(StormMegaContext* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    unload_active_cores(ctx);
    ctx->rom_aux_data.clear();
    ctx->raw_archive_data.clear();
    const auto* bytes = static_cast<const uint8_t*>(data);
    if (size <= 32u * 1024u * 1024u) {
        ctx->raw_archive_data.assign(bytes, bytes + size);
    }
    std::string vname = virtual_name ? virtual_name : "rom.md";
    std::string ext = storm::to_lower_ext(vname.c_str());

    if (ext == ".zip" || (size >= 4 && bytes[0] == 0x50 && bytes[1] == 0x4B && bytes[2] == 0x03 && bytes[3] == 0x04)) {
        std::string inner;
        if (!storm::extract_rom_from_zip_buffer(bytes, size, vname.c_str(), ctx->rom_data, inner, &ctx->rom_aux_data)) return -1;
        std::string iext = storm::to_lower_ext(inner.c_str());
        ctx->rom_virtual_name = storm::is_sega_rom_ext(iext) ? (vname + iext) : vname;
    } else if (ext == ".7z" || (size >= 6 && bytes[0] == 0x37 && bytes[1] == 0x7A && bytes[2] == 0xBC && bytes[3] == 0xAF)) {
        std::string inner;
        if (!storm::extract_rom_from_7z_buffer(bytes, size, vname.c_str(), ctx->rom_data, inner, &ctx->rom_aux_data)) return -1;
        std::string iext = storm::to_lower_ext(inner.c_str());
        ctx->rom_virtual_name = storm::is_sega_rom_ext(iext) ? (vname + iext) : vname;
    } else {
        ctx->rom_data.assign(bytes, bytes + size);
        ctx->rom_virtual_name = vname;
    }
    ctx->rom_path.clear();
    ctx->is_disc_file = false;
    return init_core_with_loaded_rom(ctx);
}

STORM_MEGA_API void storm_mega_unload_rom(StormMegaContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    unload_active_cores(ctx);
    ctx->rom_data.clear();
    ctx->rom_aux_data.clear();
    ctx->rom_path.clear();
    ctx->rom_virtual_name.clear();
    std::memset(&ctx->rom_info, 0, sizeof(ctx->rom_info));
}

STORM_MEGA_API int storm_mega_inspect_rom_file(const char* rom_path, StormMegaRomInfo* out_info) {
    if (!rom_path || !out_info) return -1;
    std::string ext = storm::to_lower_ext(rom_path);
    if (storm::is_disc_extension(ext)) {
        std::vector<uint8_t> head;
        uint64_t fsz = 0;
        if (!storm::read_disc_boot_header(rom_path, head, &fsz) && fsz == 0) {
            return -1;
        }
        fill_rom_info_from_buffer(head.empty() ? nullptr : head.data(), head.size(), rom_path, STORM_CORE_BRAND_NAME, out_info);
        if (fsz > 0) out_info->rom_size = static_cast<uint32_t>(fsz);
        if (out_info->platform != STORM_PLATFORM_MEGA_CD) {
            if (std::strcmp(out_info->region, "JPN") == 0 || std::strcmp(out_info->region, "EUR") == 0) {
                std::string low = rom_path;
                for (char& c : low) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
                out_info->platform = (low.find("sega cd") != std::string::npos) ? STORM_PLATFORM_SEGA_CD : STORM_PLATFORM_MEGA_CD;
            } else {
                out_info->platform = STORM_PLATFORM_SEGA_CD;
            }
        }
        out_info->hw_flags |= STORM_HW_CD;
        return 0;
    }

    std::vector<uint8_t> data;
    std::string vname = rom_path;
    if (ext == ".zip") {
        std::string inner;
        if (!storm::extract_rom_from_zip(rom_path, data, inner)) return -1;
        std::string iext = storm::to_lower_ext(inner.c_str());
        vname = storm::is_sega_rom_ext(iext) ? (std::string(rom_path) + iext) : std::string(rom_path);
    } else if (ext == ".7z") {
        std::string inner;
        if (!storm::extract_rom_from_7z(rom_path, data, inner)) return -1;
        std::string iext = storm::to_lower_ext(inner.c_str());
        vname = storm::is_sega_rom_ext(iext) ? (std::string(rom_path) + iext) : std::string(rom_path);
    } else {
        if (!storm::read_file_bytes(rom_path, data)) return -1;
    }
    fill_rom_info_from_buffer(data.data(), data.size(), vname.c_str(), STORM_CORE_BRAND_NAME, out_info);
    return (out_info->platform != STORM_PLATFORM_NONE) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormMegaRomInfo* out_info) {
    if (!data || size == 0 || !out_info) return -1;
    const auto* bytes = static_cast<const uint8_t*>(data);
    std::string ext = storm::to_lower_ext(virtual_name);
    if (ext == ".zip" || (size >= 4 && bytes[0] == 0x50 && bytes[1] == 0x4B && bytes[2] == 0x03 && bytes[3] == 0x04)) {
        std::vector<uint8_t> extracted;
        std::string inner;
        if (storm::extract_rom_from_zip_buffer(bytes, size, virtual_name, extracted, inner)) {
            fill_rom_info_from_buffer(extracted.data(), extracted.size(), virtual_name, STORM_CORE_BRAND_NAME, out_info);
            return (out_info->platform != STORM_PLATFORM_NONE) ? 0 : -1;
        }
    } else if (ext == ".7z" || (size >= 6 && bytes[0] == 0x37 && bytes[1] == 0x7A && bytes[2] == 0xBC && bytes[3] == 0xAF)) {
        std::vector<uint8_t> extracted;
        std::string inner;
        if (storm::extract_rom_from_7z_buffer(bytes, size, virtual_name, extracted, inner)) {
            fill_rom_info_from_buffer(extracted.data(), extracted.size(), virtual_name, STORM_CORE_BRAND_NAME, out_info);
            return (out_info->platform != STORM_PLATFORM_NONE) ? 0 : -1;
        }
    }
    fill_rom_info_from_buffer(bytes, size, virtual_name, STORM_CORE_BRAND_NAME, out_info);
    return (out_info->platform != STORM_PLATFORM_NONE) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_get_rom_info(const StormMegaContext* ctx, StormMegaRomInfo* out_info) {
    if (!ctx || !out_info || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    *out_info = ctx->rom_info;
    return 0;
}

STORM_MEGA_API int storm_mega_detect_platform(const uint8_t* data, size_t size, const char* name_hint) {
    return detect_platform_from_buffer(data, size, name_hint);
}

STORM_MEGA_API int storm_mega_apply_patch_file(StormMegaContext* ctx, const char* patch_path) {
    if (!ctx || !patch_path || ctx->rom_data.empty()) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::vector<uint8_t> patch;
    if (!storm::read_file_bytes(patch_path, patch)) return -1;
    std::vector<uint8_t> patched;
    if (!storm::apply_soft_patch(ctx->rom_data.data(), ctx->rom_data.size(), patch.data(), patch.size(), patched)) return -1;
    ctx->rom_data = std::move(patched);
    unload_active_cores(ctx);
    return init_core_with_loaded_rom(ctx);
}

STORM_MEGA_API int storm_mega_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                 const void* patch_data, size_t patch_size,
                                                 uint8_t** out_patched, size_t* out_size) {
    if (!rom_data || rom_size == 0 || !patch_data || patch_size == 0 || !out_patched || !out_size) return -1;
    std::vector<uint8_t> patched;
    if (!storm::apply_soft_patch(static_cast<const uint8_t*>(rom_data), rom_size,
                                 static_cast<const uint8_t*>(patch_data), patch_size, patched)) return -1;
    auto* buf = static_cast<uint8_t*>(std::malloc(patched.size()));
    if (!buf) return -1;
    std::memcpy(buf, patched.data(), patched.size());
    *out_patched = buf;
    *out_size = patched.size();
    return 0;
}

STORM_MEGA_API void storm_mega_free_buffer(void* ptr) {
    std::free(ptr);
}

STORM_MEGA_API void storm_mega_set_keys(StormMegaContext* ctx, uint32_t mask) {
    if (!ctx) return;
    ctx->player_keys[0].store(mask, std::memory_order_release);
}

STORM_MEGA_API void storm_mega_set_player_keys(StormMegaContext* ctx, int player_idx, uint32_t mask) {
    if (!ctx || player_idx < 0 || player_idx >= 4) return;
    ctx->player_keys[player_idx].store(mask, std::memory_order_release);
}

STORM_MEGA_API void storm_mega_set_pico_pen(StormMegaContext* ctx, float norm_x, float norm_y, int pressed, int on_pad) {
    if (!ctx) return;
    norm_x = std::clamp(norm_x, 0.0f, 1.0f);
    norm_y = std::clamp(norm_y, 0.0f, 1.0f);
    ctx->pico_norm_x = norm_x;
    ctx->pico_norm_y = norm_y;
    const int max_y = std::clamp(ctx->fb_h.load(std::memory_order_relaxed) - 1, 191, 239);
    ctx->pico_pen_x = static_cast<int>(norm_x * 319.0f + 0.5f);
    ctx->pico_pen_y = static_cast<int>(norm_y * static_cast<float>(max_y) + 0.5f);
    ctx->pico_pen_pressed = (pressed != 0);
    ctx->pico_on_pad = (on_pad != 0);
}

STORM_MEGA_API void storm_mega_pico_turn_page(StormMegaContext* ctx, int delta) {
    if (!ctx) return;
    ctx->pico_page = std::clamp(ctx->pico_page + delta, 0, 7);
}

STORM_MEGA_API void storm_mega_set_keyboard_key(StormMegaContext* ctx, int scancode, int pressed) {
    if (!ctx) return;
    int norm_code = scancode;
    if (norm_code >= 'A' && norm_code <= 'Z') {
        norm_code = norm_code - 'A' + 'a';
    }
    if (norm_code >= 0 && norm_code < RETROK_LAST) {
        ctx->sc3k_keys[static_cast<size_t>(norm_code)] = (pressed != 0);
    }
    if (ctx->active_backend == STORM_CORE_TERADRIVE_X86 && ctx->dbp_keyboard_cb.callback) {
        std::lock_guard<std::mutex> blk(g_backend_mu);
        ActiveLrGuard guard(ctx);
        if (norm_code == RETROK_COLON) {
            if (pressed) {
                ctx->dbp_keyboard_cb.callback(true, RETROK_LSHIFT, 0u, 0u);
                ctx->dbp_keyboard_cb.callback(true, RETROK_SEMICOLON, static_cast<uint32_t>(':'), 0u);
            } else {
                ctx->dbp_keyboard_cb.callback(false, RETROK_SEMICOLON, static_cast<uint32_t>(':'), 0u);
                if (!ctx->sc3k_keys[RETROK_LSHIFT]) {
                    ctx->dbp_keyboard_cb.callback(false, RETROK_LSHIFT, 0u, 0u);
                }
            }
            return;
        }
        uint32_t ch = (norm_code >= 32 && norm_code < 127) ? static_cast<uint32_t>(norm_code) : 0u;
        ctx->dbp_keyboard_cb.callback(pressed != 0, static_cast<unsigned>(norm_code), ch, 0u);
        return;
    }
    int pevb = translate_retrok_to_pevb(norm_code);
    if (pevb >= 0) {
        std::lock_guard<std::mutex> blk(g_backend_mu);
        storm_pico_set_keyboard_key(pevb, pressed ? 1 : 0);
    }
}

STORM_MEGA_API int storm_mega_cd_set_tray(StormMegaContext* ctx, int ejected) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::lock_guard<std::mutex> blk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    bool ej = (ejected != 0);
    bool ok = false;
    if (ctx->has_disk_ext_cb && ctx->disk_ext_cb.set_eject_state) {
        ok = ctx->disk_ext_cb.set_eject_state(ej);
    } else if (ctx->has_disk_cb && ctx->disk_cb.set_eject_state) {
        ok = ctx->disk_cb.set_eject_state(ej);
    }
    if (ok) ctx->disc_ejected = ej;
    return ok ? 0 : -1;
}

STORM_MEGA_API int storm_mega_cd_swap_disc(StormMegaContext* ctx, const char* disc_path) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || !disc_path || !disc_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::lock_guard<std::mutex> blk(g_backend_mu);
    ActiveLrGuard guard(ctx);

    // Check if disc_path is already registered in disc_paths (M3U or prior swap) for clean index persistence
    int existing_idx = -1;
    for (size_t i = 0; i < ctx->disc_paths.size(); ++i) {
        if (ctx->disc_paths[i] == disc_path) {
            existing_idx = static_cast<int>(i);
            break;
        }
    }

    auto do_swap = [&](auto& cb) -> bool {
        if (!cb.set_eject_state || !cb.set_image_index) return false;
        cb.set_eject_state(true);
        struct retro_game_info gi{};
        gi.path = disc_path;
        unsigned target_idx = 0;
        if (existing_idx >= 0 && cb.get_num_images && static_cast<unsigned>(existing_idx) < cb.get_num_images()) {
            target_idx = static_cast<unsigned>(existing_idx);
            if (cb.replace_image_index) cb.replace_image_index(target_idx, &gi);
            cb.set_image_index(target_idx);
            ctx->disc_index = target_idx;
            ctx->disc_total = cb.get_num_images();
        } else if (cb.add_image_index && cb.replace_image_index && cb.add_image_index()) {
            unsigned num = cb.get_num_images ? cb.get_num_images() : (ctx->disc_total + 1);
            target_idx = (num > 0) ? (num - 1) : 0;
            cb.replace_image_index(target_idx, &gi);
            cb.set_image_index(target_idx);
            ctx->disc_index = target_idx;
            ctx->disc_total = num;
            if (existing_idx < 0) ctx->disc_paths.push_back(disc_path);
        } else {
            cb.set_eject_state(false);
            return false;
        }
        cb.set_eject_state(false);
        ctx->disc_ejected = false;
        ctx->rom_path = disc_path;
        return true;
    };

    if (ctx->has_disk_ext_cb && do_swap(ctx->disk_ext_cb)) return 0;
    if (ctx->has_disk_cb && do_swap(ctx->disk_cb)) return 0;
    return -1;
}

STORM_MEGA_API int storm_mega_cd_get_disc_info(const StormMegaContext* ctx, int* out_ejected, int* out_index, int* out_total) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    if (out_ejected) *out_ejected = ctx->disc_ejected ? 1 : 0;
    if (out_index) *out_index = static_cast<int>(ctx->disc_index);
    if (out_total) *out_total = static_cast<int>(ctx->disc_total);
    return 0;
}

STORM_MEGA_API int storm_mega_run_frame(StormMegaContext* ctx) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);

    const bool measure_perf = (ctx->compiler_perf_sample_ctr++ & 0x3u) == 0u;
    const auto perf_t0 = measure_perf ? std::chrono::steady_clock::now() : std::chrono::steady_clock::time_point{};

    int run_ahead = std::clamp(ctx->cfg.run_ahead_frames, 0, 2);
    if (ctx->hardcore_mode || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86 ||
        ctx->rom_info.platform == STORM_PLATFORM_SEGA_CD ||
        ctx->rom_info.platform == STORM_PLATFORM_MEGA_CD) {
        run_ahead = 0;
    }

    if (run_ahead <= 0) {
        run_single_core_frame(ctx, true, true);
    } else {
        run_single_core_frame(ctx, true, false);
        if (save_raw_state(ctx, ctx->runahead_state)) {
            for (int r = 0; r < run_ahead; ++r) {
                const bool is_last = (r + 1 == run_ahead);
                run_single_core_frame(ctx, false, is_last);
            }
            load_raw_state(ctx, ctx->runahead_state.data(), ctx->runahead_state.size());
        } else {
            run_single_core_frame(ctx, false, true);
        }
    }

    // Rewind capture
    if (!ctx->hardcore_mode && ctx->rewind.should_capture_frame()) {
        if (save_raw_state(ctx, ctx->scratch_state)) {
            uint64_t blocks_scanned = 0;
            ctx->rewind.push_state(ctx->scratch_state.data(), ctx->scratch_state.size(),
                                   ctx->compiler.simd_active(), &blocks_scanned);
            if (blocks_scanned > 0) ctx->compiler.record_rewind_blocks(blocks_scanned);
        }
    }

    if (ctx->ra_state && !ctx->is_non_68k_stub_rom) {
        storm::ra_do_frame(ctx->ra_state, ctx);
    }

    if (measure_perf) {
        const double us = std::chrono::duration<double, std::micro>(std::chrono::steady_clock::now() - perf_t0).count();
        ctx->compiler.record_frame_time_us(us);
        sync_drc_telemetry(ctx);
    }
    return 0;
}

STORM_MEGA_API void storm_mega_set_fast_forward(StormMegaContext* ctx, float mult) {
    if (!ctx) return;
    if (!std::isfinite(mult)) mult = 1.0f;
    if (mult <= 0.0f) mult = 16.0f;
    if (ctx->hardcore_mode && mult < 1.0f) mult = 1.0f;
    // Supports 8-speed presets: 0.5x, 1x, 2x, 3x, 4x, 5x, 6x, MAX (up to 16x)
    const float clamped = std::clamp(mult, 0.25f, 16.0f);
    ctx->fast_forward.store(clamped, std::memory_order_release);
    ctx->audio_dsp.set_fast_forward_mult(clamped);
}

STORM_MEGA_API int storm_mega_get_video_info(const StormMegaContext* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    if (out_w) *out_w = ctx->fb_w.load(std::memory_order_acquire);
    if (out_h) *out_h = ctx->fb_h.load(std::memory_order_acquire);
    if (out_fps) *out_fps = ctx->video_fps.load(std::memory_order_acquire);
    return 0;
}

STORM_MEGA_API int storm_mega_get_raw_frame_rgba(const StormMegaContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) ||
        !ctx->has_published_frame.load(std::memory_order_acquire) || !out_ptr) return -1;
    auto* mut_ctx = const_cast<StormMegaContext*>(ctx);
    RawFrameSlot* slot = nullptr;
    mut_ctx->fb_ring.try_acquire_read(&slot);
    const RawFrameSlot& cur = slot ? *slot : ctx->fb_ring.current_read();
    if (cur.pixels.empty() || cur.w <= 0 || cur.h <= 0) return -1;
    *out_ptr = cur.pixels.data();
    if (out_w) *out_w = cur.w;
    if (out_h) *out_h = cur.h;
    ctx->compiler.record_zero_copy_frame();
    return 0;
}

STORM_MEGA_API int storm_mega_copy_frame(StormMegaContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || !dst) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    const uint32_t* src = nullptr;
    int w = 0, h = 0;
    if (storm_mega_get_raw_frame_rgba(ctx, &src, &w, &h) != 0 || !src || w <= 0 || h <= 0) return -1;
    if (dst_stride_px < w) dst_stride_px = w;

    const bool use_simd = ctx->compiler.simd_active();
    const bool is_handheld_lcd = (ctx->rom_info.platform == STORM_PLATFORM_GAME_GEAR ||
                                  ctx->rom_info.platform == STORM_PLATFORM_NOMAD);
    ctx->video_pp.process_frame(src, w, h, ctx->cfg.color_correction_mode, ctx->cfg.lcd_ghosting,
                                ctx->cfg.video_filter, is_handheld_lcd, dst, dst_stride_px, pixel_format, use_simd);
    if (use_simd) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_MEGA_API int storm_mega_read_audio(StormMegaContext* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_MEGA_API void storm_mega_set_audio_buffer_level(StormMegaContext* ctx, float fill_ratio) {
    if (!ctx) return;
    ctx->audio_dsp.set_external_fill_ratio(fill_ratio);
}

STORM_MEGA_API void storm_mega_set_rewind_active(StormMegaContext* ctx, int active) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode && active != 0) return;
    ctx->audio_dsp.set_rewind_active(active != 0);
}


STORM_MEGA_API void storm_mega_set_audio_latency_ms(StormMegaContext* ctx, int latency_ms) {
    (void)ctx;
    (void)latency_ms;
}


STORM_MEGA_API void storm_mega_set_audio_stereo_panorama(StormMegaContext* ctx, int level_0_to_12) {
    if (ctx) ctx->audio_dsp.set_stereo_panorama(level_0_to_12);
}

STORM_MEGA_API void storm_mega_flush_rewind_audio(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->audio_dsp.flush_rewind_audio();
}

STORM_MEGA_API int storm_mega_save_state_buffer(StormMegaContext* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::vector<uint8_t> buf;
    if (!save_raw_state(ctx, buf)) return -1;
    if (out_size) *out_size = buf.size();
    if (!dst) return 0;
    if (capacity < buf.size()) return -1;
    std::memcpy(dst, buf.data(), buf.size());
    return 0;
}

STORM_MEGA_API int storm_mega_load_state_buffer(StormMegaContext* ctx, const void* src, size_t size) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || !src || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    return load_raw_state(ctx, static_cast<const uint8_t*>(src), size) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_save_state_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::vector<uint8_t> buf;
    if (!save_raw_state(ctx, buf)) return -1;
    std::string resolved = resolve_save_path(ctx, path);
    return storm::write_stmc_file(resolved.c_str(), buf.data(), buf.size()) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_load_state_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::string resolved = resolve_save_path(ctx, path);
    std::vector<uint8_t> buf;
    int r = storm::read_stmc_file(resolved.c_str(), buf);
    if (r <= 0) return (r < 0) ? -2 : -1;
    return load_raw_state(ctx, buf.data(), buf.size()) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_save_sram_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::lock_guard<std::mutex> blk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    void* ptr = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_get_memory_data(RETRO_MEMORY_SAVE_RAM)
        : gpgx_retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_get_memory_size(RETRO_MEMORY_SAVE_RAM)
        : gpgx_retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!ptr || sz == 0) return -1;
    std::string resolved = resolve_save_path(ctx, path);
    if (!storm::write_file_atomic(resolved.c_str(), ptr, sz)) return -1;
    const auto* b = static_cast<const uint8_t*>(ptr);
    ctx->last_sram.assign(b, b + sz);
    ctx->sram_dirty = false;
    return 0;
}

STORM_MEGA_API int storm_mega_load_sram_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::string resolved = resolve_save_path(ctx, path);
    std::vector<uint8_t> sram_data;
    if (!storm::read_file_bytes(resolved.c_str(), sram_data)) return -1;
    std::lock_guard<std::mutex> blk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    void* ptr = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_get_memory_data(RETRO_MEMORY_SAVE_RAM)
        : gpgx_retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_get_memory_size(RETRO_MEMORY_SAVE_RAM)
        : gpgx_retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!ptr || sz == 0) return -1;
    size_t n = std::min(sz, sram_data.size());
    std::memcpy(ptr, sram_data.data(), n);
    const auto* b = static_cast<const uint8_t*>(ptr);
    ctx->last_sram.assign(b, b + sz);
    ctx->sram_dirty = false;
    return 0;
}

STORM_MEGA_API int storm_mega_is_sram_dirty(const StormMegaContext* ctx) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return 0;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::lock_guard<std::mutex> blk(g_backend_mu);
    ActiveLrGuard guard(const_cast<StormMegaContext*>(ctx));
    void* ptr = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_get_memory_data(RETRO_MEMORY_SAVE_RAM)
        : gpgx_retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t sz = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_get_memory_size(RETRO_MEMORY_SAVE_RAM)
        : gpgx_retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!ptr || sz == 0) return 0;
    if (ctx->last_sram.size() != sz) return 1;
    return std::memcmp(ctx->last_sram.data(), ptr, sz) != 0 ? 1 : 0;
}

STORM_MEGA_API int storm_mega_rewind_step(StormMegaContext* ctx) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::vector<uint8_t> state;
    if (!ctx->rewind.pop_state(state, ctx->compiler.simd_active())) return -1;
    if (!load_raw_state(ctx, state.data(), state.size())) return -1;
    return 0;
}

STORM_MEGA_API int storm_mega_rewind_available_frames(const StormMegaContext* ctx) {
    if (!ctx) return 0;
    return ctx->rewind.available_frames();
}

STORM_MEGA_API void storm_mega_cheats_clear(StormMegaContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->cheats.clear();
    rebuild_cheats_on_core(ctx);
}

STORM_MEGA_API int storm_mega_cheat_add(StormMegaContext* ctx, const char* name, const char* code, int enabled) {
    if (!ctx || !code) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode && enabled != 0) return STORM_ERR_HARDCORE_BLOCKED;
    CheatEntry entry;
    entry.name = name ? name : "Cheat";
    entry.raw_code = code;
    entry.enabled = (enabled != 0);
    entry.lines = storm::parse_and_normalize_cheat_lines(code, ctx->rom_info.platform);
    ctx->cheats.push_back(std::move(entry));
    rebuild_cheats_on_core(ctx);
    return 0;
}

STORM_MEGA_API size_t storm_mega_read_memory(const StormMegaContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86 || !dst || len == 0) return 0;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    void* ptr = nullptr;
    size_t sz = 0;
    int rc = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? storm_pico_get_memory(region, &ptr, &sz)
        : storm_gpgx_get_memory(region, &ptr, &sz);
    if (rc != 0 || !ptr || addr >= sz) return 0;
    size_t n = std::min(len, sz - static_cast<size_t>(addr));
    std::memcpy(dst, static_cast<const uint8_t*>(ptr) + addr, n);
    return n;
}

STORM_MEGA_API int storm_mega_write_memory(StormMegaContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86 || !src || len == 0) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    void* ptr = nullptr;
    size_t sz = 0;
    int rc = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? storm_pico_get_memory(region, &ptr, &sz)
        : storm_gpgx_get_memory(region, &ptr, &sz);
    if (rc != 0 || !ptr || addr >= sz) return -1;
    size_t n = std::min(len, sz - static_cast<size_t>(addr));
    std::memcpy(static_cast<uint8_t*>(ptr) + addr, src, n);
    return 0;
}

STORM_MEGA_API int storm_mega_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33) {
    if (!rom_path || !out_hash_33) return -1;
    storm::ensure_ra_cdreader_initialized();
    int console_id = platform_to_rc_console(platform);
    std::string ext = storm::to_lower_ext(rom_path);
    if (ext == ".zip") {
        std::vector<uint8_t> data;
        std::string vname;
        if (!storm::extract_rom_from_zip(rom_path, data, vname)) return -1;
        return rc_hash_generate_from_buffer(out_hash_33, console_id, data.data(), data.size()) ? 0 : -1;
    }
    if (ext == ".7z") {
        std::vector<uint8_t> data;
        std::string vname;
        if (!storm::extract_rom_from_7z(rom_path, data, vname)) return -1;
        return rc_hash_generate_from_buffer(out_hash_33, console_id, data.data(), data.size()) ? 0 : -1;
    }
    if (ext == ".m3u") {
        auto discs = storm::parse_m3u_disc_paths(rom_path);
        if (!discs.empty() && rc_hash_generate_from_file(out_hash_33, console_id, discs[0].c_str())) {
            return 0;
        }
    }
    if (rc_hash_generate_from_file(out_hash_33, console_id, rom_path)) return 0;
    std::vector<uint8_t> data;
    if (storm::read_file_bytes(rom_path, data)) {
        return rc_hash_generate_from_buffer(out_hash_33, console_id, data.data(), data.size()) ? 0 : -1;
    }
    return -1;
}

STORM_MEGA_API int storm_mega_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33) {
    if (!data || size == 0 || !out_hash_33) return -1;
    int console_id = platform_to_rc_console(platform);
    return rc_hash_generate_from_buffer(out_hash_33, console_id, static_cast<const uint8_t*>(data), size) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_get_loaded_ra_hash(const StormMegaContext* ctx, char* out_hash_33) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || !out_hash_33) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (!ctx->rom_data.empty()) {
        return storm_mega_compute_ra_hash_buffer(ctx->rom_data.data(), ctx->rom_data.size(),
                                                 ctx->rom_info.platform, out_hash_33);
    }
    if (!ctx->rom_path.empty()) {
        return storm_mega_compute_ra_hash(ctx->rom_path.c_str(), ctx->rom_info.platform, out_hash_33);
    }
    return -1;
}

STORM_MEGA_API void storm_mega_set_upscale(StormMegaContext* ctx, int scale_1_to_4, int upscale_mode) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->upscale_scale = std::clamp(scale_1_to_4, 1, 4);
    ctx->upscale_mode = std::clamp(upscale_mode, 0, static_cast<int>(STORM_UPSCALE_CRT_HD));
}

STORM_MEGA_API int storm_mega_get_upscaled_size(const StormMegaContext* ctx, int* out_w, int* out_h) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    int w = ctx->fb_w.load(std::memory_order_acquire);
    int h = ctx->fb_h.load(std::memory_order_acquire);
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (out_w) *out_w = w * s;
    if (out_h) *out_h = h * s;
    return 0;
}

STORM_MEGA_API int storm_mega_copy_upscaled_frame(StormMegaContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || !dst) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    const uint32_t* raw = nullptr;
    int rw = 0, rh = 0;
    if (storm_mega_get_raw_frame_rgba(ctx, &raw, &rw, &rh) != 0 || !raw || rw <= 0 || rh <= 0) return -1;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (s <= 1) {
        if (out_w) *out_w = rw;
        if (out_h) *out_h = rh;
        return storm_mega_copy_frame(ctx, dst, dst_stride_px, pixel_format);
    }
    int uw = rw * s, uh = rh * s;
    if (out_w) *out_w = uw;
    if (out_h) *out_h = uh;
    if (dst_stride_px < uw) dst_stride_px = uw;
    const bool use_simd = ctx->compiler.simd_active();
    const bool is_handheld_lcd = (ctx->rom_info.platform == STORM_PLATFORM_GAME_GEAR ||
                                  ctx->rom_info.platform == STORM_PLATFORM_NOMAD);
    ctx->pp_rgba_buf.resize(static_cast<size_t>(rw) * static_cast<size_t>(rh));
    ctx->video_pp.process_frame(raw, rw, rh, ctx->cfg.color_correction_mode, ctx->cfg.lcd_ghosting,
                                STORM_VIDEO_FILTER_NEAREST, is_handheld_lcd, ctx->pp_rgba_buf.data(), rw,
                                STORM_PIXEL_FORMAT_RGBA8888, use_simd);
    storm::upscale_rgba_frame_to(ctx->pp_rgba_buf.data(), rw, rh, s, ctx->upscale_mode,
                                 dst, dst_stride_px, pixel_format, use_simd, ctx->upscaled_rgba_buf);
    if (use_simd) ctx->compiler.record_simd_frame();
    return 0;
}

STORM_MEGA_API void storm_mega_set_performance(StormMegaContext* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->cpu_overclock_pct = std::clamp(cpu_overclock_pct, 50, 400);
    ctx->cfg.overclock_pct = ctx->cpu_overclock_pct;
    ctx->frame_skip = std::clamp(frame_skip, 0, 4);
    sync_cached_option_strings(ctx);
    ctx->core_vars_dirty.store(true, std::memory_order_release);
}

STORM_MEGA_API int storm_mega_mem_search_reset(StormMegaContext* ctx, int region, int value_size_bytes) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return 0;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    void* ptr = nullptr;
    size_t sz = 0;
    int rc = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? storm_pico_get_memory(region, &ptr, &sz)
        : storm_gpgx_get_memory(region, &ptr, &sz);
    if (rc != 0 || !ptr || sz == 0) return 0;
    ctx->mem_search.reset(region, value_size_bytes, static_cast<const uint8_t*>(ptr), sz);
    return ctx->mem_search.count();
}

STORM_MEGA_API int storm_mega_mem_search_filter(StormMegaContext* ctx, int cmp_op, uint32_t target_value) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return 0;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    void* ptr = nullptr;
    size_t sz = 0;
    int rc = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? storm_pico_get_memory(ctx->mem_search.region(), &ptr, &sz)
        : storm_gpgx_get_memory(ctx->mem_search.region(), &ptr, &sz);
    if (rc != 0 || !ptr || sz == 0) return 0;
    return ctx->mem_search.filter(cmp_op, target_value, static_cast<const uint8_t*>(ptr), sz);
}

STORM_MEGA_API int storm_mega_mem_search_get_results(const StormMegaContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86) return 0;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    void* ptr = nullptr;
    size_t sz = 0;
    int rc = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? storm_pico_get_memory(ctx->mem_search.region(), &ptr, &sz)
        : storm_gpgx_get_memory(ctx->mem_search.region(), &ptr, &sz);
    if (rc != 0 || !ptr || sz == 0) return 0;
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, static_cast<const uint8_t*>(ptr), sz);
}

STORM_MEGA_API void storm_mega_set_optimization_profile(StormMegaContext* ctx, int profile) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->optimization_profile = std::clamp(profile, static_cast<int>(STORM_OPT_LITE), static_cast<int>(STORM_OPT_HIGH_ACCURACY));
    switch (ctx->optimization_profile) {
        case STORM_OPT_LITE:
            ctx->cfg.audio_interp_mode = STORM_AUDIO_INTERP_LINEAR;
            ctx->compiler.configure(true, STORM_COMPILER_BALANCED);
            break;
        case STORM_OPT_PERFORMANCE:
            ctx->cfg.audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
            ctx->compiler.configure(true, STORM_COMPILER_PERFORMANCE);
            break;
        case STORM_OPT_HIGH_ACCURACY:
            ctx->cfg.audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
            ctx->compiler.configure(false, STORM_COMPILER_COMPATIBILITY);
            break;
        default:
            ctx->cfg.audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
            ctx->compiler.configure(true, STORM_COMPILER_AUTO);
            break;
    }
    ctx->cached_audio_cfg = make_audio_cfg(ctx->cfg);
    ctx->core_vars_dirty.store(true, std::memory_order_release);
}

STORM_MEGA_API void storm_mega_set_compiler_config(StormMegaContext* ctx, int enabled, int mode) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->compiler.configure(enabled != 0, mode);
    ctx->core_vars_dirty.store(true, std::memory_order_release);
    if (ctx->rom_loaded.load(std::memory_order_acquire)) {
        rebind_fastmem(ctx);
        sync_drc_telemetry(ctx);
    }
}

STORM_MEGA_API int storm_mega_resolve_compiler_mode(int mode) {
    if (mode == STORM_COMPILER_AUTO) {
        bool hw_simd = false;
        storm::StormCompiler::detect_simd_backend(&hw_simd);
        return hw_simd ? STORM_COMPILER_ULTRA : STORM_COMPILER_BALANCED;
    }
    return std::clamp(mode, static_cast<int>(STORM_COMPILER_COMPATIBILITY), static_cast<int>(STORM_COMPILER_ULTRA));
}

STORM_MEGA_API int storm_mega_get_compiler_stats(const StormMegaContext* ctx, StormMegaCompilerStats* out_stats) {
    if (!out_stats) return -1;
    if (!ctx) {
        storm::StormCompiler::fill_static_capabilities(out_stats);
        return 0;
    }
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    sync_drc_telemetry(const_cast<StormMegaContext*>(ctx));
    ctx->compiler.fill_stats(out_stats, ctx->rom_loaded.load(std::memory_order_acquire) && ctx->compiler.enabled());
    return 0;
}

STORM_MEGA_API int storm_mega_set_hardcore_mode(StormMegaContext* ctx, int enabled) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    const bool want = (enabled != 0);
    if (want == ctx->hardcore_mode) return 0;
    ctx->hardcore_mode = want;
    if (want) {
        ctx->rewind.configure(false, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
        ctx->rewind.reset();
        ctx->audio_dsp.set_rewind_active(false);
        ctx->cheats.clear();
        if (ctx->rom_loaded.load(std::memory_order_acquire)) {
            rebuild_cheats_on_core(ctx);
            storm_mega_reset(ctx);
        }
        return 1;
    } else {
        ctx->rewind.configure(ctx->cfg.rewind_enabled != 0, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
        return 0;
    }
}

STORM_MEGA_API int storm_mega_get_hardcore_mode(const StormMegaContext* ctx) {
    return (ctx && ctx->hardcore_mode) ? 1 : 0;
}

/* ==================== Step B2 Netplay & SIMD C API ==================== */

STORM_MEGA_API int storm_mega_netplay_start_local(StormMegaContext* ctx, const char* game_title) {
    if (!ctx) return -1;
    return ctx->netplay.start_local_loopback("STORM MEGA", game_title ? game_title : "") ? 0 : -1;
}

STORM_MEGA_API int storm_mega_netplay_start_lan_host(StormMegaContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54325 : tcp_port;
    return ctx->netplay.start_lan_host("STORM MEGA", game_title ? game_title : "", room_name ? room_name : "", port) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_netplay_start_lan_client(StormMegaContext* ctx, const char* host_ip, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54325 : tcp_port;
    return ctx->netplay.start_lan_client(host_ip ? host_ip : "127.0.0.1", port) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_netplay_start_internet(StormMegaContext* ctx, int mode, const char* room_code, int player_slot,
                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data) {
    if (!ctx) return -1;
    storm::StormNetplayTransport::RelaySendFn fn = nullptr;
    if (relay_cb) {
        fn = [relay_cb, user_data](const std::string& code, const storm::StormMpPacket& pkt) -> bool {
            const uint8_t* ptr = pkt.payload.empty() ? nullptr : pkt.payload.data();
            const uint16_t len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), 60000u));
            return relay_cb(code.c_str(), pkt.frame, pkt.channel, pkt.player_slot, pkt.flags, ptr, len, user_data) != 0;
        };
    }
    return ctx->netplay.start_internet_room(mode, room_code ? room_code : "", player_slot,
                                            "STORM MEGA", game_title ? game_title : "", std::move(fn)) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    if (!out_rooms || max_rooms <= 0) return 0;
    auto rooms = storm::StormNetplayTransport::discover_lan_rooms(timeout_ms);
    const int n = static_cast<int>(std::min<size_t>(rooms.size(), static_cast<size_t>(max_rooms)));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_rooms[i], 0, sizeof(StormNetplayLanRoom));
        std::snprintf(out_rooms[i].host_ip, sizeof(out_rooms[i].host_ip), "%s", rooms[i].host_ip.c_str());
        out_rooms[i].port = rooms[i].port;
        std::snprintf(out_rooms[i].room_name, sizeof(out_rooms[i].room_name), "%s", rooms[i].room_name.c_str());
        std::snprintf(out_rooms[i].emulator, sizeof(out_rooms[i].emulator), "%s", rooms[i].emulator.c_str());
        std::snprintf(out_rooms[i].game_title, sizeof(out_rooms[i].game_title), "%s", rooms[i].game_title.c_str());
        out_rooms[i].player_count = rooms[i].player_count;
    }
    return n;
}

STORM_MEGA_API int storm_mega_netplay_push_relay_packet(StormMegaContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{};
    pkt.frame = frame;
    pkt.channel = channel;
    pkt.player_slot = player_slot;
    pkt.flags = flags;
    if (payload && payload_len > 0) {
        pkt.payload.assign(payload, payload + payload_len);
    }
    ctx->netplay.push_incoming_relay_packet(pkt);
    return 0;
}

STORM_MEGA_API int storm_mega_netplay_get_status(const StormMegaContext* ctx, StormNetplayStatus* out_status) {
    if (!ctx || !out_status) return -1;
    storm::StormMpStatus st = ctx->netplay.get_status();
    std::memset(out_status, 0, sizeof(StormNetplayStatus));
    out_status->mode = st.mode;
    out_status->active = st.active ? 1 : 0;
    out_status->connected = st.connected ? 1 : 0;
    out_status->player_slot = st.player_slot;
    out_status->player_count = st.player_count;
    out_status->ping_ms = st.ping_ms;
    out_status->tx_packets = st.tx_packets;
    out_status->rx_packets = st.rx_packets;
    std::snprintf(out_status->room_code, sizeof(out_status->room_code), "%s", st.room_code.c_str());
    std::snprintf(out_status->status_text, sizeof(out_status->status_text), "%s", st.status_text.c_str());
    return 0;
}

STORM_MEGA_API void storm_mega_netplay_stop(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
    std::lock_guard<std::mutex> lk(ctx->net_demux_mu);
    ctx->net_input_q.clear();
    ctx->ready_state_syncs.clear();
    ctx->state_sync_rx = {};
}

STORM_MEGA_API int storm_mega_netplay_send_input(StormMegaContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    if (!ctx) return -1;
    return ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_netplay_poll_input(StormMegaContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx) return 0;
    drain_netplay_rx(ctx);
    std::lock_guard<std::mutex> lk(ctx->net_demux_mu);
    if (ctx->net_input_q.empty()) return 0;
    storm::StormMpPacket pkt = std::move(ctx->net_input_q.front());
    ctx->net_input_q.pop_front();
    if (out_frame) *out_frame = pkt.frame;
    if (out_player_slot) *out_player_slot = pkt.player_slot;
    if (out_pad_mask) {
        *out_pad_mask = static_cast<uint32_t>(pkt.payload[0]) |
                        (static_cast<uint32_t>(pkt.payload[1]) << 8) |
                        (static_cast<uint32_t>(pkt.payload[2]) << 16) |
                        (static_cast<uint32_t>(pkt.payload[3]) << 24);
    }
    return 1;
}

STORM_MEGA_API int storm_mega_netplay_send_state_sync(StormMegaContext* ctx, uint32_t frame) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return -1;
    std::vector<uint8_t> raw;
    {
        std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
        if (!save_raw_state(ctx, raw) || raw.empty()) return -1;
    }
    uLongf comp_bound = compressBound(static_cast<uLong>(raw.size()));
    std::vector<uint8_t> blob(8 + comp_bound);
    const uint32_t raw_sz = static_cast<uint32_t>(raw.size());
    const uint32_t crc = storm::calc_crc32(raw.data(), raw.size());
    blob[0] = static_cast<uint8_t>(raw_sz & 0xFFu);
    blob[1] = static_cast<uint8_t>((raw_sz >> 8) & 0xFFu);
    blob[2] = static_cast<uint8_t>((raw_sz >> 16) & 0xFFu);
    blob[3] = static_cast<uint8_t>((raw_sz >> 24) & 0xFFu);
    blob[4] = static_cast<uint8_t>(crc & 0xFFu);
    blob[5] = static_cast<uint8_t>((crc >> 8) & 0xFFu);
    blob[6] = static_cast<uint8_t>((crc >> 16) & 0xFFu);
    blob[7] = static_cast<uint8_t>((crc >> 24) & 0xFFu);
    uLongf comp_sz = comp_bound;
    if (compress2(blob.data() + 8, &comp_sz, raw.data(), static_cast<uLong>(raw.size()), Z_BEST_SPEED) != Z_OK) {
        return -1;
    }
    blob.resize(8 + static_cast<size_t>(comp_sz));

    constexpr size_t kChunkMax = 56000u;
    const uint16_t total_chunks = static_cast<uint16_t>((blob.size() + kChunkMax - 1u) / kChunkMax);
    if (total_chunks == 0 || total_chunks > 256) return -1;
    for (uint16_t ci = 0; ci < total_chunks; ++ci) {
        const size_t off = static_cast<size_t>(ci) * kChunkMax;
        const size_t len = std::min(kChunkMax, blob.size() - off);
        storm::StormMpPacket pkt{};
        pkt.frame = frame;
        pkt.channel = 5;
        pkt.player_slot = 0;
        pkt.flags = (ci + 1 == total_chunks) ? 1u : 0u;
        pkt.payload.resize(4 + len);
        pkt.payload[0] = static_cast<uint8_t>(ci & 0xFFu);
        pkt.payload[1] = static_cast<uint8_t>((ci >> 8) & 0xFFu);
        pkt.payload[2] = static_cast<uint8_t>(total_chunks & 0xFFu);
        pkt.payload[3] = static_cast<uint8_t>((total_chunks >> 8) & 0xFFu);
        std::memcpy(pkt.payload.data() + 4, blob.data() + off, len);
        if (!ctx->netplay.send_packet(pkt)) return -1;
    }
    return 0;
}

STORM_MEGA_API int storm_mega_netplay_poll_state_sync(StormMegaContext* ctx, uint32_t* out_frame) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire)) return 0;
    drain_netplay_rx(ctx);
    std::pair<uint32_t, std::vector<uint8_t>> item;
    {
        std::lock_guard<std::mutex> lk(ctx->net_demux_mu);
        if (ctx->ready_state_syncs.empty()) return 0;
        item = std::move(ctx->ready_state_syncs.front());
        ctx->ready_state_syncs.pop_front();
    }
    const auto& blob = item.second;
    if (blob.size() <= 8) return -1;
    const uint32_t raw_sz = static_cast<uint32_t>(blob[0]) |
                            (static_cast<uint32_t>(blob[1]) << 8) |
                            (static_cast<uint32_t>(blob[2]) << 16) |
                            (static_cast<uint32_t>(blob[3]) << 24);
    const uint32_t exp_crc = static_cast<uint32_t>(blob[4]) |
                             (static_cast<uint32_t>(blob[5]) << 8) |
                             (static_cast<uint32_t>(blob[6]) << 16) |
                             (static_cast<uint32_t>(blob[7]) << 24);
    if (raw_sz == 0 || raw_sz > 32u * 1024u * 1024u) return -1;
    std::vector<uint8_t> raw(raw_sz);
    uLongf dst_len = raw_sz;
    if (uncompress(raw.data(), &dst_len, blob.data() + 8, static_cast<uLong>(blob.size() - 8)) != Z_OK ||
        dst_len != raw_sz) {
        return -1;
    }
    if (storm::calc_crc32(raw.data(), raw.size()) != exp_crc) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (!load_raw_state(ctx, raw.data(), raw.size())) return -1;
    if (out_frame) *out_frame = item.first;
    return 1;
}

STORM_MEGA_API int storm_mega_netplay_set_relay_info(StormMegaContext* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_MEGA_API int storm_mega_netplay_poll_outbound(StormMegaContext* ctx, uint32_t* out_frame, uint16_t* out_channel,
                                                    uint8_t* out_player_slot, uint8_t* out_flags,
                                                    uint8_t* out_payload, uint16_t max_payload_len, uint16_t* out_payload_len) {
    if (!ctx) return 0;
    storm::StormMpPacket pkt{};
    if (!ctx->netplay.poll_outbound_packet(pkt)) return 0;
    if (out_frame) *out_frame = pkt.frame;
    if (out_channel) *out_channel = pkt.channel;
    if (out_player_slot) *out_player_slot = pkt.player_slot;
    if (out_flags) *out_flags = pkt.flags;
    const uint16_t copy_len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), max_payload_len));
    if (out_payload && copy_len > 0) {
        std::memcpy(out_payload, pkt.payload.data(), copy_len);
    }
    if (out_payload_len) *out_payload_len = copy_len;
    return 1;
}

STORM_MEGA_API const char* storm_mega_b2_detect_simd(int* out_hw_simd) {
    bool hw = false;
    const char* name = storm::StormCompiler::detect_simd_backend(&hw);
    if (out_hw_simd) *out_hw_simd = hw ? 1 : 0;
    return name;
}

STORM_MEGA_API void storm_mega_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd) {
    storm::StormCompiler::swizzle_rgba_to_bgra(src, dst, count, use_simd != 0);
}

STORM_MEGA_API void storm_mega_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd) {
    std::vector<uint32_t> scratch;
    storm::upscale_rgba_frame_to(src, sw, sh, scale, STORM_UPSCALE_NONE, dst, dst_stride_px,
                                 STORM_PIXEL_FORMAT_RGBA8888, use_simd != 0, scratch);
}

} // extern "C"

namespace storm {

StormRaState* ra_state_from_ctx(const StormMegaContext* ctx) {
    return ctx ? ctx->ra_state : nullptr;
}

std::recursive_mutex& core_mutex_from_ctx(const StormMegaContext* ctx) {
    return ctx->core_mu;
}

bool is_hardcore_from_ctx(const StormMegaContext* ctx) {
    return ctx ? ctx->hardcore_mode : false;
}

uint32_t ra_peek_core_memory(const StormMegaContext* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    if (!ctx || !ctx->rom_loaded.load(std::memory_order_acquire) || ctx->is_non_68k_stub_rom || ctx->active_backend == STORM_CORE_TERADRIVE_X86 || !buffer || num_bytes == 0) return 0;
    std::memset(buffer, 0, num_bytes);

    auto read_region = [&](int reg, uint32_t off, uint32_t max_bytes) -> uint32_t {
        void* ptr = nullptr;
        size_t sz = 0;
        int rc = (ctx->active_backend == STORM_CORE_PICODRIVE)
            ? storm_pico_get_memory(reg, &ptr, &sz)
            : storm_gpgx_get_memory(reg, &ptr, &sz);
        if (rc != 0 || !ptr || off >= sz) return 0;
        uint32_t avail = static_cast<uint32_t>(std::min<size_t>(sz - off, max_bytes));
        std::memcpy(buffer, static_cast<const uint8_t*>(ptr) + off, avail);
        return avail;
    };

    const int plat = ctx->rom_info.platform;
    if (plat == STORM_PLATFORM_SEGA_32X) {
        if (address < 0x010000u) return read_region(STORM_MEM_WRAM, address, num_bytes);
        if (address < 0x050000u) return read_region(STORM_MEM_32X_SDRAM, address - 0x010000u, num_bytes);
        return 0;
    }
    if (plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD) {
        if (address < 0x010000u) return read_region(STORM_MEM_WRAM, address, num_bytes);
        if (address < 0x090000u) return read_region(STORM_MEM_CD_PRG_RAM, address - 0x010000u, num_bytes);
        if (address < 0x0B0000u) return read_region(STORM_MEM_CD_WORD_RAM, address - 0x090000u, num_bytes);
        return 0;
    }
    if (is_8bit_sega_platform(plat)) {
        if (address < 0x2000u) return read_region(STORM_MEM_WRAM, address, num_bytes);
        if (address < 0xA000u) return read_region(STORM_MEM_CART_RAM, address - 0x2000u, num_bytes);
        return 0;
    }

    // Mega Drive / Genesis / Pico / Nomad / Arcade
    if (address < 0x010000u) return read_region(STORM_MEM_WRAM, address, num_bytes);
    if (address < 0x020000u) return read_region(STORM_MEM_CART_RAM, address - 0x010000u, num_bytes);
    return 0;
}

} // namespace storm
