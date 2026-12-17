#include "storm_archive_arcade.hpp"
#include "storm_internal.hpp"

extern "C" {
#include "zlib.h"
#include "LzmaDec.h"
#include "libchdr/chd.h"
#include "rc_hash.h"
}

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <mutex>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#include <io.h>
#else
#include <unistd.h>
#endif

namespace storm {

namespace {

static uint16_t rd_le16(const uint8_t* p) {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

static uint32_t rd_le32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

static uint64_t rd_le64(const uint8_t* p) {
    return static_cast<uint64_t>(rd_le32(p)) | (static_cast<uint64_t>(rd_le32(p + 4)) << 32);
}

static uint32_t rd_be32(const uint8_t* p) {
    return (static_cast<uint32_t>(p[0]) << 24) |
           (static_cast<uint32_t>(p[1]) << 16) |
           (static_cast<uint32_t>(p[2]) << 8) |
           static_cast<uint32_t>(p[3]);
}

static void wr_le32(uint8_t* p, uint32_t v) {
    p[0] = static_cast<uint8_t>(v & 0xFFu);
    p[1] = static_cast<uint8_t>((v >> 8) & 0xFFu);
    p[2] = static_cast<uint8_t>((v >> 16) & 0xFFu);
    p[3] = static_cast<uint8_t>((v >> 24) & 0xFFu);
}

static std::string to_lower_str(const std::string& s) {
    std::string r = s;
    for (char& c : r) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return r;
}

static std::string basename_part(const std::string& s) {
    auto pos = s.find_last_of("/\\");
    return (pos == std::string::npos) ? s : s.substr(pos + 1);
}

static bool has_subdir(const std::string& s) {
    return s.find('/') != std::string::npos || s.find('\\') != std::string::npos;
}

static bool ci_match_at(const uint8_t* data, size_t size, size_t off, const char* needle) {
    size_t n = std::strlen(needle);
    if (!data || off + n > size) return false;
    for (size_t i = 0; i < n; ++i) {
        if (std::toupper(static_cast<unsigned char>(data[off + i])) !=
            std::toupper(static_cast<unsigned char>(needle[i]))) {
            return false;
        }
    }
    return true;
}

static void swap16_inplace(std::vector<uint8_t>& buf) {
    for (size_t i = 0; i + 1 < buf.size(); i += 2) {
        std::swap(buf[i], buf[i + 1]);
    }
}

static bool looks_like_68k_vectors(const uint8_t* data, size_t size) {
    if (!data || size < 16) return false;
    uint32_t pc = rd_be32(data + 4);
    uint32_t v2 = rd_be32(data + 8);
    uint32_t v3 = rd_be32(data + 12);
    if (pc == 0 || (pc & 1u) != 0 || pc >= 0x00400000u) return false;
    if ((v2 & 1u) != 0 || (v3 & 1u) != 0) return false;
    if (v2 >= 0x00400000u || v3 >= 0x00400000u) return false;
    return true;
}

static std::vector<uint8_t> interleave_68k_pair(const std::vector<uint8_t>& odd_low,
                                                const std::vector<uint8_t>& even_high) {
    const size_t n = std::min(odd_low.size(), even_high.size());
    std::vector<uint8_t> out(n * 2);
    // Standard Sega 68K arcade PCB order: ic2/ic32/ui12 = high (even) byte, ic1/ic31/uh12 = low (odd) byte
    for (size_t i = 0; i < n; ++i) {
        out[i * 2]     = even_high[i];
        out[i * 2 + 1] = odd_low[i];
    }
    if (out.size() >= 0x110 && ci_match_at(out.data(), out.size(), 0x100, "ESAG")) {
        swap16_inplace(out);
    } else if (!looks_like_68k_vectors(out.data(), out.size())) {
        // Test reversed byte order
        std::vector<uint8_t> alt(n * 2);
        for (size_t i = 0; i < n; ++i) {
            alt[i * 2]     = odd_low[i];
            alt[i * 2 + 1] = even_high[i];
        }
        if (ci_match_at(alt.data(), alt.size(), 0x100, "SEGA") ||
            looks_like_68k_vectors(alt.data(), alt.size())) {
            return alt;
        }
    }
    return out;
}

struct ArchiveEntry {
    std::string name;
    std::vector<uint8_t> data;
};

static bool select_or_stitch_archive_entries(const std::vector<ArchiveEntry>& entries,
                                             const char* hint_path,
                                             std::vector<uint8_t>& out,
                                             std::string& out_name,
                                             std::vector<uint8_t>* out_aux_rom) {
    if (out_aux_rom) out_aux_rom->clear();
    if (entries.empty()) return false;
    std::string lhint = to_lower_str(hint_path ? hint_path : "");
    std::string stem = extract_stem_part(hint_path ? hint_path : "");
    std::string lstem = to_lower_str(stem);

    const bool hint_sys_e = (lhint.find("system e") != std::string::npos ||
                             lhint.find("system-e") != std::string::npos ||
                             lhint.find("system_e") != std::string::npos ||
                             lstem == "astrofl" || lstem == "hangonjr" || lstem == "tetrisse" ||
                             lstem == "fantzn2" || lstem == "opaopa" || lstem == "ridleofp" ||
                             lstem == "transfmr");
    const bool hint_sys_c = (lhint.find("system c") != std::string::npos ||
                             lhint.find("system-c") != std::string::npos ||
                             lhint.find("system_c") != std::string::npos ||
                             lstem == "columns" || lstem == "columns2" || lstem == "bloxeed" ||
                             lstem == "borench" || lstem == "tantr" || lstem == "twinkle" ||
                             lstem == "puyo" || lstem == "puyopuy2" || lstem == "ichidant" ||
                             lstem == "stackcolumns" || lstem == "ribbit" || lstem == "thunderf");
    const bool hint_mp_mt = (lhint.find("mega play") != std::string::npos ||
                             lhint.find("megaplay") != std::string::npos ||
                             lhint.find("mega-play") != std::string::npos ||
                             lhint.find("mega-tech") != std::string::npos ||
                             lhint.find("megatech") != std::string::npos ||
                             lhint.find("mega tech") != std::string::npos ||
                             lstem.rfind("mp_", 0) == 0 || lstem.rfind("mt_", 0) == 0);
    const bool hint_tera  = (lhint.find("teradrive") != std::string::npos ||
                             lhint.find("tera drive") != std::string::npos ||
                             lhint.find("tera-drive") != std::string::npos);

    auto find_entry = [&](const auto& pred) -> const ArchiveEntry* {
        // First pass: root-level entries only
        for (const auto& e : entries) {
            if (!has_subdir(e.name) && pred(e)) return &e;
        }
        // Second pass: prefer "*c/" subdirectory (e.g. bloxeedc/) then any subdir
        for (const auto& e : entries) {
            std::string ln = to_lower_str(e.name);
            auto sl = ln.find('/');
            if (sl != std::string::npos && sl > 0 && ln[sl - 1] == 'c' && pred(e)) return &e;
        }
        for (const auto& e : entries) {
            if (pred(e)) return &e;
        }
        return nullptr;
    };

    // 1. Standard single Sega ROM file inside archive (e.g. .md/.gen/.sms/.gg/.sg/.sc/.32x/.pico/.bna)
    //    Skip this fast path for MAME arcade sets (which hold split .ic* / .bin chips).
    if (!hint_sys_e && !hint_sys_c && !hint_mp_mt) {
        const ArchiveEntry* best = nullptr;
        for (const auto& e : entries) {
            std::string ext = to_lower_ext(e.name.c_str());
            if (!is_sega_rom_ext(ext) && ext != ".rom") continue;
            if (e.data.empty()) continue;
            if (!best) {
                best = &e;
            } else {
                bool best_sub = has_subdir(best->name);
                bool cur_sub = has_subdir(e.name);
                if (best_sub && !cur_sub) best = &e;
                else if (best_sub == cur_sub && e.data.size() > best->data.size()) best = &e;
            }
        }
        // Verify it's not actually a System C / C2 / Mega Play split pair named *.bin (like ic31.bin + ic32.bin)
        bool has_ic31 = false, has_ic32 = false, has_uh12 = false, has_ui12 = false;
        for (const auto& e : entries) {
            std::string lb = to_lower_str(basename_part(e.name));
            if (lb.find("ic31") != std::string::npos) has_ic31 = true;
            if (lb.find("ic32") != std::string::npos) has_ic32 = true;
            if (lb.find("uh12") != std::string::npos) has_uh12 = true;
            if (lb.find("ui12") != std::string::npos) has_ui12 = true;
        }
        if (best && !(has_ic31 && has_ic32) && !(has_uh12 && has_ui12)) {
            out = best->data;
            if (out.size() >= 0x110 && ci_match_at(out.data(), out.size(), 0x100, "ESAG")) {
                swap16_inplace(out);
            }
            out_name = best->name;
            return true;
        }
    }

    // 2. System E Z80 chip stitching:
    //    0x00000-0x07FFF: ic7/.7 (fixed 32KB), 0x08000-0x0FFFF: zero-padded gap,
    //    0x10000-0x4FFFF: banked ROMs (32KB chips: ic5@10000, ic4@18000, ic3@20000, ic2@28000;
    //                     64KB chips like fantzn2: ic5@10000, ic3@20000, ic4@30000, ic2@40000).
    auto matches_syse_chip = [](const ArchiveEntry& e, int slot) -> bool {
        if (e.data.size() < 8192 || e.data.size() > 65536) return false;
        std::string lb = to_lower_str(basename_part(e.name));
        std::string suf1 = ".ic" + std::to_string(slot);
        std::string suf2 = "." + std::to_string(slot);
        return (lb.size() >= suf1.size() && lb.compare(lb.size() - suf1.size(), suf1.size(), suf1) == 0) ||
               (lb.size() >= suf2.size() && lb.compare(lb.size() - suf2.size(), suf2.size(), suf2) == 0);
    };
    if (hint_sys_e || find_entry([&](const ArchiveEntry& e) { return matches_syse_chip(e, 7); }) != nullptr) {
        const ArchiveEntry* ic7 = find_entry([&](const ArchiveEntry& e) { return matches_syse_chip(e, 7); });
        if (ic7) {
            const ArchiveEntry* ic5 = find_entry([&](const ArchiveEntry& e) { return matches_syse_chip(e, 5); });
            const ArchiveEntry* ic4 = find_entry([&](const ArchiveEntry& e) { return matches_syse_chip(e, 4); });
            const ArchiveEntry* ic3 = find_entry([&](const ArchiveEntry& e) { return matches_syse_chip(e, 3); });
            const ArchiveEntry* ic2 = find_entry([&](const ArchiveEntry& e) { return matches_syse_chip(e, 2); });
            std::vector<uint8_t> stitched(0x50000u, 0x00u);
            auto place = [&](const ArchiveEntry* chip, size_t offset, size_t max_len) {
                if (!chip || chip->data.empty() || offset >= stitched.size()) return;
                size_t n = std::min({chip->data.size(), max_len, stitched.size() - offset});
                std::memcpy(stitched.data() + offset, chip->data.data(), n);
            };
            place(ic7, 0x00000u, 0x08000u);
            const bool banks_64k = (ic5 && ic5->data.size() > 0x8000u);
            if (banks_64k) {
                place(ic5, 0x10000u, 0x10000u);
                place(ic3, 0x20000u, 0x10000u);
                place(ic4, 0x30000u, 0x10000u);
                place(ic2, 0x40000u, 0x10000u);
            } else {
                place(ic5, 0x10000u, 0x08000u);
                place(ic4, 0x18000u, 0x08000u);
                place(ic3, 0x20000u, 0x08000u);
                place(ic2, 0x28000u, 0x08000u);
            }
            out = std::move(stitched);
            out_name = (hint_path && hint_path[0]) ? (std::string(hint_path) + ".sms") : "system_e.sms";
            return true;
        }
    }

    // Helper: attach 32KB Mega Play game instruction ROM at $300000-$30FFFF (each byte duplicated)
    auto attach_megaplay_inst_rom = [&](std::vector<uint8_t>& rom_buf) {
        const bool is_mp = (lhint.find("mega play") != std::string::npos ||
                            lhint.find("megaplay") != std::string::npos ||
                            lhint.find("mega-play") != std::string::npos ||
                            lhint.find("mega_play") != std::string::npos ||
                            lstem.rfind("mp_", 0) == 0);
        const ArchiveEntry* inst = nullptr;
        for (const auto& e : entries) {
            if (has_subdir(e.name)) continue;
            if (e.data.size() != 0x8000u) continue;
            std::string lb = to_lower_str(basename_part(e.name));
            if (lb.find("15294") != std::string::npos) continue; // Mega Play BIOS
            if (lb.find("15175") != std::string::npos ||
                (lb.size() >= 4 && lb.compare(lb.size() - 4, 4, ".ic3") == 0) ||
                (is_mp && lb.size() >= 4 && lb.compare(lb.size() - 4, 4, ".ic2") == 0)) {
                inst = &e;
                break;
            }
        }
        if (!is_mp && !inst) return;
        if (rom_buf.size() < 0x400000u) {
            rom_buf.resize(0x400000u, 0xFFu);
        }
        if (inst) {
            for (size_t i = 0; i < 0x8000u; ++i) {
                uint8_t b = inst->data[i];
                rom_buf[0x300000u + i * 2u]      = b;
                rom_buf[0x300000u + i * 2u + 1u] = b;
            }
        }
    };

    // 3. Mega-Tech / Mega Play single 16-bit ROM chip (.ic1 >= 256KB, byte-swapped "ESAG" or raw "SEGA")
    {
        const ArchiveEntry* big_ic1 = nullptr;
        for (const auto& e : entries) {
            if (has_subdir(e.name)) continue;
            if (e.data.size() < 262144) continue;
            std::string lb = to_lower_str(basename_part(e.name));
            if (lb.find("15294") != std::string::npos) continue; // Mega Play BIOS
            if (lb.size() >= 4 && lb.compare(lb.size() - 4, 4, ".ic1") == 0) {
                if (ci_match_at(e.data.data(), e.data.size(), 0x100, "ESAG") ||
                    ci_match_at(e.data.data(), e.data.size(), 0x100, "SEGA")) {
                    if (!big_ic1 || e.data.size() > big_ic1->data.size()) big_ic1 = &e;
                }
            }
        }
        if (big_ic1) {
            out = big_ic1->data;
            if (ci_match_at(out.data(), out.size(), 0x100, "ESAG")) {
                swap16_inplace(out);
            }
            attach_megaplay_inst_rom(out);
            out_name = (hint_path && hint_path[0]) ? std::string(hint_path) : big_ic1->name;
            return true;
        }
    }

    // 4. Mega Play split 68K even/odd ROM pairs (*.ic1 + *.ic2 of equal size >= 128KB, excluding 15294 BIOS)
    {
        const ArchiveEntry* mp_ic1 = nullptr;
        const ArchiveEntry* mp_ic2 = nullptr;
        for (const auto& e : entries) {
            if (has_subdir(e.name)) continue;
            if (e.data.size() < 131072) continue;
            std::string lb = to_lower_str(basename_part(e.name));
            if (lb.find("15294") != std::string::npos) continue;
            if (lb.size() >= 4 && lb.compare(lb.size() - 4, 4, ".ic1") == 0) mp_ic1 = &e;
            if (lb.size() >= 4 && lb.compare(lb.size() - 4, 4, ".ic2") == 0) mp_ic2 = &e;
        }
        if (mp_ic1 && mp_ic2 && mp_ic1->data.size() == mp_ic2->data.size()) {
            out = interleave_68k_pair(mp_ic1->data, mp_ic2->data);
            attach_megaplay_inst_rom(out);
            out_name = (hint_path && hint_path[0]) ? std::string(hint_path) : mp_ic1->name;
            return true;
        }
    }

    // 5. System C / System C2 split 68K ROM pairs (ic31+ic32 [+ ic33+ic34], or uh12+ui12)
    auto find_pair_in_dir = [&](const std::string& tag_odd, const std::string& tag_even,
                                const ArchiveEntry*& out_odd, const ArchiveEntry*& out_even) -> bool {
        out_odd = nullptr;
        out_even = nullptr;
        auto match_in_scope = [&](const std::string& scope_prefix) -> bool {
            const ArchiveEntry* a = nullptr;
            const ArchiveEntry* b = nullptr;
            for (const auto& e : entries) {
                std::string ln = to_lower_str(e.name);
                if (scope_prefix.empty()) {
                    if (has_subdir(ln)) continue;
                } else {
                    if (ln.rfind(scope_prefix, 0) != 0) continue;
                }
                if (e.data.size() < 65536) continue;
                std::string lb = basename_part(ln);
                if (lb.find(tag_odd) != std::string::npos) a = &e;
                if (lb.find(tag_even) != std::string::npos) b = &e;
            }
            if (a && b && a->data.size() == b->data.size()) {
                out_odd = a;
                out_even = b;
                return true;
            }
            return false;
        };
        if (match_in_scope("")) return true;
        // Prefer System C subdir (e.g. "bloxeedc/") over other clones
        std::vector<std::string> dirs;
        for (const auto& e : entries) {
            std::string ln = to_lower_str(e.name);
            auto sl = ln.find('/');
            if (sl != std::string::npos) {
                std::string pref = ln.substr(0, sl + 1);
                if (std::find(dirs.begin(), dirs.end(), pref) == dirs.end()) dirs.push_back(pref);
            }
        }
        std::sort(dirs.begin(), dirs.end(), [](const std::string& a, const std::string& b) {
            bool ac = (a.size() >= 2 && a[a.size() - 2] == 'c');
            bool bc = (b.size() >= 2 && b[b.size() - 2] == 'c');
            if (ac != bc) return ac;
            return a < b;
        });
        for (const auto& d : dirs) {
            if (match_in_scope(d)) return true;
        }
        return false;
    };

    {
        const ArchiveEntry* odd1 = nullptr;
        const ArchiveEntry* even1 = nullptr;
        if (find_pair_in_dir("ic31", "ic32", odd1, even1)) {
            std::vector<uint8_t> combined = interleave_68k_pair(odd1->data, even1->data);
            // Also stitch ic33 + ic34 from the same scope if present (e.g. tantr.zip, bloxeedc)
            std::string scope;
            std::string l1 = to_lower_str(odd1->name);
            auto sl = l1.find('/');
            if (sl != std::string::npos) scope = l1.substr(0, sl + 1);
            const ArchiveEntry* odd2 = nullptr;
            const ArchiveEntry* even2 = nullptr;
            const ArchiveEntry* upd_ic4 = nullptr;
            for (const auto& e : entries) {
                std::string ln = to_lower_str(e.name);
                if (scope.empty()) {
                    if (has_subdir(ln)) continue;
                } else {
                    if (ln.rfind(scope, 0) != 0) continue;
                }
                std::string lb = basename_part(ln);
                if (e.data.size() >= 32768 && lb.size() >= 4 &&
                    lb.compare(lb.size() - 4, 4, ".ic4") == 0) {
                    upd_ic4 = &e;
                }
                if (e.data.size() < 65536) continue;
                if (lb.find("ic33") != std::string::npos) odd2 = &e;
                if (lb.find("ic34") != std::string::npos) even2 = &e;
            }
            if (!upd_ic4 && !scope.empty()) {
                for (const auto& e : entries) {
                    if (has_subdir(e.name) || e.data.size() < 32768) continue;
                    std::string lb = to_lower_str(basename_part(e.name));
                    if (lb.size() >= 4 && lb.compare(lb.size() - 4, 4, ".ic4") == 0) {
                        upd_ic4 = &e;
                        break;
                    }
                }
            }
            if (upd_ic4 && out_aux_rom) {
                *out_aux_rom = upd_ic4->data;
            }
            if (odd2 && even2 && odd2->data.size() == even2->data.size()) {
                auto part2 = interleave_68k_pair(odd2->data, even2->data);
                // System C2 games with uPD7759 and 256KB base (e.g. puyo) map ic33+ic34 at 0x100000
                if (upd_ic4 && combined.size() < 0x100000u) {
                    combined.resize(0x100000u, 0xFFu);
                }
                combined.insert(combined.end(), part2.begin(), part2.end());
            }
            out = std::move(combined);
            out_name = (hint_path && hint_path[0]) ? std::string(hint_path) : odd1->name;
            return true;
        }
        if (find_pair_in_dir("uh12", "ui12", odd1, even1)) {
            out = interleave_68k_pair(odd1->data, even1->data);
            out_name = (hint_path && hint_path[0]) ? std::string(hint_path) : odd1->name;
            return true;
        }
    }

    // 6. TeraDrive floppy / disk images (.ima / .img) inside zip
    if (hint_tera) {
        const ArchiveEntry* best_disk = nullptr;
        for (const auto& e : entries) {
            std::string ext = to_lower_ext(e.name.c_str());
            if ((ext == ".ima" || ext == ".img" || ext == ".bin" || ext == ".md") && !e.data.empty()) {
                if (!best_disk || e.name < best_disk->name) best_disk = &e;
            }
        }
        if (best_disk) {
            out = best_disk->data;
            out_name = (hint_path && hint_path[0]) ? std::string(hint_path) : best_disk->name;
            return true;
        }
    }

    // 7. Generic fallback: largest root-level binary >= 8KB (excluding tiny PALs)
    const ArchiveEntry* largest = nullptr;
    for (const auto& e : entries) {
        if (e.data.size() < 8192) continue;
        if (!largest) {
            largest = &e;
        } else {
            bool lsub = has_subdir(largest->name);
            bool csub = has_subdir(e.name);
            if (lsub && !csub) largest = &e;
            else if (lsub == csub && e.data.size() > largest->data.size()) largest = &e;
        }
    }
    if (largest) {
        out = largest->data;
        if (out.size() >= 0x110 && ci_match_at(out.data(), out.size(), 0x100, "ESAG")) {
            swap16_inplace(out);
        }
        out_name = (hint_path && hint_path[0]) ? std::string(hint_path) : largest->name;
        return true;
    }
    return false;
}

// ==================== Minimal Self-Contained .7z Parser using storm_lzma ====================
struct SzReader {
    const uint8_t* p = nullptr;
    size_t len = 0;
    size_t pos = 0;

    bool eof() const { return pos >= len; }
    bool read_u8(uint8_t& out) {
        if (pos >= len) return false;
        out = p[pos++];
        return true;
    }
    bool read_bytes(uint8_t* dst, size_t n) {
        if (pos + n > len) return false;
        std::memcpy(dst, p + pos, n);
        pos += n;
        return true;
    }
    bool skip(size_t n) {
        if (pos + n > len) return false;
        pos += n;
        return true;
    }
    bool read_num(uint64_t& out) {
        uint8_t first = 0;
        if (!read_u8(first)) return false;
        uint8_t mask = 0x80u;
        uint64_t value = 0;
        for (int i = 0; i < 8; ++i) {
            if ((first & mask) == 0) {
                uint64_t high = first & (mask - 1u);
                out = value | (high << (8 * i));
                return true;
            }
            uint8_t next = 0;
            if (!read_u8(next)) return false;
            value |= static_cast<uint64_t>(next) << (8 * i);
            mask >>= 1;
        }
        out = value;
        return true;
    }
};

static void* sz_alloc(ISzAllocPtr, size_t size) { return std::malloc(size); }
static void  sz_free(ISzAllocPtr, void* addr) { std::free(addr); }
static const ISzAlloc g_sz_alloc = { sz_alloc, sz_free };

static bool decode_lzma_stream(const uint8_t* src, size_t src_len,
                               const uint8_t* props, size_t props_len,
                               size_t out_len, std::vector<uint8_t>& out) {
    if (!src || !props || props_len < LZMA_PROPS_SIZE || out_len == 0 || out_len > 64u * 1024u * 1024u) {
        return false;
    }
    out.resize(out_len);
    SizeT dst_sz = out_len;
    SizeT src_sz = src_len;
    ELzmaStatus status = LZMA_STATUS_NOT_SPECIFIED;
    SRes res = LzmaDecode(out.data(), &dst_sz, src, &src_sz, props, static_cast<unsigned>(props_len),
                          LZMA_FINISH_END, &status, &g_sz_alloc);
    if (res != SZ_OK && dst_sz < out_len) {
        out.clear();
        return false;
    }
    out.resize(dst_sz);
    return true;
}

static bool decode_lzma2_stream(const uint8_t* src, size_t src_len, uint8_t prop_byte,
                                size_t out_len, std::vector<uint8_t>& out) {
    if (!src || out_len == 0 || out_len > 64u * 1024u * 1024u) return false;
    uint32_t dict_size = (prop_byte >= 40) ? 0xFFFFFFFFu : ((2u | (prop_byte & 1u)) << (prop_byte / 2 + 11));
    if (dict_size > 64u * 1024u * 1024u) dict_size = 64u * 1024u * 1024u;
    out.clear();
    out.reserve(out_len);

    CLzmaDec dec;
    LzmaDec_Construct(&dec);
    bool dec_inited = false;
    size_t pos = 0;
    while (pos < src_len && out.size() < out_len) {
        uint8_t ctrl = src[pos++];
        if (ctrl == 0x00u) break; // End of stream
        if (ctrl == 0x01u || ctrl == 0x02u) {
            if (pos + 2 > src_len) break;
            size_t chunk = (static_cast<size_t>(src[pos]) << 8) + src[pos + 1] + 1;
            pos += 2;
            if (pos + chunk > src_len) break;
            out.insert(out.end(), src + pos, src + pos + chunk);
            pos += chunk;
            if (ctrl == 0x01u && dec_inited) LzmaDec_Init(&dec);
        } else if (ctrl >= 0x80u) {
            if (pos + 4 > src_len) break;
            size_t uncomp = ((static_cast<size_t>(ctrl & 0x1Fu) << 16) |
                             (static_cast<size_t>(src[pos]) << 8) |
                             static_cast<size_t>(src[pos + 1])) + 1;
            size_t comp = ((static_cast<size_t>(src[pos + 2]) << 8) |
                           static_cast<size_t>(src[pos + 3])) + 1;
            pos += 4;
            bool has_props = (ctrl >= 0xC0u);
            if (has_props) {
                if (pos >= src_len) break;
                uint8_t lp_lc_pb = src[pos++];
                uint8_t props5[5];
                props5[0] = lp_lc_pb;
                wr_le32(props5 + 1, dict_size);
                if (dec_inited) LzmaDec_Free(&dec, &g_sz_alloc);
                if (LzmaDec_Allocate(&dec, props5, 5, &g_sz_alloc) != SZ_OK) return false;
                LzmaDec_Init(&dec);
                dec_inited = true;
            } else if (!dec_inited) {
                break;
            } else if (ctrl >= 0xA0u) {
                LzmaDec_Init(&dec);
            }
            if (pos + comp > src_len) break;
            size_t old_sz = out.size();
            out.resize(old_sz + uncomp);
            SizeT dst_sz = uncomp;
            SizeT in_sz = comp;
            ELzmaStatus status = LZMA_STATUS_NOT_SPECIFIED;
            SRes r = LzmaDec_DecodeToBuf(&dec, out.data() + old_sz, &dst_sz,
                                         src + pos, &in_sz, LZMA_FINISH_END, &status);
            pos += comp;
            out.resize(old_sz + dst_sz);
            if (r != SZ_OK && dst_sz == 0) {
                if (dec_inited) LzmaDec_Free(&dec, &g_sz_alloc);
                return false;
            }
        } else {
            break;
        }
    }
    if (dec_inited) LzmaDec_Free(&dec, &g_sz_alloc);
    return !out.empty();
}

struct SzFolder {
    std::vector<uint8_t> codec_id;
    std::vector<uint8_t> props;
    uint64_t unpack_size = 0;
    uint64_t num_substreams = 1;
    std::vector<uint64_t> substream_sizes;
};

struct SzStreamsInfo {
    uint64_t pack_pos = 0;
    std::vector<uint64_t> pack_sizes;
    std::vector<SzFolder> folders;
};

static bool parse_7z_streams_info(SzReader& r, SzStreamsInfo& info) {
    uint8_t nid = 0;
    while (r.read_u8(nid)) {
        if (nid == 0x00u) return true; // kEnd
        if (nid == 0x06u) { // kPackInfo
            if (!r.read_num(info.pack_pos)) return false;
            uint64_t num_pack = 0;
            if (!r.read_num(num_pack) || num_pack > 1024) return false;
            uint8_t sub = 0;
            while (r.read_u8(sub) && sub != 0x00u) {
                if (sub == 0x09u) { // kSize
                    info.pack_sizes.resize(static_cast<size_t>(num_pack));
                    for (size_t i = 0; i < num_pack; ++i) {
                        if (!r.read_num(info.pack_sizes[i])) return false;
                    }
                } else if (sub == 0x0Au) { // kCRC
                    uint8_t all_def = 0;
                    if (!r.read_u8(all_def)) return false;
                    size_t n_crc = static_cast<size_t>(num_pack);
                    if (!all_def) {
                        size_t bm = (n_crc + 7) / 8;
                        n_crc = 0;
                        for (size_t i = 0; i < bm; ++i) {
                            uint8_t b = 0;
                            if (!r.read_u8(b)) return false;
                            for (int k = 0; k < 8; ++k) if (b & (1u << k)) ++n_crc;
                        }
                    }
                    if (!r.skip(n_crc * 4)) return false;
                } else {
                    return false;
                }
            }
        } else if (nid == 0x07u) { // kUnpackInfo
            uint8_t sub = 0;
            while (r.read_u8(sub) && sub != 0x00u) {
                if (sub == 0x0Bu) { // kFolder
                    uint64_t num_folders = 0;
                    uint8_t ext = 0;
                    if (!r.read_num(num_folders) || num_folders > 1024 || !r.read_u8(ext) || ext != 0) return false;
                    info.folders.resize(static_cast<size_t>(num_folders));
                    for (size_t fi = 0; fi < num_folders; ++fi) {
                        uint64_t num_coders = 0;
                        if (!r.read_num(num_coders) || num_coders == 0 || num_coders > 16) return false;
                        uint64_t total_in = 0, total_out = 0;
                        for (size_t ci = 0; ci < num_coders; ++ci) {
                            uint8_t flags = 0;
                            if (!r.read_u8(flags)) return false;
                            size_t id_sz = flags & 0x0Fu;
                            std::vector<uint8_t> cid(id_sz);
                            if (!r.read_bytes(cid.data(), id_sz)) return false;
                            uint64_t cin = 1, cout = 1;
                            if (flags & 0x10u) {
                                if (!r.read_num(cin) || !r.read_num(cout)) return false;
                            }
                            std::vector<uint8_t> cprops;
                            if (flags & 0x20u) {
                                uint64_t psz = 0;
                                if (!r.read_num(psz) || psz > 4096) return false;
                                cprops.resize(static_cast<size_t>(psz));
                                if (!r.read_bytes(cprops.data(), static_cast<size_t>(psz))) return false;
                            }
                            if (ci == 0) {
                                info.folders[fi].codec_id = std::move(cid);
                                info.folders[fi].props = std::move(cprops);
                            }
                            total_in += cin;
                            total_out += cout;
                        }
                        for (uint64_t bp = 0; bp + 1 < total_out; ++bp) {
                            uint64_t a = 0, b = 0;
                            if (!r.read_num(a) || !r.read_num(b)) return false;
                        }
                        uint64_t packed_streams = (total_in > (total_out - 1)) ? (total_in - (total_out - 1)) : 1;
                        if (packed_streams > 1) {
                            for (uint64_t ps = 0; ps < packed_streams; ++ps) {
                                uint64_t idx = 0;
                                if (!r.read_num(idx)) return false;
                            }
                        }
                    }
                } else if (sub == 0x0Cu) { // kCodersUnpackSize
                    for (auto& f : info.folders) {
                        if (!r.read_num(f.unpack_size)) return false;
                    }
                } else if (sub == 0x0Au) { // kCRC
                    uint8_t all_def = 0;
                    if (!r.read_u8(all_def)) return false;
                    size_t n_crc = info.folders.size();
                    if (!all_def) {
                        size_t bm = (n_crc + 7) / 8;
                        n_crc = 0;
                        for (size_t i = 0; i < bm; ++i) {
                            uint8_t b = 0;
                            if (!r.read_u8(b)) return false;
                            for (int k = 0; k < 8; ++k) if (b & (1u << k)) ++n_crc;
                        }
                    }
                    if (!r.skip(n_crc * 4)) return false;
                } else {
                    return false;
                }
            }
        } else if (nid == 0x08u) { // kSubStreamsInfo
            uint8_t sub = 0;
            while (r.read_u8(sub) && sub != 0x00u) {
                if (sub == 0x0Du) { // kNumUnpackStream
                    for (auto& f : info.folders) {
                        if (!r.read_num(f.num_substreams)) return false;
                    }
                } else if (sub == 0x09u) { // kSize
                    for (auto& f : info.folders) {
                        f.substream_sizes.clear();
                        uint64_t sum = 0;
                        for (uint64_t si = 0; si + 1 < f.num_substreams; ++si) {
                            uint64_t sz = 0;
                            if (!r.read_num(sz)) return false;
                            f.substream_sizes.push_back(sz);
                            sum += sz;
                        }
                        if (f.num_substreams > 0) {
                            f.substream_sizes.push_back(f.unpack_size > sum ? (f.unpack_size - sum) : 0);
                        }
                    }
                } else if (sub == 0x0Au) { // kCRC
                    size_t total_unknown = 0;
                    for (const auto& f : info.folders) total_unknown += static_cast<size_t>(f.num_substreams);
                    uint8_t all_def = 0;
                    if (!r.read_u8(all_def)) return false;
                    size_t n_crc = total_unknown;
                    if (!all_def) {
                        size_t bm = (total_unknown + 7) / 8;
                        n_crc = 0;
                        for (size_t i = 0; i < bm; ++i) {
                            uint8_t b = 0;
                            if (!r.read_u8(b)) return false;
                            for (int k = 0; k < 8; ++k) if (b & (1u << k)) ++n_crc;
                        }
                    }
                    if (!r.skip(n_crc * 4)) return false;
                } else {
                    return false;
                }
            }
        } else {
            return false;
        }
    }
    return false;
}

static bool decode_7z_folder(const uint8_t* archive, size_t archive_len,
                             uint64_t data_offset, uint64_t pack_size,
                             const SzFolder& folder, std::vector<uint8_t>& out) {
    if (data_offset + pack_size > archive_len) return false;
    const uint8_t* src = archive + data_offset;
    const size_t src_len = static_cast<size_t>(pack_size);
    const size_t out_len = static_cast<size_t>(folder.unpack_size);
    if (out_len == 0 || out_len > 64u * 1024u * 1024u) return false;

    // Copy codec {00}
    if (folder.codec_id.size() == 1 && folder.codec_id[0] == 0x00u) {
        if (src_len < out_len) return false;
        out.assign(src, src + out_len);
        return true;
    }
    // LZMA {03, 01, 01}
    if (folder.codec_id.size() == 3 && folder.codec_id[0] == 0x03u &&
        folder.codec_id[1] == 0x01u && folder.codec_id[2] == 0x01u) {
        return decode_lzma_stream(src, src_len, folder.props.data(), folder.props.size(), out_len, out);
    }
    // LZMA2 {21}
    if (folder.codec_id.size() == 1 && folder.codec_id[0] == 0x21u && !folder.props.empty()) {
        return decode_lzma2_stream(src, src_len, folder.props[0], out_len, out);
    }
    // Deflate {04, 01, 08}
    if (folder.codec_id.size() == 3 && folder.codec_id[0] == 0x04u &&
        folder.codec_id[1] == 0x01u && folder.codec_id[2] == 0x08u) {
        out.resize(out_len);
        z_stream zs{};
        zs.next_in = const_cast<Bytef*>(src);
        zs.avail_in = static_cast<uInt>(src_len);
        zs.next_out = out.data();
        zs.avail_out = static_cast<uInt>(out_len);
        if (inflateInit2(&zs, -MAX_WBITS) == Z_OK) {
            int rc = inflate(&zs, Z_FINISH);
            inflateEnd(&zs);
            if (rc == Z_STREAM_END || zs.total_out == out_len) {
                out.resize(zs.total_out);
                return true;
            }
        }
        out.clear();
        return false;
    }
    return false;
}

// ==================== RetroAchievements libchdr CD Reader ====================
struct ChdTrackHandle {
    chd_file* chd = nullptr;
    uint32_t hunk_bytes = 0;
    uint32_t frames_per_hunk = 0;
    uint32_t first_sector = 0;
    uint32_t total_frames = 0;
    uint32_t sector_data_offset = 16; // 16 for Mode1/2352, 24 for Mode2/2352, 0 for 2048 cooked
    int64_t cached_hunk = -1;
    std::vector<uint8_t> hunk_buf;
    bool is_default = false;
    void* default_handle = nullptr;
};

static rc_hash_cdreader_t g_default_cdreader{};
static std::once_flag g_ra_cdreader_once;

static void* RC_CCONV storm_chd_open_track(const char* path, uint32_t track) {
    if (!path || !path[0]) return nullptr;
    std::string ext = to_lower_ext(path);
    if (ext != ".chd") {
        if (!g_default_cdreader.open_track) return nullptr;
        void* dh = g_default_cdreader.open_track(path, track);
        if (!dh) return nullptr;
        auto* h = new ChdTrackHandle();
        h->is_default = true;
        h->default_handle = dh;
        return h;
    }

    chd_file* chd = nullptr;
    if (chd_open(path, CHD_OPEN_READ, nullptr, &chd) != CHDERR_NONE || !chd) return nullptr;
    const chd_header* hdr = chd_get_header(chd);
    if (!hdr || hdr->hunkbytes == 0) {
        chd_close(chd);
        return nullptr;
    }

    uint32_t cur_lba = 0;
    uint32_t chosen_lba = 0;
    uint32_t chosen_frames = 0;
    uint32_t chosen_offset = 16;
    bool found = false;

    for (uint32_t idx = 0; idx < 99; ++idx) {
        char meta[512] = {};
        uint32_t result_len = 0;
        chd_error err = chd_get_metadata(chd, CDROM_TRACK_METADATA2_TAG, idx, meta, sizeof(meta) - 1, &result_len, nullptr, nullptr);
        if (err != CHDERR_NONE) {
            err = chd_get_metadata(chd, CDROM_TRACK_METADATA_TAG, idx, meta, sizeof(meta) - 1, &result_len, nullptr, nullptr);
        }
        if (err != CHDERR_NONE) break;
        meta[std::min<size_t>(result_len, sizeof(meta) - 1)] = '\0';

        int trk_num = 0, frames = 0, pregap = 0;
        char type[64] = {}, subtype[64] = {};
        std::sscanf(meta, "TRACK:%d TYPE:%63s SUBTYPE:%63s FRAMES:%d PREGAP:%d",
                    &trk_num, type, subtype, &frames, &pregap);
        if (trk_num <= 0 || frames <= 0) continue;

        bool is_audio = (std::strstr(type, "AUDIO") != nullptr);
        uint32_t data_off = 16;
        if (std::strstr(type, "MODE1_RAW") != nullptr) data_off = 16;
        else if (std::strstr(type, "MODE2_RAW") != nullptr) data_off = 24;
        else if (std::strstr(type, "MODE1") != nullptr || std::strstr(type, "MODE2_FORM1") != nullptr) data_off = 0;

        uint32_t track_lba = cur_lba + static_cast<uint32_t>(std::max(0, pregap));
        bool match = false;
        if (track == RC_HASH_CDTRACK_FIRST_DATA) {
            match = !is_audio && !found;
        } else if (track == RC_HASH_CDTRACK_LAST) {
            match = true;
        } else if (track == RC_HASH_CDTRACK_LARGEST) {
            match = !found || static_cast<uint32_t>(frames) > chosen_frames;
        } else {
            match = (static_cast<uint32_t>(trk_num) == track);
        }
        if (match) {
            chosen_lba = track_lba;
            chosen_frames = static_cast<uint32_t>(frames);
            chosen_offset = data_off;
            found = true;
            if (track != RC_HASH_CDTRACK_LAST && track != RC_HASH_CDTRACK_LARGEST) break;
        }
        // CHD CD tracks are padded to 4-frame boundaries
        uint32_t padded = (static_cast<uint32_t>(frames) + 3u) & ~3u;
        cur_lba += padded;
    }

    if (!found) {
        chosen_lba = 0;
        chosen_frames = hdr->totalhunks * (hdr->hunkbytes / 2448u);
        chosen_offset = 16;
    }

    auto* h = new ChdTrackHandle();
    h->chd = chd;
    h->hunk_bytes = hdr->hunkbytes;
    h->frames_per_hunk = std::max<uint32_t>(1u, hdr->hunkbytes / 2448u);
    h->first_sector = chosen_lba;
    h->total_frames = chosen_frames;
    h->sector_data_offset = chosen_offset;
    h->hunk_buf.resize(hdr->hunkbytes);
    return h;
}

static size_t RC_CCONV storm_chd_read_sector(void* track_handle, uint32_t sector, void* buffer, size_t requested_bytes) {
    auto* h = static_cast<ChdTrackHandle*>(track_handle);
    if (!h || !buffer || requested_bytes == 0) return 0;
    if (h->is_default) {
        return g_default_cdreader.read_sector ? g_default_cdreader.read_sector(h->default_handle, sector, buffer, requested_bytes) : 0;
    }
    if (!h->chd || h->frames_per_hunk == 0) return 0;
    size_t total_read = 0;
    uint8_t* dst = static_cast<uint8_t*>(buffer);
    while (total_read < requested_bytes) {
        uint32_t cur_sec = sector + static_cast<uint32_t>(total_read / 2048u);
        uint32_t hunk_idx = cur_sec / h->frames_per_hunk;
        uint32_t frame_in_hunk = cur_sec % h->frames_per_hunk;
        if (h->cached_hunk != static_cast<int64_t>(hunk_idx)) {
            if (chd_read(h->chd, hunk_idx, h->hunk_buf.data()) != CHDERR_NONE) break;
            h->cached_hunk = static_cast<int64_t>(hunk_idx);
        }
        size_t frame_base = static_cast<size_t>(frame_in_hunk) * 2448u;
        size_t data_pos = frame_base + h->sector_data_offset;
        if (data_pos + 2048u > h->hunk_buf.size()) break;
        size_t chunk = std::min<size_t>(2048u, requested_bytes - total_read);
        std::memcpy(dst + total_read, h->hunk_buf.data() + data_pos, chunk);
        total_read += chunk;
    }
    return total_read;
}

static uint32_t RC_CCONV storm_chd_first_track_sector(void* track_handle) {
    auto* h = static_cast<ChdTrackHandle*>(track_handle);
    if (!h) return 0;
    if (h->is_default) {
        return g_default_cdreader.first_track_sector ? g_default_cdreader.first_track_sector(h->default_handle) : 0;
    }
    return h->first_sector;
}

static void RC_CCONV storm_chd_close_track(void* track_handle) {
    auto* h = static_cast<ChdTrackHandle*>(track_handle);
    if (!h) return;
    if (h->is_default) {
        if (g_default_cdreader.close_track && h->default_handle) {
            g_default_cdreader.close_track(h->default_handle);
        }
    } else if (h->chd) {
        chd_close(h->chd);
    }
    delete h;
}

} // namespace

FILE* storm_fopen_utf8(const char* path, const char* mode) {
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

std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    std::string ext = s.substr(dot);
    for (char& c : ext) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return ext;
}

std::string extract_dir_part(const std::string& path) {
    auto pos = path.find_last_of("/\\");
    return (pos == std::string::npos) ? std::string(".") : path.substr(0, pos);
}

std::string extract_stem_part(const std::string& path) {
    auto slash = path.find_last_of("/\\");
    std::string base = (slash == std::string::npos) ? path : path.substr(slash + 1);
    auto dot = base.rfind('.');
    return (dot == std::string::npos) ? base : base.substr(0, dot);
}

bool is_sega_rom_ext(const std::string& ext) {
    return ext == ".md" || ext == ".gen" || ext == ".smd" || ext == ".bin" ||
           ext == ".32x" || ext == ".sms" || ext == ".gg" || ext == ".sg" ||
           ext == ".sc" || ext == ".pico" || ext == ".bna";
}

bool is_disc_extension(const std::string& ext) {
    return ext == ".chd" || ext == ".cue" || ext == ".iso" || ext == ".m3u";
}

bool read_file_bytes(const char* path, std::vector<uint8_t>& out) {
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

bool write_file_atomic(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || (!data && size > 0)) return false;
    std::string tmp_path = std::string(path) + ".tmp";
    FILE* f = storm_fopen_utf8(tmp_path.c_str(), "wb");
    if (!f) return false;
    size_t wrote = (size > 0) ? std::fwrite(data, 1, size, f) : 0;
    bool flush_ok = (std::fflush(f) == 0);
#ifdef _WIN32
    bool sync_ok = (_commit(_fileno(f)) == 0);
#else
    bool sync_ok = (fsync(fileno(f)) == 0);
#endif
    bool close_ok = (std::fclose(f) == 0);
    if (wrote != size || !flush_ok || !sync_ok || !close_ok) {
        std::remove(tmp_path.c_str());
        return false;
    }
#ifdef _WIN32
    int wtmp_len = MultiByteToWideChar(CP_UTF8, 0, tmp_path.c_str(), -1, nullptr, 0);
    int wdst_len = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    if (wtmp_len > 0 && wdst_len > 0) {
        std::wstring wtmp(static_cast<size_t>(wtmp_len), L'\0');
        std::wstring wdst(static_cast<size_t>(wdst_len), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, tmp_path.c_str(), -1, &wtmp[0], wtmp_len);
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wdst[0], wdst_len);
        if (MoveFileExW(wtmp.c_str(), wdst.c_str(), MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH)) {
            return true;
        }
        DeleteFileW(wtmp.c_str());
        return false;
    }
#endif
    if (std::rename(tmp_path.c_str(), path) == 0) {
        return true;
    }
    std::remove(tmp_path.c_str());
    return false;
}

bool write_stmc_file(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data || size == 0) return false;
    std::vector<uint8_t> wrapped(size + 12);
    std::memcpy(wrapped.data(), data, size);
    const uint32_t crc = calc_crc32(static_cast<const uint8_t*>(data), size);
    wrapped[size + 0] = 'S';
    wrapped[size + 1] = 'T';
    wrapped[size + 2] = 'M';
    wrapped[size + 3] = 'C';
    wr_le32(&wrapped[size + 4], static_cast<uint32_t>(size));
    wr_le32(&wrapped[size + 8], crc);
    return write_file_atomic(path, wrapped.data(), wrapped.size());
}

