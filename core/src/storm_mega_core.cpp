#include "storm_mega_core.h"
#include "storm_internal.hpp"
#include "storm_gpgx_bridge.h"
#include "storm_pico_bridge.h"

extern "C" {
#include "libretro.h"
#include "rc_consoles.h"
#include "rc_hash.h"
#include "zlib.h"
#include "libchdr/chd.h"
}

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cctype>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <mutex>
#include <string>
#include <vector>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#endif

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
}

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

static FILE* storm_fopen_utf8(const char* path, const char* mode) {
    if (!path || !path[0] || !mode) return nullptr;
#ifdef _WIN32
    int wlen = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    int mlen = MultiByteToWideChar(CP_UTF8, 0, mode, -1, nullptr, 0);
    if (wlen > 0 && mlen > 0) {
        std::wstring wpath(static_cast<size_t>(wlen), L'\0');
        std::wstring wmode(static_cast<size_t>(mlen), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wpath[0], wlen);
        MultiByteToWideChar(CP_UTF8, 0, mode, -1, &wmode[0], mlen);
        FILE* f = _wfopen(wpath.c_str(), wmode.c_str());
        if (f) return f;
    }
#endif
    return std::fopen(path, mode);
}

static std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    std::string ext = s.substr(dot);
    for (char& c : ext) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return ext;
}

static std::string extract_dir_part(const std::string& path) {
    auto pos = path.find_last_of("/\\");
    return (pos == std::string::npos) ? std::string(".") : path.substr(0, pos);
}

static std::string extract_stem_part(const std::string& path) {
    auto slash = path.find_last_of("/\\");
    std::string base = (slash == std::string::npos) ? path : path.substr(slash + 1);
    auto dot = base.rfind('.');
    return (dot == std::string::npos) ? base : base.substr(0, dot);
}

static bool read_file_bytes(const char* path, std::vector<uint8_t>& out) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    if (sz <= 0) {
        std::fclose(f);
        return false;
    }
    std::fseek(f, 0, SEEK_SET);
    out.resize(static_cast<size_t>(sz));
    size_t got = std::fread(out.data(), 1, out.size(), f);
    std::fclose(f);
    out.resize(got);
    return got > 0;
}

static bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data) return false;
    FILE* f = storm_fopen_utf8(path, "wb");
    if (!f) return false;
    size_t wrote = std::fwrite(data, 1, size, f);
    std::fclose(f);
    return wrote == size;
}

static uint16_t read_le16(const uint8_t* p) {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

static uint32_t read_le32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

static bool is_sega_rom_ext(const std::string& ext) {
    return ext == ".md" || ext == ".gen" || ext == ".smd" || ext == ".bin" ||
           ext == ".32x" || ext == ".sms" || ext == ".gg" || ext == ".sg" ||
           ext == ".sc" || ext == ".pico" || ext == ".bna";
}

// Lightweight ZIP extractor using storm_zlib for .zip ROMs
static bool extract_rom_from_zip(const char* path, std::vector<uint8_t>& out, std::string& out_name) {
    std::vector<uint8_t> zip;
    if (!read_file_bytes(path, zip) || zip.size() < 22) return false;

    // Locate End of Central Directory (PK\x05\x06)
    size_t eocd = std::string::npos;
    size_t min_off = (zip.size() > 65557) ? (zip.size() - 65557) : 0;
    for (size_t i = zip.size() - 22; i >= min_off; --i) {
        if (zip[i] == 0x50 && zip[i + 1] == 0x4B && zip[i + 2] == 0x05 && zip[i + 3] == 0x06) {
            eocd = i;
            break;
        }
        if (i == 0) break;
    }
    if (eocd == std::string::npos) return false;

    uint16_t entries = read_le16(&zip[eocd + 10]);
    uint32_t cd_off = read_le32(&zip[eocd + 16]);
    size_t pos = cd_off;
    for (uint16_t idx = 0; idx < entries && pos + 46 <= zip.size(); ++idx) {
        if (zip[pos] != 0x50 || zip[pos + 1] != 0x4B || zip[pos + 2] != 0x01 || zip[pos + 3] != 0x02) break;
        uint16_t method = read_le16(&zip[pos + 10]);
        uint32_t comp_sz = read_le32(&zip[pos + 20]);
        uint32_t uncomp_sz = read_le32(&zip[pos + 24]);
        uint16_t fn_len = read_le16(&zip[pos + 28]);
        uint16_t ex_len = read_le16(&zip[pos + 30]);
        uint16_t cm_len = read_le16(&zip[pos + 32]);
        uint32_t lfh_off = read_le32(&zip[pos + 42]);
        if (pos + 46 + fn_len > zip.size()) break;
        std::string fname(reinterpret_cast<const char*>(&zip[pos + 46]), fn_len);
        pos += 46 + fn_len + ex_len + cm_len;

        std::string fext = to_lower_ext(fname.c_str());
        if (!is_sega_rom_ext(fext) && fext != ".rom") continue;
        if (lfh_off + 30 > zip.size()) continue;
        if (zip[lfh_off] != 0x50 || zip[lfh_off + 1] != 0x4B || zip[lfh_off + 2] != 0x03 || zip[lfh_off + 3] != 0x04) continue;
        uint16_t l_fn = read_le16(&zip[lfh_off + 26]);
        uint16_t l_ex = read_le16(&zip[lfh_off + 28]);
        size_t data_off = static_cast<size_t>(lfh_off) + 30 + l_fn + l_ex;
        if (data_off + comp_sz > zip.size() || uncomp_sz == 0 || uncomp_sz > 64u * 1024u * 1024u) continue;

        if (method == 0) {
            out.assign(zip.begin() + data_off, zip.begin() + data_off + uncomp_sz);
            out_name = fname;
            return true;
        } else if (method == 8) {
            out.resize(uncomp_sz);
            z_stream zs{};
            zs.next_in = const_cast<Bytef*>(&zip[data_off]);
            zs.avail_in = static_cast<uInt>(comp_sz);
            zs.next_out = out.data();
            zs.avail_out = static_cast<uInt>(uncomp_sz);
            if (inflateInit2(&zs, -MAX_WBITS) == Z_OK) {
                int rc = inflate(&zs, Z_FINISH);
                inflateEnd(&zs);
                if (rc == Z_STREAM_END || zs.total_out == uncomp_sz) {
                    out.resize(zs.total_out);
                    out_name = fname;
                    return true;
                }
            }
            out.clear();
        }
    }
    return false;
}

static bool is_disc_extension(const std::string& ext) {
    return ext == ".chd" || ext == ".cue" || ext == ".iso" || ext == ".m3u";
}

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

static int detect_platform_from_buffer(const uint8_t* data, size_t size, const char* name_hint) {
    std::string ext = to_lower_ext(name_hint);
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

    if (ext == ".32x") return STORM_PLATFORM_SEGA_32X;
    if (ext == ".chd" || ext == ".cue" || ext == ".iso" || ext == ".m3u") return STORM_PLATFORM_SEGA_CD;
    if (ext == ".bna") return STORM_PLATFORM_BEENA;
    if (ext == ".pico") return STORM_PLATFORM_PICO;
    if (ext == ".gg") return STORM_PLATFORM_GAME_GEAR;
    if (ext == ".sg") return STORM_PLATFORM_SG_1000;
    if (ext == ".sc") return STORM_PLATFORM_SC_3000;
    if (ext == ".sms") return STORM_PLATFORM_MASTER_SYSTEM;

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
    if (ext == ".zip" || ext == ".rom") return STORM_PLATFORM_MEGA_TECH;
    return STORM_PLATFORM_NONE;
}

static void compute_md5_hex(const uint8_t* data, size_t size, char out_hex[33]) {
    // Use rcheevos rc_hash_generate_from_buffer for whole-file / console MD5, or fallback
    if (!data || size == 0) {
        std::memset(out_hex, '0', 32);
        out_hex[32] = '\0';
        return;
    }
    if (rc_hash_generate_from_buffer(out_hex, RC_CONSOLE_MEGA_DRIVE, data, size) != 0) {
        return;
    }
    // Fallback deterministic FNV-128 hex if rc_hash fails on synthetic tiny buffer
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

    if (data && size >= 0x200 &&
        (plat == STORM_PLATFORM_GENESIS || plat == STORM_PLATFORM_MEGA_DRIVE ||
         plat == STORM_PLATFORM_SEGA_32X || plat == STORM_PLATFORM_PICO ||
         plat == STORM_PLATFORM_BEENA || plat == STORM_PLATFORM_NOMAD ||
         plat == STORM_PLATFORM_TERADRIVE || plat == STORM_PLATFORM_SEGA_CD ||
         plat == STORM_PLATFORM_MEGA_CD || plat == STORM_PLATFORM_SYSTEM_C ||
         plat == STORM_PLATFORM_SYSTEM_C2 || plat == STORM_PLATFORM_MEGA_TECH ||
         plat == STORM_PLATFORM_MEGA_PLAY)) {
        size_t hdr_base = ((plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD) && size >= 0x210 &&
                           contains_ascii_ci(data, size, 0x000, "SEGADISCSYSTEM")) ? 0x100 : 0x100;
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

            // Check peripherals at 0x190..0x19F ('6' for 6-button, 'M' for mouse, 'G' for Menacer)
            for (size_t i = 0x190; i < 0x1A0 && i < size; ++i) {
                if (data[i] == '6') out->hw_flags |= STORM_HW_6BTN;
                if (data[i] == 'M') out->hw_flags |= STORM_HW_MOUSE;
                if (data[i] == 'G') out->hw_flags |= STORM_HW_LIGHTGUN;
            }
            if (size >= 0x1B2 && data[0x1B0] == 'R' && data[0x1B1] == 'A') {
                out->hw_flags |= STORM_HW_SRAM;
            }
            if (contains_ascii_ci(data, size, 0x100, "SVP") ||
                (code.find("MK-1229") != std::string::npos)) {
                out->hw_flags |= STORM_HW_SVP;
            }
        }
    } else if (plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD) {
        std::snprintf(out->region, sizeof(out->region), "WW");
        out->hw_flags |= STORM_HW_CD | STORM_HW_6BTN;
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
        std::string stem = extract_stem_part(name_hint);
        std::snprintf(out->title, sizeof(out->title), "%s", stem.c_str());
    }

    if (plat == STORM_PLATFORM_SEGA_32X) out->hw_flags |= STORM_HW_32X | STORM_HW_6BTN;
    if (plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD) out->hw_flags |= STORM_HW_CD;
    if (plat == STORM_PLATFORM_PICO || plat == STORM_PLATFORM_BEENA) out->hw_flags |= STORM_HW_PICO_PEN;
    if (plat == STORM_PLATFORM_SC_3000) out->hw_flags |= STORM_HW_KEYBOARD;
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

static int32_t read_le_i32(const uint8_t* p, int sz) {
    if (sz == 1) return p[0];
    if (sz == 2) return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
    return static_cast<int32_t>(read_le32(p));
}

} // namespace

