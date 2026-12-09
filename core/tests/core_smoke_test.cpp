#include "storm_mega_core.h"
#include <cstdio>
#include <cstring>
#include <vector>

namespace {

static void write_be16(std::vector<uint8_t>& buf, size_t off, uint16_t v) {
    buf[off] = static_cast<uint8_t>((v >> 8) & 0xFF);
    buf[off + 1] = static_cast<uint8_t>(v & 0xFF);
}

static void write_be32(std::vector<uint8_t>& buf, size_t off, uint32_t v) {
    buf[off] = static_cast<uint8_t>((v >> 24) & 0xFF);
    buf[off + 1] = static_cast<uint8_t>((v >> 16) & 0xFF);
    buf[off + 2] = static_cast<uint8_t>((v >> 8) & 0xFF);
    buf[off + 3] = static_cast<uint8_t>(v & 0xFF);
}

static std::vector<uint8_t> make_synthetic_md_rom() {
    std::vector<uint8_t> rom(65536, 0x00);
    // 68K vector table: initial SP = 0x00FFFE00, initial PC = 0x00000200
    write_be32(rom, 0x0000, 0x00FFFE00u);
    write_be32(rom, 0x0004, 0x00000200u);
    for (size_t v = 0x0008; v < 0x0100; v += 4) {
        write_be32(rom, v, 0x00000240u);
    }

    // Standard Sega Mega Drive header at 0x0100
    std::memcpy(&rom[0x0100], "SEGA MEGA DRIVE ", 16);
    std::memcpy(&rom[0x0110], "(C)STORM 2026   ", 16);
    std::memcpy(&rom[0x0120], "STORM MEGA DRIVE SMOKE TEST                     ", 48);
    std::memcpy(&rom[0x0150], "STORM GENESIS SMOKE TEST                        ", 48);
    std::memcpy(&rom[0x0180], "GM ST-0001-00 ", 14);
    std::memcpy(&rom[0x0190], "J6              ", 16);
    write_be32(rom, 0x01A0, 0x00000000u);
    write_be32(rom, 0x01A4, static_cast<uint32_t>(rom.size() - 1));
    write_be32(rom, 0x01A8, 0x00FF0000u);
    write_be32(rom, 0x01AC, 0x00FFFFFFu);
    std::memcpy(&rom[0x01F0], "UJE             ", 16);

    // 68K program at 0x0200:
    // Enable VDP display + set backdrop color + write WRAM marker + spin
    size_t pc = 0x0200;
    // MOVE.L #$00C00004, A0 -> 20 7C 00 C0 00 04
    write_be16(rom, pc, 0x207Cu); pc += 2;
    write_be32(rom, pc, 0x00C00004u); pc += 4;
    // MOVE.W #$8144, (A0) (VDP reg 1: display ON, VINT ON)
    write_be16(rom, pc, 0x30BCu); pc += 2;
    write_be16(rom, pc, 0x8144u); pc += 2;
    // MOVE.W #$8700, (A0) (VDP reg 7: bg palette 0)
    write_be16(rom, pc, 0x30BCu); pc += 2;
    write_be16(rom, pc, 0x8700u); pc += 2;
    // MOVE.L #$C0000000, (A0) (CRAM write at addr 0)
    write_be16(rom, pc, 0x20BCu); pc += 2;
    write_be32(rom, pc, 0xC0000000u); pc += 4;
    // MOVE.W #$04CE, $00C00000 (non-black CRAM backdrop color)
    write_be16(rom, pc, 0x33FCu); pc += 2;
    write_be16(rom, pc, 0x04CEu); pc += 2;
    write_be32(rom, pc, 0x00C00000u); pc += 4;
    // MOVE.B #$42, $00FF0010 (WRAM marker)
    write_be16(rom, pc, 0x13FCu); pc += 2;
    write_be16(rom, pc, 0x0042u); pc += 2;
    write_be32(rom, pc, 0x00FF0010u); pc += 4;
    // BRA.S -2 (infinite loop)
    write_be16(rom, pc, 0x60FEu);
    // Handler at 0x0240: RTE
    write_be16(rom, 0x0240, 0x4E73u);

    // 16-bit header checksum at 0x018E
    uint16_t sum = 0;
    for (size_t i = 0x0200; i < rom.size(); i += 2) {
        sum = static_cast<uint16_t>(sum + ((static_cast<uint16_t>(rom[i]) << 8) | rom[i + 1]));
    }
    write_be16(rom, 0x018E, sum);
    return rom;
}

static std::vector<uint8_t> make_synthetic_sms_rom() {
    std::vector<uint8_t> rom(32768, 0x00);
    // Z80 code at 0x0000:
    // DI; LD SP, $DFF0; LD A, $42; LD ($C010), A;
    // Out VDP control port ($BF): set reg 1 ($E0, $81 -> display ON), CRAM color 0 non-black, JR -2
    const uint8_t prog[] = {
        0xF3,                   // DI
        0x31, 0xF0, 0xDF,       // LD SP, 0xDFF0
        0x3E, 0xE0, 0xD3, 0xBF, // LD A, 0xE0; OUT (0xBF), A
        0x3E, 0x81, 0xD3, 0xBF, // LD A, 0x81; OUT (0xBF), A (VDP reg 1 display ON)
        0x3E, 0x00, 0xD3, 0xBF, // LD A, 0x00; OUT (0xBF), A
        0x3E, 0xC0, 0xD3, 0xBF, // LD A, 0xC0; OUT (0xBF), A (CRAM write 0)
        0x3E, 0x3C, 0xD3, 0xBE, // LD A, 0x3C; OUT (0xBE), A (non-black color)
        0x3E, 0x42,             // LD A, 0x42
        0x32, 0x10, 0xC0,       // LD (0xC010), A
        0x18, 0xFE              // JR -2
    };
    std::memcpy(&rom[0x0000], prog, sizeof(prog));

    // Standard SMS header at 0x7FF0
    std::memcpy(&rom[0x7FF0], "TMR SEGA  ", 10);
    rom[0x7FFE] = 0x00;
    rom[0x7FFF] = 0x4C; // Export 32KB
    uint16_t sum = 0;
    for (size_t i = 0; i < 0x7FF0; ++i) sum = static_cast<uint16_t>(sum + rom[i]);
    rom[0x7FFA] = static_cast<uint8_t>(sum & 0xFF);
    rom[0x7FFB] = static_cast<uint8_t>((sum >> 8) & 0xFF);
    return rom;
}

static std::vector<uint8_t> make_synthetic_32x_rom() {
    std::vector<uint8_t> rom = make_synthetic_md_rom();
    rom.resize(131072, 0x00);
    std::memcpy(&rom[0x0100], "SEGA 32X        ", 16);
    std::memcpy(&rom[0x0120], "STORM 32X SMOKE TEST                            ", 48);
    std::memcpy(&rom[0x0150], "STORM 32X SMOKE TEST                            ", 48);
    write_be32(rom, 0x01A4, static_cast<uint32_t>(rom.size() - 1));
    // Standard 32X MARS boot header at 0x03C0
    std::memcpy(&rom[0x03C0], "MARS CHECK MODE ", 16);
    write_be32(rom, 0x03D0, 0x00000000u); // 68K entry
    write_be32(rom, 0x03D4, 0x00000000u); // SH2 src
    write_be32(rom, 0x03D8, 0x06000000u); // SH2 dst
    write_be32(rom, 0x03DC, 0x00000100u); // SH2 len
    write_be32(rom, 0x03E0, 0x06000000u); // Master SH2 start
    write_be32(rom, 0x03E4, 0x06000000u); // Slave SH2 start
    write_be32(rom, 0x03E8, 0x0603F000u); // Master SH2 VBR
    write_be32(rom, 0x03EC, 0x0603F400u); // Slave SH2 VBR
    // SH2 idle loop at 0x0400 (mapped at 0x06000000 or 0x02000400): BRA -2 (0xAFFE), NOP (0x0009)
    write_be16(rom, 0x0400, 0xAFFEu);
    write_be16(rom, 0x0402, 0x0009u);
    uint16_t sum = 0;
    for (size_t i = 0x0200; i < rom.size(); i += 2) {
        sum = static_cast<uint16_t>(sum + ((static_cast<uint16_t>(rom[i]) << 8) | rom[i + 1]));
    }
    write_be16(rom, 0x018E, sum);
    return rom;
}

static bool test_platform_rom(StormMegaContext* ctx, const char* label,
                              const std::vector<uint8_t>& rom, const char* vname,
                              int expected_plat, int compiler_mode) {
    StormMegaConfig cfg{};
    storm_mega_get_default_config(&cfg);
    cfg.rewind_enabled = 1;
    cfg.rewind_buffer_mb = 8;
    cfg.rewind_interval = 1;
    if (storm_mega_set_config(ctx, &cfg) != 0) {
        std::printf("[FAIL] %s: set_config failed\n", label);
        return false;
    }
    storm_mega_set_compiler_config(ctx, compiler_mode != STORM_COMPILER_COMPATIBILITY ? 1 : 0, compiler_mode);

    if (storm_mega_load_rom_buffer(ctx, rom.data(), rom.size(), vname) != 0) {
        std::printf("[FAIL] %s: load_rom_buffer failed\n", label);
        return false;
    }

    StormMegaRomInfo info{};
    if (storm_mega_get_rom_info(ctx, &info) != 0 || info.platform != expected_plat) {
        std::printf("[FAIL] %s: rom_info mismatch (plat=%d expected=%d)\n", label, info.platform, expected_plat);
        return false;
    }
    if (std::strcmp(info.active_core, STORM_CORE_BRAND_NAME) != 0) {
        std::printf("[FAIL] %s: active_core='%s' expected='%s'\n", label, info.active_core, STORM_CORE_BRAND_NAME);
        return false;
    }

    int w = 0, h = 0;
    float fps = 0.0f;
    if (storm_mega_get_video_info(ctx, &w, &h, &fps) != 0 || w <= 0 || h <= 0 || fps <= 10.0f) {
        std::printf("[FAIL] %s: video_info invalid (%dx%d @ %.2f)\n", label, w, h, fps);
        return false;
    }

    storm_mega_set_keys(ctx, STORM_KEY_A | STORM_KEY_START);

    int total_audio = 0;
    std::vector<int16_t> audio(4096 * 2);
    for (int f = 0; f < 16; ++f) {
        if (storm_mega_run_frame(ctx) != 0) {
            std::printf("[FAIL] %s: run_frame %d failed\n", label, f);
            return false;
        }
        total_audio += storm_mega_read_audio(ctx, audio.data(), 4096);
    }

    if (total_audio <= 0) {
        std::printf("[FAIL] %s: no audio produced\n", label);
        return false;
    }

    // Re-query video info after running frames (viewport may resize e.g. 256x224 -> 320x224)
    storm_mega_get_video_info(ctx, &w, &h, &fps);
    const uint32_t* raw_fb = nullptr;
    int rw = 0, rh = 0;
    if (storm_mega_get_raw_frame_rgba(ctx, &raw_fb, &rw, &rh) != 0 || !raw_fb || rw <= 0 || rh <= 0) {
        std::printf("[FAIL] %s: raw frame null\n", label);
        return false;
    }

    std::vector<uint32_t> frame(static_cast<size_t>(rw) * static_cast<size_t>(rh), 0);
    if (storm_mega_copy_frame(ctx, frame.data(), rw, STORM_PIXEL_FORMAT_RGBA8888) != 0) {
        std::printf("[FAIL] %s: copy_frame failed\n", label);
        return false;
    }

    // Savestate roundtrip
    size_t st_sz = 0;
    if (storm_mega_save_state_buffer(ctx, nullptr, 0, &st_sz) != 0 || st_sz == 0) {
        std::printf("[FAIL] %s: save_state size failed\n", label);
        return false;
    }
    std::vector<uint8_t> st_buf(st_sz);
    if (storm_mega_save_state_buffer(ctx, st_buf.data(), st_buf.size(), &st_sz) != 0) {
        std::printf("[FAIL] %s: save_state_buffer failed\n", label);
        return false;
    }
    if (storm_mega_load_state_buffer(ctx, st_buf.data(), st_sz) != 0) {
        std::printf("[FAIL] %s: load_state_buffer failed\n", label);
        return false;
    }

    // Rewind check
    int rw_avail = storm_mega_rewind_available_frames(ctx);
    if (rw_avail <= 0 || storm_mega_rewind_step(ctx) != 0) {
        std::printf("[FAIL] %s: rewind failed (avail=%d)\n", label, rw_avail);
        return false;
    }

    // RA hash check
    char ra_hash[33] = {};
    if (storm_mega_compute_ra_hash_buffer(rom.data(), rom.size(), expected_plat, ra_hash) != 0 ||
        std::strlen(ra_hash) != 32) {
        std::printf("[FAIL] %s: RA hash failed\n", label);
        return false;
    }

    std::printf("[PASS] %-18s | core=%s | %dx%d @ %.2f fps | audio=%d | state=%zuB | rewind=%d | ra=%s\n",
                label, info.active_core, rw, rh, fps, total_audio, st_sz, rw_avail, ra_hash);
    storm_mega_unload_rom(ctx);
    return true;
}

} // namespace