int read_stmc_file(const char* path, std::vector<uint8_t>& out) {
    std::vector<uint8_t> raw;
    if (!read_file_bytes(path, raw) || raw.empty()) return 0;
    if (raw.size() >= 12) {
        const size_t t = raw.size() - 12;
        if (raw[t] == 'S' && raw[t + 1] == 'T' && raw[t + 2] == 'M' && raw[t + 3] == 'C') {
            uint32_t expected_len = rd_le32(&raw[t + 4]);
            uint32_t expected_crc = rd_le32(&raw[t + 8]);
            if (expected_len != t) {
                return -1; // Corrupted / truncated STMC savestate
            }
            uint32_t actual_crc = calc_crc32(raw.data(), expected_len);
            if (actual_crc != expected_crc) {
                return -1; // Tampered / bit-rotted STMC savestate
            }
            raw.resize(expected_len);
            out = std::move(raw);
            return 1;
        }
    }
    // Legacy raw savestate without STMC trailer
    out = std::move(raw);
    return 1;
}

bool extract_rom_from_zip_buffer(const uint8_t* zip_data, size_t zip_size, const char* hint_path,
                                 std::vector<uint8_t>& out, std::string& out_name,
                                 std::vector<uint8_t>* out_aux_rom) {
    if (!zip_data || zip_size < 22) return false;
    size_t eocd = std::string::npos;
    size_t min_off = (zip_size > 65557) ? (zip_size - 65557) : 0;
    for (size_t i = zip_size - 22; i >= min_off; --i) {
        if (zip_data[i] == 0x50 && zip_data[i + 1] == 0x4B &&
            zip_data[i + 2] == 0x05 && zip_data[i + 3] == 0x06) {
            eocd = i;
            break;
        }
        if (i == 0) break;
    }
    if (eocd == std::string::npos) return false;

    uint16_t entries_cnt = rd_le16(&zip_data[eocd + 10]);
    uint32_t cd_off = rd_le32(&zip_data[eocd + 16]);
    size_t pos = cd_off;
    std::vector<ArchiveEntry> entries;
    entries.reserve(std::min<uint16_t>(entries_cnt, 64));

    for (uint16_t idx = 0; idx < entries_cnt && pos + 46 <= zip_size; ++idx) {
        if (zip_data[pos] != 0x50 || zip_data[pos + 1] != 0x4B ||
            zip_data[pos + 2] != 0x01 || zip_data[pos + 3] != 0x02) break;
        uint16_t method = rd_le16(&zip_data[pos + 10]);
        uint32_t comp_sz = rd_le32(&zip_data[pos + 20]);
        uint32_t uncomp_sz = rd_le32(&zip_data[pos + 24]);
        uint16_t fn_len = rd_le16(&zip_data[pos + 28]);
        uint16_t ex_len = rd_le16(&zip_data[pos + 30]);
        uint16_t cm_len = rd_le16(&zip_data[pos + 32]);
        uint32_t lfh_off = rd_le32(&zip_data[pos + 42]);
        if (pos + 46 + fn_len > zip_size) break;
        std::string fname(reinterpret_cast<const char*>(&zip_data[pos + 46]), fn_len);
        pos += 46 + fn_len + ex_len + cm_len;

        if (fname.empty() || fname.back() == '/') continue;
        if (lfh_off + 30 > zip_size) continue;
        if (zip_data[lfh_off] != 0x50 || zip_data[lfh_off + 1] != 0x4B ||
            zip_data[lfh_off + 2] != 0x03 || zip_data[lfh_off + 3] != 0x04) continue;
        uint16_t l_fn = rd_le16(&zip_data[lfh_off + 26]);
        uint16_t l_ex = rd_le16(&zip_data[lfh_off + 28]);
        size_t data_off = static_cast<size_t>(lfh_off) + 30 + l_fn + l_ex;
        if (data_off + comp_sz > zip_size || uncomp_sz == 0 || uncomp_sz > 64u * 1024u * 1024u) continue;

        ArchiveEntry ent;
        ent.name = fname;
        if (method == 0) {
            ent.data.assign(zip_data + data_off, zip_data + data_off + uncomp_sz);
            entries.push_back(std::move(ent));
        } else if (method == 8) {
            ent.data.resize(uncomp_sz);
            z_stream zs{};
            zs.next_in = const_cast<Bytef*>(zip_data + data_off);
            zs.avail_in = static_cast<uInt>(comp_sz);
            zs.next_out = ent.data.data();
            zs.avail_out = static_cast<uInt>(uncomp_sz);
            if (inflateInit2(&zs, -MAX_WBITS) == Z_OK) {
                int rc = inflate(&zs, Z_FINISH);
                inflateEnd(&zs);
                if (rc == Z_STREAM_END || zs.total_out == uncomp_sz) {
                    ent.data.resize(zs.total_out);
                    entries.push_back(std::move(ent));
                }
            }
        }
    }
    return select_or_stitch_archive_entries(entries, hint_path, out, out_name, out_aux_rom);
}