struct StormMegaContext {
    mutable std::recursive_mutex core_mu;

    StormMegaConfig cfg{};
    StormMegaAudioConfig cached_audio_cfg{};
    StormMegaRomInfo rom_info{};

    std::vector<uint8_t> rom_data;
    std::string rom_path;
    std::string rom_virtual_name;
    std::string system_dir;
    std::string save_dir;

    bool rom_loaded = false;
    bool is_disc_file = false;
    int active_backend = STORM_CORE_GENPLUSGX;

    // Libretro extended game info storage (must outlive retro_load_game)
    struct retro_game_info_ext game_info_ext{};
    std::string ext_full_path;
    std::string ext_dir;
    std::string ext_name;
    std::string ext_ext;

    // Libretro video & audio state
    std::vector<uint32_t> raw_fb_rgba;
    int lr_pixel_format = RETRO_PIXEL_FORMAT_RGB565;
    int fb_w = 320;
    int fb_h = 224;
    float video_fps = 59.9227f;
    double audio_src_rate = 48000.0;
    bool collect_audio = true;

    // Libretro memory maps & disk control
    std::vector<struct retro_memory_descriptor> mem_descs;
    struct retro_disk_control_callback disk_cb{};
    struct retro_disk_control_ext_callback disk_ext_cb{};
    bool has_disk_cb = false;
    bool has_disk_ext_cb = false;
    bool disc_ejected = false;
    unsigned disc_index = 0;
    unsigned disc_total = 1;
    std::vector<std::string> disc_paths;

    // Input state (up to 2 players + Pico pen + SC-3000 keyboard)
    std::atomic<uint32_t> player_keys[2]{{0}, {0}};
    std::atomic<float> fast_forward{1.0f};
    int pico_pen_x = 160;
    int pico_pen_y = 112;
    bool pico_pen_pressed = false;
    bool pico_on_pad = false;
    int pico_page = 0;
    uint32_t prev_pico_keys = 0;
    uint16_t kbd_state = 0;

    // Subsystems
    storm::VideoPostProcessor video_pp;
    storm::AudioDsp audio_dsp;
    storm::RewindRingBuffer rewind;
    storm::MemSearchSession mem_search;
    std::vector<CheatEntry> cheats;
    std::vector<uint8_t> runahead_state;
    std::vector<uint32_t> runahead_fb;
    int runahead_fb_w = 0;
    int runahead_fb_h = 0;
    bool has_runahead_fb = false;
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
    bool user_rewind_custom = false;
    storm::StormCompiler compiler;
    uint32_t compiler_perf_sample_ctr = 0;
    bool hardcore_mode = false;
    storm::StormRaState* ra_state = nullptr;
    StormMegaLinkStatus link_status{};
    storm::StormNetplayTransport netplay{};
    storm::StormTripleBuffer<std::vector<uint32_t>> b2_triple_buf{};
};

