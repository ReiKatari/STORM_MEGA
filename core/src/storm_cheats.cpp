#include "storm_internal.hpp"
#include <cctype>
#include <cstdlib>

namespace storm {

namespace {

std::string trim_upper(const std::string& s) {
    size_t a = 0;
    while (a < s.size() && std::isspace(static_cast<unsigned char>(s[a]))) ++a;
    size_t b = s.size();
    while (b > a && std::isspace(static_cast<unsigned char>(s[b - 1]))) --b;
    std::string out;
    out.reserve(b - a);
    for (size_t i = a; i < b; ++i) {
        out.push_back(static_cast<char>(std::toupper(static_cast<unsigned char>(s[i]))));
    }
    return out;
}

bool is_hex_str(const std::string& s) {
    if (s.empty()) return false;
    for (char c : s) {
        if (!std::isxdigit(static_cast<unsigned char>(c))) return false;
    }
    return true;
}

bool is_8bit_sega_platform(int platform) {
    return platform == STORM_PLATFORM_MASTER_SYSTEM ||
           platform == STORM_PLATFORM_MARK_III ||
           platform == STORM_PLATFORM_GAME_GEAR ||
           platform == STORM_PLATFORM_SG_1000 ||
           platform == STORM_PLATFORM_SG_1000_II ||
           platform == STORM_PLATFORM_SC_3000 ||
           platform == STORM_PLATFORM_SYSTEM_E;
}

} // namespace

std::vector<NormalizedCheatLine> parse_and_normalize_cheat_lines(const char* raw_code, int platform) {
    std::vector<NormalizedCheatLine> out;
    if (!raw_code) return out;

    const bool is_8bit = is_8bit_sega_platform(platform);
    std::string cur;
    auto flush = [&]() {
        std::string line = trim_upper(cur);
        cur.clear();
        if (line.empty()) return;

        std::string compact;
        compact.reserve(line.size());
        for (char c : line) {
            if (!std::isspace(static_cast<unsigned char>(c))) compact.push_back(c);
        }

        NormalizedCheatLine item;
        item.code = compact;

        // PAR / Raw format: XXXXXX:YYYY or ADDR:VAL or ADDR=VAL
        auto colon = compact.find(':');
        if (colon == std::string::npos) colon = compact.find('=');
        if (colon != std::string::npos) {
            std::string lhs = compact.substr(0, colon);
            std::string rhs = compact.substr(colon + 1);
            if (is_hex_str(lhs) && is_hex_str(rhs)) {
                item.format = 1; // PAR / Raw
                item.addr = static_cast<uint32_t>(std::strtoul(lhs.c_str(), nullptr, 16));
                item.val = static_cast<uint32_t>(std::strtoul(rhs.c_str(), nullptr, 16));
                item.code = lhs + ":" + rhs;
                out.push_back(std::move(item));
                return;
            }
        }

        // 8-bit Sega Game Genie (XXX-XXX or XXX-XXX-XXX)
        if (is_8bit &&
            ((compact.size() == 7 && compact[3] == '-') ||
             (compact.size() == 11 && compact[3] == '-' && compact[7] == '-'))) {
            item.format = 3;
            item.is_rom_patch = true;
            out.push_back(std::move(item));
            return;
        }

        // 8-bit Sega Action Replay (XXXX-XXXX)
        if (is_8bit && compact.size() == 9 && compact[4] == '-') {
            item.format = 1;
            out.push_back(std::move(item));
            return;
        }

        // 16-bit Mega Drive / Genesis Game Genie (XXXX-XXXX, 8 alpha/digit chars)
        if (!is_8bit && compact.size() == 9 && compact[4] == '-') {
            item.format = 3;
            item.is_rom_patch = true;
            out.push_back(std::move(item));
            return;
        }

        // Raw 8-hex PAR without colon (XXXXXXXX -> XXXXXX:XX or XXXXXX:XXXX)
        if (!is_8bit && compact.size() == 8 && is_hex_str(compact)) {
            item.format = 1;
            item.code = compact.substr(0, 6) + ":" + compact.substr(6, 2);
            item.addr = static_cast<uint32_t>(std::strtoul(compact.substr(0, 6).c_str(), nullptr, 16));
            item.val = static_cast<uint32_t>(std::strtoul(compact.substr(6, 2).c_str(), nullptr, 16));
            out.push_back(std::move(item));
            return;
        }

        out.push_back(std::move(item));
    };

    for (const char* p = raw_code; *p; ++p) {
        char c = *p;
        if (c == '\n' || c == '\r' || c == '+' || c == ';' || c == ',') {
            flush();
        } else {
            cur.push_back(c);
        }
    }
    flush();

    return out;
}

} // namespace storm