bool extract_rom_from_zip(const char* path, std::vector<uint8_t>& out, std::string& out_name,
                          std::vector<uint8_t>* out_aux_rom) {
    std::vector<uint8_t> zip;
    if (!read_file_bytes(path, zip)) return false;
    return extract_rom_from_zip_buffer(zip.data(), zip.size(), path, out, out_name, out_aux_rom);
}

bool extract_rom_from_7z_buffer(const uint8_t* data, size_t size, const char* hint_path,
                                std::vector<uint8_t>& out, std::string& out_name,
                                std::vector<uint8_t>* out_aux_rom) {
    static const uint8_t k7zSig[6] = { 0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C };
    if (!data || size < 32 || std::memcmp(data, k7zSig, 6) != 0) return false;

    uint64_t next_hdr_off = rd_le64(data + 12);
    uint64_t next_hdr_sz = rd_le64(data + 20);
    if (next_hdr_off > size - 32 || next_hdr_sz > size - 32 - next_hdr_off) return false;

    std::vector<uint8_t> hdr_buf;
    const uint8_t* hdr_ptr = data + 32 + next_hdr_off;
    size_t hdr_len = static_cast<size_t>(next_hdr_sz);

    // If NextHeader is kEncodedHeader (0x17), decode the header stream first
    if (hdr_len > 0 && hdr_ptr[0] == 0x17u) {
        SzReader hr{ hdr_ptr + 1, hdr_len - 1, 0 };
        SzStreamsInfo hinfo;
        if (!parse_7z_streams_info(hr, hinfo) || hinfo.folders.empty() || hinfo.pack_sizes.empty()) {
            return false;
        }
        if (!decode_7z_folder(data, size, 32 + hinfo.pack_pos, hinfo.pack_sizes[0], hinfo.folders[0], hdr_buf)) {
            return false;
        }
        hdr_ptr = hdr_buf.data();
        hdr_len = hdr_buf.size();
    }

    if (hdr_len == 0 || hdr_ptr[0] != 0x01u) return false; // kHeader
    SzReader r{ hdr_ptr + 1, hdr_len - 1, 0 };

    SzStreamsInfo main_info;
    std::vector<std::string> file_names;
    std::vector<bool> empty_streams;

    uint8_t nid = 0;
    while (r.read_u8(nid) && nid != 0x00u) {
        if (nid == 0x02u) { // kArchiveProperties
            uint8_t pt = 0;
            while (r.read_u8(pt) && pt != 0x00u) {
                uint64_t psz = 0;
                if (!r.read_num(psz) || !r.skip(static_cast<size_t>(psz))) return false;
            }
        } else if (nid == 0x04u) { // kMainStreamsInfo
            if (!parse_7z_streams_info(r, main_info)) return false;
        } else if (nid == 0x05u) { // kFilesInfo
            uint64_t num_files = 0;
            if (!r.read_num(num_files) || num_files > 4096) return false;
            file_names.resize(static_cast<size_t>(num_files));
            empty_streams.assign(static_cast<size_t>(num_files), false);
            uint8_t prop = 0;
            while (r.read_u8(prop) && prop != 0x00u) {
                uint64_t prop_sz = 0;
                if (!r.read_num(prop_sz) || r.pos + prop_sz > r.len) return false;
                size_t next_pos = r.pos + static_cast<size_t>(prop_sz);
                if (prop == 0x0Eu) { // kEmptyStream
                    for (size_t i = 0; i < num_files; ++i) {
                        size_t bi = i / 8;
                        if (r.pos + bi < next_pos) {
                            empty_streams[i] = ((r.p[r.pos + bi] & (0x80u >> (i & 7))) != 0);
                        }
                    }
                } else if (prop == 0x11u) { // kName (UTF-16LE NUL-terminated strings)
                    uint8_t ext = 0;
                    if (r.read_u8(ext) && ext == 0) {
                        for (size_t fi = 0; fi < num_files; ++fi) {
                            std::string name;
                            while (r.pos + 2 <= next_pos) {
                                uint16_t ch = rd_le16(r.p + r.pos);
                                r.pos += 2;
                                if (ch == 0) break;
                                name.push_back((ch < 128) ? static_cast<char>(ch) : '_');
                            }
                            file_names[fi] = std::move(name);
                        }
                    }
                }
                r.pos = next_pos;
            }
        } else {
            return false;
        }
    }

    if (main_info.folders.empty()) return false;

    // Decode folders and split into ArchiveEntries matching non-empty files
    std::vector<ArchiveEntry> entries;
    std::vector<size_t> nonempty_file_indices;
    for (size_t i = 0; i < file_names.size(); ++i) {
        if (!empty_streams[i]) nonempty_file_indices.push_back(i);
    }

    uint64_t cur_pack_off = 32 + main_info.pack_pos;
    size_t file_cursor = 0;
    for (size_t fi = 0; fi < main_info.folders.size() && fi < main_info.pack_sizes.size(); ++fi) {
        const auto& folder = main_info.folders[fi];
        uint64_t psz = main_info.pack_sizes[fi];
        std::vector<uint8_t> unpacked;
        bool ok = decode_7z_folder(data, size, cur_pack_off, psz, folder, unpacked);
        cur_pack_off += psz;
        if (!ok) {
            file_cursor += static_cast<size_t>(std::max<uint64_t>(1, folder.num_substreams));
            continue;
        }
        size_t sub_off = 0;
        size_t n_sub = static_cast<size_t>(std::max<uint64_t>(1, folder.num_substreams));
        for (size_t si = 0; si < n_sub; ++si) {
            size_t sub_sz = (si < folder.substream_sizes.size())
                ? static_cast<size_t>(folder.substream_sizes[si])
                : (unpacked.size() > sub_off ? unpacked.size() - sub_off : 0);
            if (sub_off + sub_sz <= unpacked.size() && sub_sz > 0) {
                ArchiveEntry ent;
                if (file_cursor < nonempty_file_indices.size()) {
                    ent.name = file_names[nonempty_file_indices[file_cursor]];
                } else {
                    ent.name = "rom.bin";
                }
                ent.data.assign(unpacked.begin() + sub_off, unpacked.begin() + sub_off + sub_sz);
                entries.push_back(std::move(ent));
            }
            sub_off += sub_sz;
            ++file_cursor;
        }
    }

    return select_or_stitch_archive_entries(entries, hint_path, out, out_name, out_aux_rom);
}