namespace {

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
                ctx->system_dir = extract_dir_part(ctx->rom_path);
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
                ctx->save_dir = !ctx->rom_path.empty() ? extract_dir_part(ctx->rom_path) : ".";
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

            // genplusgx options
            if (k == "genesis_plus_gx_system_hw") { var->value = map_gpgx_system_hw(ctx); return true; }
            if (k == "genesis_plus_gx_region_detect") { var->value = map_gpgx_region(ctx->cfg.region_override); return true; }
            if (k == "genesis_plus_gx_ym2413") {
                if (ctx->rom_info.platform == STORM_PLATFORM_MARK_III || ctx->rom_info.platform == STORM_PLATFORM_SYSTEM_C2 || ctx->cfg.ym2413_fm_mode == 1) var->value = "enabled";
                else if (ctx->cfg.ym2413_fm_mode == 0) var->value = "disabled";
                else var->value = "auto";
                return true;
            }
            if (k == "genesis_plus_gx_no_sprite_limit") { var->value = ctx->cfg.remove_sprite_limit ? "enabled" : "disabled"; return true; }
            if (k == "genesis_plus_gx_bios") { var->value = ctx->cfg.skip_bios_intro ? "disabled" : "enabled"; return true; }
            if (k == "genesis_plus_gx_sound_output") { var->value = "stereo"; return true; }
            if (k == "genesis_plus_gx_audio_filter") { var->value = "disabled"; return true; }
            if (k == "genesis_plus_gx_force_dtack") { var->value = "enabled"; return true; }
            if (k == "genesis_plus_gx_addr_error") { var->value = "enabled"; return true; }
            if (k == "genesis_plus_gx_bram") { var->value = "per game"; return true; }

            // picodrive options
            if (k == "picodrive_input1" || k == "picodrive_input2") {
                var->value = ctx->cfg.six_button_pad ? "6 button pad" : "3 button pad";
                return true;
            }
            if (k == "picodrive_region") { var->value = map_pico_region(ctx->cfg.region_override); return true; }
            if (k == "picodrive_smsmapper") {
                if (ctx->rom_info.platform == STORM_PLATFORM_SC_3000) var->value = "SC-3000";
                else if (ctx->rom_info.platform == STORM_PLATFORM_SG_1000 || ctx->rom_info.platform == STORM_PLATFORM_SG_1000_II) var->value = "SG-1000";
                else var->value = "Auto";
                return true;
            }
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
            if (k == "picodrive_ramcart") { var->value = "disabled"; return true; }
            return false;
        }

        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            if (data) *static_cast<bool*>(data) = false;
            return true;

        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            if (!data) return false;
            if (cmd == RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO) {
                const auto* av = static_cast<const struct retro_system_av_info*>(data);
                if (av->geometry.base_width > 0 && av->geometry.base_height > 0) {
                    ctx->fb_w = static_cast<int>(av->geometry.base_width);
                    ctx->fb_h = static_cast<int>(av->geometry.base_height);
                }
                if (av->timing.fps > 1.0) ctx->video_fps = static_cast<float>(av->timing.fps);
                if (av->timing.sample_rate > 1000.0) ctx->audio_src_rate = av->timing.sample_rate;
            } else {
                const auto* geom = static_cast<const struct retro_game_geometry*>(data);
                if (geom->base_width > 0 && geom->base_height > 0) {
                    ctx->fb_w = static_cast<int>(geom->base_width);
                    ctx->fb_h = static_cast<int>(geom->base_height);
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

        default:
            return false;
    }
}