int main() {
    std::setvbuf(stdout, nullptr, _IONBF, 0);
    std::printf("STORM MEGA Core Version: %s\n", storm_mega_version());
    if (std::strcmp(storm_mega_version(), "1.0.0") != 0) {
        std::printf("[FAIL] Expected version 1.0.0, got %s\n", storm_mega_version());
        return 1;
    }

    StormMegaContext* ctx = storm_mega_create();
    if (!ctx) {
        std::printf("[FAIL] storm_mega_create returned null\n");
        return 1;
    }

    auto md_rom  = make_synthetic_md_rom();
    auto sms_rom = make_synthetic_sms_rom();
    auto s32x_rom = make_synthetic_32x_rom();

    bool ok = true;
    ok &= test_platform_rom(ctx, "MD-Compat",   md_rom,   "smoke_md.md",   STORM_PLATFORM_MEGA_DRIVE,    STORM_COMPILER_COMPATIBILITY);
    ok &= test_platform_rom(ctx, "MD-Balanced", md_rom,   "smoke_md.md",   STORM_PLATFORM_MEGA_DRIVE,    STORM_COMPILER_BALANCED);
    ok &= test_platform_rom(ctx, "MD-Perf",     md_rom,   "smoke_md.md",   STORM_PLATFORM_MEGA_DRIVE,    STORM_COMPILER_PERFORMANCE);
    ok &= test_platform_rom(ctx, "MD-Ultra",    md_rom,   "smoke_md.md",   STORM_PLATFORM_MEGA_DRIVE,    STORM_COMPILER_ULTRA);
    ok &= test_platform_rom(ctx, "MD-Auto",     md_rom,   "smoke_md.md",   STORM_PLATFORM_MEGA_DRIVE,    STORM_COMPILER_AUTO);
    ok &= test_platform_rom(ctx, "SMS-Auto",    sms_rom,  "smoke_sms.sms", STORM_PLATFORM_MASTER_SYSTEM, STORM_COMPILER_AUTO);
    ok &= test_platform_rom(ctx, "32X-Auto",    s32x_rom, "smoke_32x.32x", STORM_PLATFORM_SEGA_32X,      STORM_COMPILER_AUTO);

    // Compiler stats check across all 5 STORM COMPILER profiles
    const int profiles[5] = {
        STORM_COMPILER_COMPATIBILITY,
        STORM_COMPILER_BALANCED,
        STORM_COMPILER_PERFORMANCE,
        STORM_COMPILER_ULTRA,
        STORM_COMPILER_AUTO,
    };
    for (int i = 0; i < 5; ++i) {
        storm_mega_set_compiler_config(ctx, profiles[i] != STORM_COMPILER_COMPATIBILITY ? 1 : 0, profiles[i]);
        StormMegaCompilerStats st{};
        if (storm_mega_get_compiler_stats(ctx, &st) != 0 ||
            std::strcmp(st.compiler_name, STORM_COMPILER_BRAND_NAME) != 0) {
            std::printf("[FAIL] Compiler profile %d stats invalid\n", profiles[i]);
            ok = false;
        }
    }

    storm_mega_destroy(ctx);
    std::printf(ok ? "ALL SMOKE TESTS PASSED\n" : "SMOKE TESTS FAILED\n");
    return ok ? 0 : 1;
}