bool extract_rom_from_7z(const char* path, std::vector<uint8_t>& out, std::string& out_name,
                         std::vector<uint8_t>* out_aux_rom) {
    std::vector<uint8_t> raw;
    if (!read_file_bytes(path, raw)) return false;
    return extract_rom_from_7z_buffer(raw.data(), raw.size(), path, out, out_name, out_aux_rom);
}

std::vector<std::string> parse_m3u_disc_paths(const char* m3u_path) {
    std::vector<std::string> out;
    if (!m3u_path || !m3u_path[0]) return out;
    std::vector<uint8_t> raw;
    if (!read_file_bytes(m3u_path, raw)) return out;
    std::string dir = extract_dir_part(m3u_path);
    std::string text(reinterpret_cast<const char*>(raw.data()), raw.size());
    size_t pos = 0;
    while (pos < text.size()) {
        size_t nl = text.find('\n', pos);
        if (nl == std::string::npos) nl = text.size();
        std::string line = text.substr(pos, nl - pos);
        pos = nl + 1;
        while (!line.empty() && (line.back() == '\r' || line.back() == ' ' || line.back() == '\t')) line.pop_back();
        size_t a = 0;
        while (a < line.size() && (line[a] == ' ' || line[a] == '\t')) ++a;
        line = line.substr(a);
        if (line.empty() || line[0] == '#') continue;
        bool is_abs = (line[0] == '/' || line[0] == '\\' || (line.size() >= 2 && line[1] == ':'));
        out.push_back(is_abs ? line : (dir + "/" + line));
    }
    return out;
}