static void RETRO_CALLCONV lr_video_refresh_cb(const void* data, unsigned width, unsigned height, size_t pitch) {
    StormMegaContext* ctx = tls_lr_ctx;
    if (!ctx || !data || width == 0 || height == 0) return;

    const int iw = static_cast<int>(width);
    const int ih = static_cast<int>(height);
    ctx->fb_w = iw;
    ctx->fb_h = ih;
    ctx->raw_fb_rgba.resize(static_cast<size_t>(iw) * static_cast<size_t>(ih));

    const uint8_t* src_bytes = static_cast<const uint8_t*>(data);
    const int fmt = ctx->lr_pixel_format;

    for (int y = 0; y < ih; ++y) {
        uint32_t* dst = ctx->raw_fb_rgba.data() + static_cast<size_t>(y) * static_cast<size_t>(iw);
        if (fmt == RETRO_PIXEL_FORMAT_XRGB8888) {
            const uint32_t* row = reinterpret_cast<const uint32_t*>(src_bytes + static_cast<size_t>(y) * pitch);
            for (int x = 0; x < iw; ++x) {
                uint32_t px = row[x];
                uint32_t r = (px >> 16) & 0xFFu;
                uint32_t g = (px >> 8) & 0xFFu;
                uint32_t b = px & 0xFFu;
                dst[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        } else if (fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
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
        } else {
            const uint16_t* row = reinterpret_cast<const uint16_t*>(src_bytes + static_cast<size_t>(y) * pitch);
            for (int x = 0; x < iw; ++x) {
                uint16_t p = row[x];
                uint32_t r5 = (p >> 11) & 0x1Fu;
                uint32_t g6 = (p >> 5) & 0x3Fu;
                uint32_t b5 = p & 0x1Fu;
                uint32_t r = (r5 << 3) | (r5 >> 2);
                uint32_t g = (g6 << 2) | (g6 >> 4);
                uint32_t b = (b5 << 3) | (b5 >> 2);
                dst[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    }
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

    const uint32_t mask = (port < 2) ? ctx->player_keys[port].load(std::memory_order_acquire) : 0u;

    if (device == RETRO_DEVICE_JOYPAD) {
        uint16_t ret = 0;
        const bool is_8bit = (ctx->rom_info.platform == STORM_PLATFORM_MASTER_SYSTEM ||
                              ctx->rom_info.platform == STORM_PLATFORM_MARK_III ||
                              ctx->rom_info.platform == STORM_PLATFORM_GAME_GEAR ||
                              ctx->rom_info.platform == STORM_PLATFORM_SG_1000 ||
                              ctx->rom_info.platform == STORM_PLATFORM_SG_1000_II ||
                              ctx->rom_info.platform == STORM_PLATFORM_SC_3000 ||
                              ctx->rom_info.platform == STORM_PLATFORM_SYSTEM_E);
        if (mask & STORM_KEY_UP)     ret |= (1u << RETRO_DEVICE_ID_JOYPAD_UP);
        if (mask & STORM_KEY_DOWN)   ret |= (1u << RETRO_DEVICE_ID_JOYPAD_DOWN);
        if (mask & STORM_KEY_LEFT)   ret |= (1u << RETRO_DEVICE_ID_JOYPAD_LEFT);
        if (mask & STORM_KEY_RIGHT)  ret |= (1u << RETRO_DEVICE_ID_JOYPAD_RIGHT);
        if (is_8bit) {
            // SMS/GG/SG: Button 1 -> JOYPAD_B, Button 2 -> JOYPAD_A, Pause/Start -> JOYPAD_START
            if (mask & STORM_KEY_A) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
            if (mask & STORM_KEY_B) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_A);
            if (mask & (STORM_KEY_START | STORM_KEY_PAUSE)) {
                ret |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
                if (ctx->rom_info.platform == STORM_PLATFORM_SG_1000 || ctx->rom_info.platform == STORM_PLATFORM_SG_1000_II) {
                    // Many SG-1000 titles use Button 1 to start from title screen while also checking PAUSE
                    ret |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
                }
            }
            if (mask & STORM_KEY_SELECT) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
        } else {
            // Mega Drive / Genesis / CD / 32X / Nomad / Arcade / Pico:
            // RetroPad: Y=A, B=B, A=C, L=X, X=Y, R=Z, SELECT=Mode, START=Start
            if (mask & STORM_KEY_A) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_Y);
            if (mask & STORM_KEY_B) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_B);
            if (mask & STORM_KEY_C) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_A);
            if (mask & STORM_KEY_X) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_L);
            if (mask & STORM_KEY_Y) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_X);
            if (mask & STORM_KEY_Z) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_R);
            if (mask & (STORM_KEY_MODE | STORM_KEY_COIN)) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_SELECT);
            if (mask & STORM_KEY_START) ret |= (1u << RETRO_DEVICE_ID_JOYPAD_START);
        }
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(ret);
        return (id < 16 && (ret & (1u << id))) ? 1 : 0;
    }

    if (device == RETRO_DEVICE_POINTER && port == 0) {
        int32_t px = (ctx->pico_pen_x * 0xFFFE / 319) - 0x7FFF;
        int32_t py = (ctx->pico_pen_y * 0xFFFE / 223) - 0x7FFF;
        if (id == RETRO_DEVICE_ID_POINTER_X) return static_cast<int16_t>(std::clamp<int32_t>(px, -0x7FFF, 0x7FFF));
        if (id == RETRO_DEVICE_ID_POINTER_Y) return static_cast<int16_t>(std::clamp<int32_t>(py, -0x7FFF, 0x7FFF));
        if (id == RETRO_DEVICE_ID_POINTER_PRESSED) return ctx->pico_pen_pressed ? 1 : 0;
        if (id == RETRO_DEVICE_ID_POINTER_COUNT) return ctx->pico_pen_pressed ? 1 : 0;
        return 0;
    }

    if (device == RETRO_DEVICE_MOUSE) {
        if (id == RETRO_DEVICE_ID_MOUSE_LEFT) return (ctx->pico_pen_pressed || (mask & STORM_KEY_PICO_PEN)) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_RIGHT) return (mask & STORM_KEY_PICO_RED) ? 1 : 0;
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
    if (ctx->cfg.preferred_core == STORM_CORE_PICODRIVE) return STORM_CORE_PICODRIVE;
    if (ctx->cfg.preferred_core == STORM_CORE_GENPLUSGX) return STORM_CORE_GENPLUSGX;
    if (plat == STORM_PLATFORM_SC_3000) return STORM_CORE_PICODRIVE;
    int eff_comp = storm_mega_resolve_compiler_mode(ctx->compiler.mode());
    if (ctx->compiler.enabled() && eff_comp == STORM_COMPILER_PERFORMANCE &&
        (plat == STORM_PLATFORM_GENESIS || plat == STORM_PLATFORM_MEGA_DRIVE ||
         plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD ||
         plat == STORM_PLATFORM_NOMAD || plat == STORM_PLATFORM_TERADRIVE)) {
        return STORM_CORE_PICODRIVE;
    }
    return STORM_CORE_GENPLUSGX;
}

static void rebind_fastmem(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->compiler.fastmem().invalidate();
    if (!ctx->rom_loaded) return;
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
    if (!ctx->rom_loaded) return;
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
            if (ctx->active_backend == STORM_CORE_PICODRIVE) {
                pico_retro_cheat_set(idx++, true, ln.code.c_str());
            } else {
                gpgx_retro_cheat_set(idx++, true, ln.code.c_str());
            }
        }
    }
}