static bool extract_sega_cd_sector0(const uint8_t* raw, size_t len, std::vector<uint8_t>& out) {
    if (!raw || len < 0x200) return false;
    // Check cooked 2048-byte sector at offset 0 or raw 2352-byte Mode1 sector at offset 16 (or Mode2 at 24)
    const size_t offsets[3] = { 0, 16, 24 };
    for (size_t off : offsets) {
        if (off + 0x200 <= len && ci_match_at(raw, len, off, "SEGADISCSYSTEM")) {
            size_t avail = std::min<size_t>(2048, len - off);
            out.assign(raw + off, raw + off + avail);
            return true;
        }
    }
    return false;
}

bool read_disc_boot_header(const char* path, std::vector<uint8_t>& out_header, uint64_t* out_file_size) {
    if (!path || !path[0]) return false;
    out_header.clear();
    if (out_file_size) *out_file_size = 0;

    std::string ext = to_lower_ext(path);
    if (ext == ".m3u") {
        auto discs = parse_m3u_disc_paths(path);
        if (!discs.empty()) {
            return read_disc_boot_header(discs[0].c_str(), out_header, out_file_size);
        }
        return false;
    }

    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long fsz = std::ftell(f);
    std::fclose(f);
    if (fsz > 0 && out_file_size) *out_file_size = static_cast<uint64_t>(fsz);

    if (ext == ".chd") {
        chd_file* chd = nullptr;
        if (chd_open(path, CHD_OPEN_READ, nullptr, &chd) != CHDERR_NONE || !chd) return false;
        const chd_header* hdr = chd_get_header(chd);
        bool ok = false;
        if (hdr && hdr->hunkbytes >= 2048 && hdr->hunkbytes <= 16u * 1024u * 1024u) {
            std::vector<uint8_t> hunk(hdr->hunkbytes);
            if (chd_read(chd, 0, hunk.data()) == CHDERR_NONE) {
                ok = extract_sega_cd_sector0(hunk.data(), hunk.size(), out_header);
                if (!ok && hunk.size() >= 2048) {
                    out_header.assign(hunk.begin(), hunk.begin() + 2048);
                    ok = true;
                }
            }
        }
        chd_close(chd);
        return ok;
    }

    if (ext == ".cue") {
        std::vector<uint8_t> cue_raw;
        if (!read_file_bytes(path, cue_raw)) return false;
        std::string cue_text(reinterpret_cast<const char*>(cue_raw.data()), cue_raw.size());
        std::string track1_file;
        size_t pos = 0;
        while (pos < cue_text.size()) {
            size_t nl = cue_text.find('\n', pos);
            if (nl == std::string::npos) nl = cue_text.size();
            std::string line = cue_text.substr(pos, nl - pos);
            pos = nl + 1;
            std::string lline = to_lower_str(line);
            auto fpos = lline.find("file ");
            if (fpos != std::string::npos) {
                auto q1 = line.find('"', fpos);
                auto q2 = (q1 != std::string::npos) ? line.find('"', q1 + 1) : std::string::npos;
                if (q1 != std::string::npos && q2 != std::string::npos && q2 > q1 + 1) {
                    track1_file = line.substr(q1 + 1, q2 - q1 - 1);
                    break;
                } else {
                    size_t s = fpos + 5;
                    while (s < line.size() && (line[s] == ' ' || line[s] == '\t')) ++s;
                    size_t e = s;
                    while (e < line.size() && line[e] != ' ' && line[e] != '\t' && line[e] != '\r') ++e;
                    if (e > s) {
                        track1_file = line.substr(s, e - s);
                        break;
                    }
                }
            }
        }
        if (track1_file.empty()) return false;
        bool is_abs = (track1_file[0] == '/' || track1_file[0] == '\\' ||
                       (track1_file.size() >= 2 && track1_file[1] == ':'));
        std::string full_bin = is_abs ? track1_file : (extract_dir_part(path) + "/" + track1_file);
        FILE* bf = storm_fopen_utf8(full_bin.c_str(), "rb");
        if (!bf) return false;
        std::fseek(bf, 0, SEEK_END);
        long bsz = std::ftell(bf);
        if (bsz > 0 && out_file_size) *out_file_size = static_cast<uint64_t>(bsz);
        std::fseek(bf, 0, SEEK_SET);
        std::vector<uint8_t> head(4096);
        size_t got = std::fread(head.data(), 1, head.size(), bf);
        std::fclose(bf);
        head.resize(got);
        if (extract_sega_cd_sector0(head.data(), head.size(), out_header)) return true;
        out_header = std::move(head);
        return !out_header.empty();
    }

    // .iso / .bin
    FILE* bf = storm_fopen_utf8(path, "rb");
    if (!bf) return false;
    std::vector<uint8_t> head(4096);
    size_t got = std::fread(head.data(), 1, head.size(), bf);
    std::fclose(bf);
    head.resize(got);
    if (extract_sega_cd_sector0(head.data(), head.size(), out_header)) return true;
    out_header = std::move(head);
    return !out_header.empty();
}