static void unload_active_cores(StormMegaContext* ctx) {
    if (!ctx) return;
    if (ctx->rom_loaded) {
        std::lock_guard<std::mutex> lk(g_backend_mu);
        ActiveLrGuard guard(ctx);
        if (ctx->active_backend == STORM_CORE_PICODRIVE) {
            pico_retro_unload_game();
            pico_retro_deinit();
        } else {
            gpgx_retro_unload_game();
            gpgx_retro_deinit();
        }
    }
    ctx->rom_loaded = false;
    ctx->mem_descs.clear();
    ctx->has_disk_cb = false;
    ctx->has_disk_ext_cb = false;
    ctx->disc_ejected = false;
    ctx->raw_fb_rgba.clear();
    ctx->video_pp.reset();
    ctx->audio_dsp.reset();
    ctx->rewind.reset();
    ctx->last_sram.clear();
    ctx->sram_dirty = false;
    ctx->compiler.fastmem().invalidate();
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
    const int backend = choose_backend(ctx, plat);
    ctx->active_backend = backend;

    // Prepare extended game info
    std::string vname = ctx->rom_virtual_name.empty() ? "game.md" : ctx->rom_virtual_name;
    ctx->ext_full_path = !ctx->rom_path.empty() ? ctx->rom_path : vname;
    ctx->ext_dir = extract_dir_part(ctx->ext_full_path);
    ctx->ext_name = extract_stem_part(vname);
    std::string ext = to_lower_ext(vname.c_str());
    ctx->ext_ext = (!ext.empty() && ext[0] == '.') ? ext.substr(1) : "md";

    std::memset(&ctx->game_info_ext, 0, sizeof(ctx->game_info_ext));
    ctx->game_info_ext.full_path = ctx->ext_full_path.c_str();
    ctx->game_info_ext.dir = ctx->ext_dir.c_str();
    ctx->game_info_ext.name = ctx->ext_name.c_str();
    ctx->game_info_ext.ext = ctx->ext_ext.c_str();
    ctx->game_info_ext.data = ctx->is_disc_file ? nullptr : ctx->rom_data.data();
    ctx->game_info_ext.size = ctx->is_disc_file ? 0 : ctx->rom_data.size();
    ctx->game_info_ext.file_in_archive = false;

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
                unsigned dev = (plat == STORM_PLATFORM_GENESIS || plat == STORM_PLATFORM_MEGA_DRIVE ||
                                plat == STORM_PLATFORM_SEGA_CD || plat == STORM_PLATFORM_MEGA_CD ||
                                plat == STORM_PLATFORM_SEGA_32X || plat == STORM_PLATFORM_NOMAD ||
                                plat == STORM_PLATFORM_TERADRIVE || plat == STORM_PLATFORM_SYSTEM_C ||
                                plat == STORM_PLATFORM_SYSTEM_C2 || plat == STORM_PLATFORM_MEGA_TECH ||
                                plat == STORM_PLATFORM_MEGA_PLAY || plat == STORM_PLATFORM_SEGA_ARCADE)
                               ? (ctx->cfg.six_button_pad ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1) : RETRO_DEVICE_JOYPAD)
                               : RETRO_DEVICE_JOYPAD;
                pico_retro_set_controller_port_device(0, dev);
                pico_retro_set_controller_port_device(1, dev);
                struct retro_system_av_info av{};
                pico_retro_get_system_av_info(&av);
                if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
                    ctx->fb_w = static_cast<int>(av.geometry.base_width);
                    ctx->fb_h = static_cast<int>(av.geometry.base_height);
                }
                if (av.timing.fps > 1.0) ctx->video_fps = static_cast<float>(av.timing.fps);
                if (av.timing.sample_rate > 1000.0) ctx->audio_src_rate = av.timing.sample_rate;
            } else {
                pico_retro_deinit();
            }
        } else {
            gpgx_retro_set_environment(lr_environ_cb);
            gpgx_retro_set_video_refresh(lr_video_refresh_cb);
            gpgx_retro_set_audio_sample(lr_audio_sample_cb);
            gpgx_retro_set_audio_sample_batch(lr_audio_batch_cb);
            gpgx_retro_set_input_poll(lr_input_poll_cb);
            gpgx_retro_set_input_state(lr_input_state_cb);
            gpgx_retro_init();
            loaded = gpgx_retro_load_game(&gi);
            if (loaded) {
                // genplusgx port device: 3-button or 6-button
                unsigned dev = (plat == STORM_PLATFORM_MASTER_SYSTEM || plat == STORM_PLATFORM_MARK_III ||
                                plat == STORM_PLATFORM_GAME_GEAR || plat == STORM_PLATFORM_SG_1000 ||
                                plat == STORM_PLATFORM_SG_1000_II || plat == STORM_PLATFORM_SC_3000 ||
                                plat == STORM_PLATFORM_SYSTEM_E)
                               ? RETRO_DEVICE_JOYPAD
                               : (ctx->cfg.six_button_pad ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1) : RETRO_DEVICE_JOYPAD);
                if (plat != STORM_PLATFORM_PICO && plat != STORM_PLATFORM_BEENA) {
                    gpgx_retro_set_controller_port_device(0, dev);
                    gpgx_retro_set_controller_port_device(1, dev);
                }
                struct retro_system_av_info av{};
                gpgx_retro_get_system_av_info(&av);
                if (av.geometry.base_width > 0 && av.geometry.base_height > 0) {
                    ctx->fb_w = static_cast<int>(av.geometry.base_width);
                    ctx->fb_h = static_cast<int>(av.geometry.base_height);
                }
                if (av.timing.fps > 1.0) ctx->video_fps = static_cast<float>(av.timing.fps);
                if (av.timing.sample_rate > 1000.0) ctx->audio_src_rate = av.timing.sample_rate;
            } else {
                gpgx_retro_deinit();
            }
        }
    }

    if (!loaded) return -1;

    ctx->rom_loaded = true;
    fill_rom_info_from_buffer(
        ctx->rom_data.empty() ? nullptr : ctx->rom_data.data(),
        ctx->rom_data.size(),
        vname.c_str(),
        STORM_CORE_BRAND_NAME,
        &ctx->rom_info);

    if (ctx->is_disc_file) {
        ctx->disc_paths.clear();
        ctx->disc_paths.push_back(ctx->rom_path);
        ctx->disc_index = 0;
        ctx->disc_total = 1;
        ctx->disc_ejected = false;
    }

    ctx->compiler.reset_session_stats();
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
    if (!ctx || !ctx->rom_loaded) return false;
    std::lock_guard<std::mutex> lk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    size_t sz = (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_serialize_size()
        : gpgx_retro_serialize_size();
    if (sz == 0) return false;
    out.resize(sz);
    return (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_serialize(out.data(), sz)
        : gpgx_retro_serialize(out.data(), sz);
}

static bool load_raw_state(StormMegaContext* ctx, const uint8_t* data, size_t size) {
    if (!ctx || !ctx->rom_loaded || !data || size == 0) return false;
    std::lock_guard<std::mutex> lk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    return (ctx->active_backend == STORM_CORE_PICODRIVE)
        ? pico_retro_unserialize(data, size)
        : gpgx_retro_unserialize(data, size);
}

static void run_single_core_frame(StormMegaContext* ctx, bool collect_audio) {
    if (!ctx || !ctx->rom_loaded) return;
    std::lock_guard<std::mutex> lk(g_backend_mu);
    ActiveLrGuard guard(ctx);
    ctx->collect_audio = collect_audio;

    if (ctx->active_backend == STORM_CORE_PICODRIVE) {
        if (ctx->rom_info.platform == STORM_PLATFORM_SC_3000) {
            storm_pico_set_keyboard(ctx->kbd_state);
        }
        if (ctx->rom_info.platform == STORM_PLATFORM_PICO || ctx->rom_info.platform == STORM_PLATFORM_BEENA) {
            uint32_t k = ctx->player_keys[0].load(std::memory_order_acquire);
            uint32_t newly = k & ~ctx->prev_pico_keys;
            ctx->prev_pico_keys = k;
            if (newly & STORM_KEY_PAGE_PREV) ctx->pico_page = std::max(0, ctx->pico_page - 1);
            if (newly & STORM_KEY_PAGE_NEXT) ctx->pico_page = std::min(7, ctx->pico_page + 1);
            storm_pico_set_pico_state(ctx->pico_pen_x, ctx->pico_pen_y, ctx->pico_pen_pressed ? 1 : 0, ctx->pico_on_pad ? 1 : 0, ctx->pico_page);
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
        gpgx_retro_run();
    }
    ctx->collect_audio = true;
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
}

STORM_MEGA_API StormMegaContext* storm_mega_create(void) {
    auto* ctx = new StormMegaContext();
    storm_mega_get_default_config(&ctx->cfg);
    ctx->cached_audio_cfg = make_audio_cfg(ctx->cfg);
    ctx->ra_state = storm::ra_create();
    ctx->compiler.configure(true, STORM_COMPILER_AUTO);
    return ctx;
}

STORM_MEGA_API void storm_mega_destroy(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    unload_active_cores(ctx);
    if (ctx->ra_state) {
        storm::ra_destroy(ctx->ra_state);
        ctx->ra_state = nullptr;
    }
    delete ctx;
}

STORM_MEGA_API void storm_mega_reset(StormMegaContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (!ctx->rom_loaded) return;
    {
        std::lock_guard<std::mutex> blk(g_backend_mu);
        ActiveLrGuard guard(ctx);
        if (ctx->active_backend == STORM_CORE_PICODRIVE) pico_retro_reset();
        else gpgx_retro_reset();
    }
    ctx->rewind.reset();
    ctx->audio_dsp.clear_ring();
    ctx->video_pp.reset();
    ctx->has_runahead_fb = false;
    rebind_fastmem(ctx);
    if (ctx->ra_state) storm_mega_ra_reset(ctx);
}

STORM_MEGA_API int storm_mega_set_config(StormMegaContext* ctx, const StormMegaConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->cfg = *cfg;
    ctx->cached_audio_cfg = make_audio_cfg(ctx->cfg);
    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0 && !ctx->hardcore_mode,
                          ctx->cfg.rewind_buffer_mb,
                          ctx->cfg.rewind_interval);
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
    return 0;
}

STORM_MEGA_API int storm_mega_load_rom_file(StormMegaContext* ctx, const char* rom_path) {
    if (!ctx || !rom_path || !rom_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    unload_active_cores(ctx);
    ctx->rom_data.clear();
    ctx->rom_path = rom_path;

    std::string ext = to_lower_ext(rom_path);
    if (is_disc_extension(ext)) {
        ctx->is_disc_file = true;
        ctx->rom_virtual_name = rom_path;
        return init_core_with_loaded_rom(ctx);
    }

    ctx->is_disc_file = false;
    if (ext == ".zip") {
        std::string inner_name;
        if (!extract_rom_from_zip(rom_path, ctx->rom_data, inner_name)) return -1;
        ctx->rom_virtual_name = inner_name;
    } else {
        if (!read_file_bytes(rom_path, ctx->rom_data)) return -1;
        ctx->rom_virtual_name = rom_path;
    }
    return init_core_with_loaded_rom(ctx);
}

STORM_MEGA_API int storm_mega_load_rom_buffer(StormMegaContext* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    unload_active_cores(ctx);
    const auto* bytes = static_cast<const uint8_t*>(data);
    ctx->rom_data.assign(bytes, bytes + size);
    ctx->rom_path.clear();
    ctx->rom_virtual_name = virtual_name ? virtual_name : "rom.md";
    ctx->is_disc_file = false;
    return init_core_with_loaded_rom(ctx);
}

STORM_MEGA_API void storm_mega_unload_rom(StormMegaContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    unload_active_cores(ctx);
    ctx->rom_data.clear();
    ctx->rom_path.clear();
    ctx->rom_virtual_name.clear();
    std::memset(&ctx->rom_info, 0, sizeof(ctx->rom_info));
}

STORM_MEGA_API int storm_mega_inspect_rom_file(const char* rom_path, StormMegaRomInfo* out_info) {
    if (!rom_path || !out_info) return -1;
    std::string ext = to_lower_ext(rom_path);
    if (is_disc_extension(ext)) {
        std::vector<uint8_t> head;
        // Read first 4KB if .iso/.bin, or fill basic disc info for .chd/.cue
        FILE* f = storm_fopen_utf8(rom_path, "rb");
        if (!f) return -1;
        std::fseek(f, 0, SEEK_END);
        long fsz = std::ftell(f);
        std::fseek(f, 0, SEEK_SET);
        if (ext == ".iso" && fsz > 0) {
            head.resize(std::min<long>(fsz, 4096));
            std::fread(head.data(), 1, head.size(), f);
        }
        std::fclose(f);
        fill_rom_info_from_buffer(head.empty() ? nullptr : head.data(), head.size(), rom_path, STORM_CORE_BRAND_NAME, out_info);
        if (fsz > 0) out_info->rom_size = static_cast<uint32_t>(fsz);
        if (out_info->platform != STORM_PLATFORM_MEGA_CD) out_info->platform = STORM_PLATFORM_SEGA_CD;
        out_info->hw_flags |= STORM_HW_CD;
        return 0;
    }

    std::vector<uint8_t> data;
    std::string vname = rom_path;
    if (ext == ".zip") {
        if (!extract_rom_from_zip(rom_path, data, vname)) return -1;
    } else {
        if (!read_file_bytes(rom_path, data)) return -1;
    }
    fill_rom_info_from_buffer(data.data(), data.size(), vname.c_str(), STORM_CORE_BRAND_NAME, out_info);
    return (out_info->platform != STORM_PLATFORM_NONE) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormMegaRomInfo* out_info) {
    if (!data || size == 0 || !out_info) return -1;
    fill_rom_info_from_buffer(static_cast<const uint8_t*>(data), size, virtual_name, STORM_CORE_BRAND_NAME, out_info);
    return (out_info->platform != STORM_PLATFORM_NONE) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_get_rom_info(const StormMegaContext* ctx, StormMegaRomInfo* out_info) {
    if (!ctx || !out_info || !ctx->rom_loaded) return -1;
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
    if (!read_file_bytes(patch_path, patch)) return -1;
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
    if (!ctx || player_idx < 0 || player_idx >= 2) return;
    ctx->player_keys[player_idx].store(mask, std::memory_order_release);
}

STORM_MEGA_API void storm_mega_set_pico_pen(StormMegaContext* ctx, float norm_x, float norm_y, int pressed, int on_pad) {
    if (!ctx) return;
    norm_x = std::clamp(norm_x, 0.0f, 1.0f);
    norm_y = std::clamp(norm_y, 0.0f, 1.0f);
    ctx->pico_pen_x = static_cast<int>(norm_x * 319.0f + 0.5f);
    ctx->pico_pen_y = static_cast<int>(norm_y * 223.0f + 0.5f);
    ctx->pico_pen_pressed = (pressed != 0);
    ctx->pico_on_pad = (on_pad != 0);
}

STORM_MEGA_API void storm_mega_pico_turn_page(StormMegaContext* ctx, int delta) {
    if (!ctx) return;
    ctx->pico_page = std::clamp(ctx->pico_page + delta, 0, 7);
}

STORM_MEGA_API void storm_mega_set_keyboard_key(StormMegaContext* ctx, int scancode, int pressed) {
    if (!ctx) return;
    if (pressed) {
        ctx->kbd_state = static_cast<uint16_t>(scancode & 0xFFFF);
    } else if ((ctx->kbd_state & 0xFF) == (scancode & 0xFF)) {
        ctx->kbd_state = 0;
    }
}

STORM_MEGA_API int storm_mega_cd_set_tray(StormMegaContext* ctx, int ejected) {
    if (!ctx || !ctx->rom_loaded) return -1;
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
    if (!ctx || !ctx->rom_loaded || !disc_path || !disc_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::lock_guard<std::mutex> blk(g_backend_mu);
    ActiveLrGuard guard(ctx);

    if (ctx->has_disk_ext_cb && ctx->disk_ext_cb.set_eject_state && ctx->disk_ext_cb.add_image_index &&
        ctx->disk_ext_cb.replace_image_index && ctx->disk_ext_cb.set_image_index) {
        ctx->disk_ext_cb.set_eject_state(true);
        struct retro_game_info gi{};
        gi.path = disc_path;
        if (ctx->disk_ext_cb.add_image_index()) {
            unsigned num = ctx->disk_ext_cb.get_num_images ? ctx->disk_ext_cb.get_num_images() : (ctx->disc_total + 1);
            unsigned idx = (num > 0) ? (num - 1) : 0;
            ctx->disk_ext_cb.replace_image_index(idx, &gi);
            ctx->disk_ext_cb.set_image_index(idx);
            ctx->disc_index = idx;
            ctx->disc_total = num;
        }
        ctx->disk_ext_cb.set_eject_state(false);
        ctx->disc_ejected = false;
        ctx->disc_paths.push_back(disc_path);
        return 0;
    }
    if (ctx->has_disk_cb && ctx->disk_cb.set_eject_state && ctx->disk_cb.add_image_index &&
        ctx->disk_cb.replace_image_index && ctx->disk_cb.set_image_index) {
        ctx->disk_cb.set_eject_state(true);
        struct retro_game_info gi{};
        gi.path = disc_path;
        if (ctx->disk_cb.add_image_index()) {
            unsigned num = ctx->disk_cb.get_num_images ? ctx->disk_cb.get_num_images() : (ctx->disc_total + 1);
            unsigned idx = (num > 0) ? (num - 1) : 0;
            ctx->disk_cb.replace_image_index(idx, &gi);
            ctx->disk_cb.set_image_index(idx);
            ctx->disc_index = idx;
            ctx->disc_total = num;
        }
        ctx->disk_cb.set_eject_state(false);
        ctx->disc_ejected = false;
        ctx->disc_paths.push_back(disc_path);
        return 0;
    }
    return -1;
}

STORM_MEGA_API int storm_mega_cd_get_disc_info(const StormMegaContext* ctx, int* out_ejected, int* out_index, int* out_total) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (out_ejected) *out_ejected = ctx->disc_ejected ? 1 : 0;
    if (out_index) *out_index = static_cast<int>(ctx->disc_index);
    if (out_total) *out_total = static_cast<int>(ctx->disc_total);
    return 0;
}

STORM_MEGA_API int storm_mega_run_frame(StormMegaContext* ctx) {
    if (!ctx || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);

    const bool measure_perf = (ctx->compiler_perf_sample_ctr++ & 0x3u) == 0u;
    const auto perf_t0 = measure_perf ? std::chrono::steady_clock::now() : std::chrono::steady_clock::time_point{};

    int run_ahead = std::clamp(ctx->cfg.run_ahead_frames, 0, 2);
    if (ctx->hardcore_mode || ctx->rom_info.platform == STORM_PLATFORM_SEGA_CD || ctx->rom_info.platform == STORM_PLATFORM_MEGA_CD) run_ahead = 0;

    if (run_ahead <= 0) {
        ctx->has_runahead_fb = false;
        run_single_core_frame(ctx, true);
    } else {
        run_single_core_frame(ctx, true);
        if (save_raw_state(ctx, ctx->runahead_state)) {
            for (int r = 0; r < run_ahead; ++r) {
                run_single_core_frame(ctx, false);
            }
            if (!ctx->raw_fb_rgba.empty()) {
                ctx->runahead_fb = ctx->raw_fb_rgba;
                ctx->runahead_fb_w = ctx->fb_w;
                ctx->runahead_fb_h = ctx->fb_h;
                ctx->has_runahead_fb = true;
            }
            load_raw_state(ctx, ctx->runahead_state.data(), ctx->runahead_state.size());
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

    if (ctx->ra_state) {
        storm::ra_do_frame(ctx->ra_state, ctx);
    }

    if (measure_perf) {
        const double us = std::chrono::duration<double, std::micro>(std::chrono::steady_clock::now() - perf_t0).count();
        ctx->compiler.record_frame_time_us(us);
    }
    return 0;
}

STORM_MEGA_API void storm_mega_set_fast_forward(StormMegaContext* ctx, float mult) {
    if (!ctx) return;
    if (!std::isfinite(mult) || mult < 1.0f) mult = 1.0f;
    if (mult > 8.0f) mult = 8.0f;
    ctx->fast_forward.store(mult, std::memory_order_release);
    ctx->audio_dsp.set_fast_forward_mult(mult);
}

STORM_MEGA_API int storm_mega_get_video_info(const StormMegaContext* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx || !ctx->rom_loaded) return -1;
    if (out_w) *out_w = ctx->has_runahead_fb ? ctx->runahead_fb_w : ctx->fb_w;
    if (out_h) *out_h = ctx->has_runahead_fb ? ctx->runahead_fb_h : ctx->fb_h;
    if (out_fps) *out_fps = ctx->video_fps;
    return 0;
}

STORM_MEGA_API int storm_mega_get_raw_frame_rgba(const StormMegaContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !ctx->rom_loaded || !out_ptr) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->has_runahead_fb && !ctx->runahead_fb.empty()) {
        *out_ptr = ctx->runahead_fb.data();
        if (out_w) *out_w = ctx->runahead_fb_w;
        if (out_h) *out_h = ctx->runahead_fb_h;
        ctx->compiler.record_zero_copy_frame();
        return 0;
    }
    if (ctx->raw_fb_rgba.empty()) return -1;
    *out_ptr = ctx->raw_fb_rgba.data();
    if (out_w) *out_w = ctx->fb_w;
    if (out_h) *out_h = ctx->fb_h;
    ctx->compiler.record_zero_copy_frame();
    return 0;
}

STORM_MEGA_API int storm_mega_copy_frame(StormMegaContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !ctx->rom_loaded || !dst) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    const uint32_t* src = nullptr;
    int w = 0, h = 0;
    if (storm_mega_get_raw_frame_rgba(ctx, &src, &w, &h) != 0 || !src || w <= 0 || h <= 0) return -1;
    if (dst_stride_px < w) dst_stride_px = w;

    const bool use_simd = ctx->compiler.simd_active();
    ctx->video_pp.process_frame(src, w, h, ctx->cfg.color_correction_mode, ctx->cfg.lcd_ghosting,
                                ctx->cfg.video_filter, false, dst, dst_stride_px, pixel_format, use_simd);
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

STORM_MEGA_API void storm_mega_flush_rewind_audio(StormMegaContext* ctx) {
    if (!ctx) return;
    ctx->audio_dsp.flush_rewind_audio();
}

STORM_MEGA_API int storm_mega_save_state_buffer(StormMegaContext* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !ctx->rom_loaded) return -1;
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
    if (!ctx || !ctx->rom_loaded || !src || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    return load_raw_state(ctx, static_cast<const uint8_t*>(src), size) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_save_state_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::vector<uint8_t> buf;
    if (!save_raw_state(ctx, buf)) return -1;
    return write_file_bytes(path, buf.data(), buf.size()) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_load_state_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return -1;
    return load_raw_state(ctx, buf.data(), buf.size()) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_save_sram_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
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
    if (!write_file_bytes(path, ptr, sz)) return -1;
    const auto* b = static_cast<const uint8_t*>(ptr);
    ctx->last_sram.assign(b, b + sz);
    ctx->sram_dirty = false;
    return 0;
}

STORM_MEGA_API int storm_mega_load_sram_file(StormMegaContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::vector<uint8_t> sram_data;
    if (!read_file_bytes(path, sram_data)) return -1;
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
    if (!ctx || !ctx->rom_loaded) return 0;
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
    if (!ctx || !ctx->rom_loaded) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    std::vector<uint8_t> state;
    if (!ctx->rewind.pop_state(state, ctx->compiler.simd_active())) return -1;
    if (!load_raw_state(ctx, state.data(), state.size())) return -1;
    ctx->has_runahead_fb = false;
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
    if (!ctx || !ctx->rom_loaded || !dst || len == 0) return 0;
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
    if (!ctx || !ctx->rom_loaded || !src || len == 0) return -1;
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
    int console_id = platform_to_rc_console(platform);
    std::string ext = to_lower_ext(rom_path);
    if (ext == ".zip") {
        std::vector<uint8_t> data;
        std::string vname;
        if (!extract_rom_from_zip(rom_path, data, vname)) return -1;
        return rc_hash_generate_from_buffer(out_hash_33, console_id, data.data(), data.size()) ? 0 : -1;
    }
    if (rc_hash_generate_from_file(out_hash_33, console_id, rom_path)) return 0;
    std::vector<uint8_t> data;
    if (read_file_bytes(rom_path, data)) {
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
    if (!ctx || !ctx->rom_loaded || !out_hash_33) return -1;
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
    if (!ctx || !ctx->rom_loaded) return -1;
    int w = ctx->has_runahead_fb ? ctx->runahead_fb_w : ctx->fb_w;
    int h = ctx->has_runahead_fb ? ctx->runahead_fb_h : ctx->fb_h;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (out_w) *out_w = w * s;
    if (out_h) *out_h = h * s;
    return 0;
}

STORM_MEGA_API int storm_mega_copy_upscaled_frame(StormMegaContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h) {
    if (!ctx || !ctx->rom_loaded || !dst) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    const uint32_t* raw = nullptr;
    int rw = 0, rh = 0;
    if (storm_mega_get_raw_frame_rgba(ctx, &raw, &rw, &rh) != 0 || !raw || rw <= 0 || rh <= 0) return -1;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (s <= 1) {
        if (out_w) *out_w = rw;
        if (out_h) *out_h = rh;
        return storm_mega_copy_frame(const_cast<StormMegaContext*>(ctx), dst, dst_stride_px, pixel_format);
    }
    int uw = rw * s, uh = rh * s;
    if (out_w) *out_w = uw;
    if (out_h) *out_h = uh;
    if (dst_stride_px < uw) dst_stride_px = uw;
    const bool use_simd = ctx->compiler.simd_active();
    ctx->pp_rgba_buf.resize(static_cast<size_t>(rw) * static_cast<size_t>(rh));
    ctx->video_pp.process_frame(raw, rw, rh, ctx->cfg.color_correction_mode, ctx->cfg.lcd_ghosting,
                                STORM_VIDEO_FILTER_NEAREST, false, ctx->pp_rgba_buf.data(), rw,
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
}

STORM_MEGA_API int storm_mega_mem_search_reset(StormMegaContext* ctx, int region, int value_size_bytes) {
    if (!ctx || !ctx->rom_loaded) return 0;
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
    if (!ctx || !ctx->rom_loaded) return 0;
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
    if (!ctx || !ctx->rom_loaded) return 0;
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
}

STORM_MEGA_API void storm_mega_set_compiler_config(StormMegaContext* ctx, int enabled, int mode) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    ctx->compiler.configure(enabled != 0, mode);
    if (ctx->rom_loaded) rebind_fastmem(ctx);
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
    ctx->compiler.fill_stats(out_stats, ctx->rom_loaded && ctx->compiler.enabled());
    return 0;
}

STORM_MEGA_API int storm_mega_link_start(StormMegaContext* ctx, int mode, const char* host_ip, int port, int clock_port, const char* room_name) {
    (void)clock_port;
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    if (ctx->hardcore_mode && mode != STORM_LINK_NONE) return STORM_ERR_HARDCORE_BLOCKED;
    std::memset(&ctx->link_status, 0, sizeof(ctx->link_status));
    ctx->link_status.mode = mode;
    ctx->link_status.connected = (mode != STORM_LINK_NONE) ? 1 : 0;
    ctx->link_status.player_id = (mode == STORM_LINK_LAN_CLIENT) ? 2 : 1;
    ctx->link_status.player_count = (mode == STORM_LINK_NONE) ? 1 : 2;
    ctx->link_status.port = port;
    if (room_name) std::snprintf(ctx->link_status.room_name, sizeof(ctx->link_status.room_name), "%s", room_name);
    if (host_ip) std::snprintf(ctx->link_status.peer_info, sizeof(ctx->link_status.peer_info), "%s", host_ip);
    std::snprintf(ctx->link_status.status_text, sizeof(ctx->link_status.status_text),
                  (mode == STORM_LINK_NONE) ? "Disconnected" : "Ready");
    return 0;
}

STORM_MEGA_API void storm_mega_link_stop(StormMegaContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    std::memset(&ctx->link_status, 0, sizeof(ctx->link_status));
}

STORM_MEGA_API int storm_mega_link_get_status(const StormMegaContext* ctx, StormMegaLinkStatus* out_status) {
    if (!ctx || !out_status) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mu);
    *out_status = ctx->link_status;
    return 0;
}

STORM_MEGA_API int storm_mega_lan_discover(StormMegaLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    (void)out_rooms; (void)max_rooms; (void)timeout_ms;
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
        if (ctx->rom_loaded) {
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
}

STORM_MEGA_API int storm_mega_netplay_send_input(StormMegaContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    if (!ctx) return -1;
    return ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_MEGA_API int storm_mega_netplay_poll_input(StormMegaContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx) return 0;
    uint32_t f = 0;
    uint8_t s = 0;
    uint32_t m = 0;
    if (!ctx->netplay.poll_remote_input(f, s, m)) return 0;
    if (out_frame) *out_frame = f;
    if (out_player_slot) *out_player_slot = s;
    if (out_pad_mask) *out_pad_mask = m;
    return 1;
}

STORM_MEGA_API int storm_mega_netplay_set_relay_info(StormMegaContext* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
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
    if (!ctx || !ctx->rom_loaded || !buffer || num_bytes == 0) return 0;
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
    if (plat == STORM_PLATFORM_MASTER_SYSTEM || plat == STORM_PLATFORM_MARK_III ||
        plat == STORM_PLATFORM_GAME_GEAR || plat == STORM_PLATFORM_SG_1000 ||
        plat == STORM_PLATFORM_SG_1000_II || plat == STORM_PLATFORM_SC_3000 ||
        plat == STORM_PLATFORM_SYSTEM_E) {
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