void ensure_ra_cdreader_initialized() {
    std::call_once(g_ra_cdreader_once, []() {
        rc_hash_init_default_cdreader();
        rc_hash_get_default_cdreader(&g_default_cdreader);
        static rc_hash_cdreader_t custom_cd{};
        custom_cd.open_track = storm_chd_open_track;
        custom_cd.read_sector = storm_chd_read_sector;
        custom_cd.close_track = storm_chd_close_track;
        custom_cd.first_track_sector = storm_chd_first_track_sector;
        custom_cd.open_track_iterator = nullptr;
        rc_hash_init_custom_cdreader(&custom_cd);
    });
}

bool is_beena_arm7_rom(const uint8_t* data, size_t size) {
    if (!data || size < 0x40) return false;
    // Sega Beena ARM7TDMI header: "deniubgr" ("edinburgh" word-swapped) at 0x20 and 0x5AA5A55A at 0x3C
    bool has_sig = (std::memcmp(data + 0x20, "deniubgr", 8) == 0) ||
                   (std::memcmp(data + 0x20, "edinburgh", 8) == 0);
    bool has_magic = (data[0x3C] == 0x5Au && data[0x3D] == 0xA5u && data[0x3E] == 0xA5u && data[0x3F] == 0x5Au) ||
                     (data[0x3C] == 0xA5u && data[0x3D] == 0x5Au && data[0x3E] == 0x5Au && data[0x3F] == 0xA5u);
    return has_sig && has_magic;
}

bool is_teradrive_dos_floppy(const uint8_t* data, size_t size) {
    if (!data || size < 512) return false;
    // Standard IBM PC 1.44MB / 720KB / 1.2MB floppy disk image with x86 boot sector signature 0x55 0xAA at 0x1FE
    bool known_floppy_sz = (size == 1474560u || size == 737280u || size == 1228800u || size == 368640u);
    bool boot_sig = (data[0x1FE] == 0x55u && data[0x1FF] == 0xAAu);
    return known_floppy_sz && boot_sig;
}

} // namespace storm
