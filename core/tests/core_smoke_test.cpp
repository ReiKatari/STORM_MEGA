#include <cmath>
#include "StormAudioStereoPanorama.hpp"
#include "storm_mega_core.h"
#include <algorithm>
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


// ==================== Step B2 SIMD + TripleBuffer + Netplay Suite ====================
#include "storm_netplay_transport.hpp"
#include <atomic>
#include <chrono>
#include <thread>

namespace {

struct B2RelayCapture {
    std::string room_code;
    uint32_t frame = 0;
    uint16_t channel = 0;
    uint8_t player_slot = 0;
    uint8_t flags = 0;
    std::vector<uint8_t> payload;
    int calls = 0;
};

static int b2_relay_cb(const char* room_code, uint32_t frame, uint16_t channel,
                       uint8_t player_slot, uint8_t flags,
                       const uint8_t* payload, uint16_t payload_len, void* user_data) {
    auto* cap = static_cast<B2RelayCapture*>(user_data);
    if (!cap) return 0;
    cap->room_code = room_code ? room_code : "";
    cap->frame = frame;
    cap->channel = channel;
    cap->player_slot = player_slot;
    cap->flags = flags;
    cap->payload.assign(payload ? payload : nullptr, payload ? (payload + payload_len) : nullptr);
    ++cap->calls;
    return 1;
}

static bool test_b2_optimizations_and_netplay() {
    // 1. SIMD (AVX2 / ARM64 NEON / SSE2) vs Scalar bit-exact parity + throughput
    int hw_simd = 0;
    const char* simd_name = storm_mega_b2_detect_simd(&hw_simd);
    const int sw = 643;
    const int sh = 479;
    const int px_count = sw * sh;
    std::vector<uint32_t> src(static_cast<size_t>(px_count));
    for (int i = 0; i < px_count; ++i) {
        const uint32_t v = static_cast<uint32_t>(i) * 2654435761u;
        src[static_cast<size_t>(i)] = (v & 0x00FFFFFFu) | ((static_cast<uint32_t>((i * 17) & 0xFF)) << 24);
    }

    std::vector<uint32_t> dst_simd(static_cast<size_t>(px_count), 0);
    std::vector<uint32_t> dst_scalar(static_cast<size_t>(px_count), 0);
    storm_mega_b2_swizzle_rgba_to_bgra(src.data(), dst_simd.data(), px_count, 1);
    storm_mega_b2_swizzle_rgba_to_bgra(src.data(), dst_scalar.data(), px_count, 0);
    if (std::memcmp(dst_simd.data(), dst_scalar.data(), static_cast<size_t>(px_count) * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD swizzle bit-exact parity mismatch\n");
        return false;
    }

    // 2x & 4x Nearest scale bit-exact parity
    std::vector<uint32_t> up2_simd(static_cast<size_t>(sw * 2) * (sh * 2), 0);
    std::vector<uint32_t> up2_scalar(static_cast<size_t>(sw * 2) * (sh * 2), 0);
    storm_mega_b2_upscale_nearest(src.data(), sw, sh, 2, up2_simd.data(), sw * 2, 1);
    storm_mega_b2_upscale_nearest(src.data(), sw, sh, 2, up2_scalar.data(), sw * 2, 0);
    if (std::memcmp(up2_simd.data(), up2_scalar.data(), up2_simd.size() * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD 2x upscale bit-exact parity mismatch\n");
        return false;
    }

    std::vector<uint32_t> up4_simd(static_cast<size_t>(sw * 4) * (sh * 4), 0);
    std::vector<uint32_t> up4_scalar(static_cast<size_t>(sw * 4) * (sh * 4), 0);
    storm_mega_b2_upscale_nearest(src.data(), sw, sh, 4, up4_simd.data(), sw * 4, 1);
    storm_mega_b2_upscale_nearest(src.data(), sw, sh, 4, up4_scalar.data(), sw * 4, 0);
    if (std::memcmp(up4_simd.data(), up4_scalar.data(), up4_simd.size() * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD 4x upscale bit-exact parity mismatch\n");
        return false;
    }

    auto t0 = std::chrono::steady_clock::now();
    for (int it = 0; it < 40; ++it) {
        storm_mega_b2_swizzle_rgba_to_bgra(src.data(), dst_simd.data(), px_count, 1);
    }
    auto t1 = std::chrono::steady_clock::now();
    for (int it = 0; it < 40; ++it) {
        storm_mega_b2_swizzle_rgba_to_bgra(src.data(), dst_scalar.data(), px_count, 0);
    }
    auto t2 = std::chrono::steady_clock::now();
    const double simd_ms = std::chrono::duration<double, std::milli>(t1 - t0).count();
    const double scal_ms = std::chrono::duration<double, std::milli>(t2 - t1).count();
    std::printf("[PASS] B2 SIMD (%s, hw=%d): 40x %dx%d swizzle simd=%.2fms scalar=%.2fms, 2x/4x bit-exact\n",
                simd_name ? simd_name : "?", hw_simd, sw, sh, simd_ms, scal_ms);

    // 2. StormTripleBuffer lock-free producer/consumer integrity
    struct TestFrame {
        uint32_t seq = 0;
        uint32_t data[64]{};
    };
    storm::StormTripleBuffer<TestFrame> tb;
    tb.reset();
    TestFrame* out_ptr = nullptr;
    if (tb.try_acquire_read(&out_ptr)) {
        std::printf("[FAIL] B2 StormTripleBuffer: expected empty after reset\n");
        return false;
    }
    std::atomic<bool> prod_done{false};
    std::atomic<bool> tb_ok{true};
    std::thread producer([&]() {
        for (uint32_t s = 1; s <= 4000; ++s) {
            TestFrame& wslot = tb.begin_write();
            wslot.seq = s;
            for (int k = 0; k < 64; ++k) wslot.data[k] = s ^ static_cast<uint32_t>(k * 131);
            tb.publish_write();
        }
        prod_done.store(true, std::memory_order_release);
    });
    uint32_t last_seq = 0;
    uint32_t reads = 0;
    while (true) {
        TestFrame* f = nullptr;
        if (tb.try_acquire_read(&f)) {
            if (!f || f->seq <= last_seq) {
                tb_ok.store(false, std::memory_order_release);
                break;
            }
            for (int k = 0; k < 64; ++k) {
                if (f->data[k] != (f->seq ^ static_cast<uint32_t>(k * 131))) {
                    tb_ok.store(false, std::memory_order_release);
                    break;
                }
            }
            last_seq = f->seq;
            ++reads;
        } else if (prod_done.load(std::memory_order_acquire)) {
            if (!tb.try_acquire_read(&f)) break;
            if (!f || f->seq <= last_seq) {
                tb_ok.store(false, std::memory_order_release);
                break;
            }
            last_seq = f->seq;
            ++reads;
            break;
        } else {
            std::this_thread::yield();
        }
    }
    producer.join();
    if (!tb_ok.load() || last_seq == 0 || reads == 0) {
        std::printf("[FAIL] B2 StormTripleBuffer integrity failed (last_seq=%u, reads=%u)\n", last_seq, reads);
        return false;
    }
    std::printf("[PASS] B2 StormTripleBuffer: 4000 frames published, %u torn-free reads (last_seq=%u)\n", reads, last_seq);

    // 3. StormNetplayTransport 3-mode + Local-over-Internet C API tests
    StormMegaContext* host = storm_mega_create();
    StormMegaContext* cli = storm_mega_create();
    if (!host || !cli) {
        if (host) storm_mega_destroy(host);
        if (cli) storm_mega_destroy(cli);
        std::printf("[FAIL] B2 Netplay context creation failed\n");
        return false;
    }

    // 3a. Local loopback
    if (storm_mega_netplay_start_local(host, "B2 Loopback") != 0) {
        std::printf("[FAIL] B2 Netplay local start failed\n");
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    StormNetplayStatus st{};
    if (storm_mega_netplay_get_status(host, &st) != 0 || st.mode != STORM_NETPLAY_MODE_LOCAL || !st.connected) {
        std::printf("[FAIL] B2 Netplay local status invalid\n");
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    storm_mega_netplay_send_input(host, 42u, 0u, 0x00A5u);
    uint32_t rf = 0, rm = 0;
    uint8_t rs = 0;
    if (storm_mega_netplay_poll_input(host, &rf, &rs, &rm) != 1 || rf != 42u || rs != 0u || rm != 0x00A5u) {
        std::printf("[FAIL] B2 Netplay local loopback input mismatch\n");
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    storm_mega_netplay_stop(host);

    // 3b. Real TCP LAN host <-> client on 127.0.0.1
    const uint16_t tcp_port = 54383;
    if (storm_mega_netplay_start_lan_host(host, "B2 LAN Game", "TestRoom", tcp_port) != 0) {
        std::printf("[FAIL] B2 Netplay LAN host start failed on port %u\n", tcp_port);
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    if (storm_mega_netplay_start_lan_client(cli, "127.0.0.1", tcp_port) != 0) {
        std::printf("[FAIL] B2 Netplay LAN client connect failed on port %u\n", tcp_port);
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    bool lan_connected = false;
    for (int w = 0; w < 100; ++w) {
        storm_mega_netplay_get_status(host, &st);
        if (st.connected && st.player_count >= 2) { lan_connected = true; break; }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    if (!lan_connected) {
        std::printf("[FAIL] B2 Netplay LAN host did not observe client connection\n");
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    storm_mega_netplay_send_input(host, 100u, 0u, 0x1234u);
    storm_mega_netplay_send_input(cli, 101u, 1u, 0x5678u);
    bool got_cli_rx = false, got_host_rx = false;
    for (int w = 0; w < 100 && (!got_cli_rx || !got_host_rx); ++w) {
        if (!got_cli_rx && storm_mega_netplay_poll_input(cli, &rf, &rs, &rm) == 1) {
            if (rf == 100u && rs == 0u && rm == 0x1234u) got_cli_rx = true;
        }
        if (!got_host_rx && storm_mega_netplay_poll_input(host, &rf, &rs, &rm) == 1) {
            if (rf == 101u && rs == 1u && rm == 0x5678u) got_host_rx = true;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(5));
    }
    storm_mega_netplay_stop(cli);
    storm_mega_netplay_stop(host);
    if (!got_cli_rx || !got_host_rx) {
        std::printf("[FAIL] B2 Netplay LAN TCP exchange failed (cli_rx=%d host_rx=%d)\n", got_cli_rx ? 1 : 0, got_host_rx ? 1 : 0);
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }

    // 3c. Local-over-Internet relay callback + push_relay_packet roundtrip
    B2RelayCapture cap{};
    if (storm_mega_netplay_start_internet(host, STORM_NETPLAY_MODE_LOCAL_NET_HOST, "STORM99", 0, "B2 Tunnel", b2_relay_cb, &cap) != 0 ||
        storm_mega_netplay_start_internet(cli, STORM_NETPLAY_MODE_LOCAL_NET_CLIENT, "STORM99", 1, "B2 Tunnel", nullptr, nullptr) != 0) {
        std::printf("[FAIL] B2 Netplay Internet/Local-over-Internet start failed\n");
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    storm_mega_netplay_set_relay_info(host, 2, 18);
    storm_mega_netplay_send_input(host, 777u, 0u, 0xCAFEu);
    if (cap.calls != 1 || cap.room_code != "STORM99" || cap.frame != 777u || cap.payload.size() != 4) {
        std::printf("[FAIL] B2 Netplay relay callback capture invalid\n");
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    storm_mega_netplay_push_relay_packet(cli, cap.frame, cap.channel, cap.player_slot, cap.flags,
                                     cap.payload.data(), static_cast<uint16_t>(cap.payload.size()));
    if (storm_mega_netplay_poll_input(cli, &rf, &rs, &rm) != 1 || rf != 777u || rs != 0u || rm != 0xCAFEu) {
        std::printf("[FAIL] B2 Netplay relay push/poll roundtrip failed\n");
        storm_mega_destroy(host); storm_mega_destroy(cli);
        return false;
    }
    storm_mega_netplay_stop(cli);
    storm_mega_netplay_stop(host);
    storm_mega_destroy(cli);
    storm_mega_destroy(host);
    std::printf("[PASS] B2 Netplay (Local loopback + TCP LAN 127.0.0.1:%u + Local-over-Internet relay)\n", tcp_port);
    return true;
}

bool test_wsola_fast_forward_all_speeds(StormMegaContext* ctx, const std::vector<uint8_t>& md_rom) {
    if (storm_mega_load_rom_buffer(ctx, md_rom.data(), md_rom.size(), "smoke_ff.md") != 0) {
        std::printf("[FAIL] WSOLA FF test failed to load MD ROM\n");
        return false;
    }
    const float speeds[] = {1.0f, 1.5f, 2.0f, 3.0f, 4.0f, 8.0f, 16.0f, 1.0f};
    std::vector<int16_t> audio_buf(4096 * 2, 0);
    for (float sp : speeds) {
        storm_mega_set_fast_forward(ctx, sp);
        for (int f = 0; f < 45; ++f) {
            if (storm_mega_run_frame(ctx) != 0) {
                std::printf("[FAIL] WSOLA FF speed=%.2fx run_frame failed at frame %d\n", sp, f);
                storm_mega_set_fast_forward(ctx, 1.0f);
                storm_mega_unload_rom(ctx);
                return false;
            }
            storm_mega_read_audio(ctx, audio_buf.data(), 2048);
        }
    }
    storm_mega_set_fast_forward(ctx, 1.0f);
    storm_mega_unload_rom(ctx);
    std::printf("[PASS] WSOLA Fast-Forward stability across 1x/1.5x/2x/3x/4x/8x/16x (0 crashes)\n");
    return true;
}

} // namespace


static bool test_stereo_panorama_e319() {
    static constexpr size_t kFrames = 1024;
    auto make_buf = [&](int16_t* dst, bool stereo) {
        for (size_t i = 0; i < kFrames; ++i) {
            if (!stereo) {
                const int16_t v = static_cast<int16_t>(std::sin(6.2831853 * 1000.0 * static_cast<double>(i) / 48000.0) * 11000.0);
                dst[i * 2] = v;
                dst[i * 2 + 1] = v;
            } else {
                dst[i * 2] = static_cast<int16_t>(std::sin(6.2831853 * 600.0 * static_cast<double>(i) / 48000.0) * 9800.0);
                dst[i * 2 + 1] = static_cast<int16_t>(std::sin(6.2831853 * 1400.0 * static_cast<double>(i) / 48000.0) * 9800.0);
            }
        }
    };
    auto measure_side_rms = [&](int level, bool stereo) -> double {
        int16_t orig[kFrames * 2];
        int16_t buf[kFrames * 2];
        make_buf(orig, stereo);
        std::memcpy(buf, orig, sizeof(buf));
        storm::audio::StormStereoPanoramaState st{};
        storm::audio::storm_apply_stereo_panorama_s16(buf, kFrames, level, st, 48000.0f, true);
        if (level == 0 && std::memcmp(buf, orig, sizeof(buf)) != 0) {
            return -1.0;
        }
        double acc = 0.0;
        for (size_t i = 256; i < kFrames; ++i) {
            const double d = static_cast<double>(buf[i * 2]) - static_cast<double>(buf[i * 2 + 1]);
            acc += d * d;
        }
        return std::sqrt(acc / static_cast<double>(kFrames - 256));
    };
    const double l0_mono = measure_side_rms(0, false);
    const double l0_st = measure_side_rms(0, true);
    const double m1 = measure_side_rms(1, false);
    const double m3 = measure_side_rms(3, false);
    const double m6 = measure_side_rms(6, false);
    const double m12 = measure_side_rms(12, false);
    const double s1 = measure_side_rms(1, true);
    const double s3 = measure_side_rms(3, true);
    const double s6 = measure_side_rms(6, true);
    const double s12 = measure_side_rms(12, true);
    const bool ok = (l0_mono == 0.0) && (l0_st >= 0.0) &&
                    (m1 < m3 && m3 < m6 && m6 < m12) &&
                    (s1 < s3 && s3 < s6 && s6 < s12);
    std::printf("[%s] E319-Panorama | L0=bit-exact mono(%.1f<%.1f<%.1f<%.1f) stereo(%.1f<%.1f<%.1f<%.1f)\n",
                ok ? "PASS" : "FAIL", m1, m3, m6, m12, s1, s3, s6, s12);
    return ok;
}

int main() {
    std::setvbuf(stdout, nullptr, _IONBF, 0);
    std::printf("STORM MEGA Core Version: %s\n", storm_mega_version());
    if (std::strcmp(storm_mega_version(), "1.4.17") != 0) {
        std::printf("[FAIL] Expected version 1.4.17, got %s\n", storm_mega_version());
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
    ok &= test_wsola_fast_forward_all_speeds(ctx, md_rom);

    // Real Sega TeraDrive x86 PC/AT DOS/V floppy boot test (if scratch test zips present)
    {
        const char* tera_files[2] = {
            "C:\\Users\\ReiKa\\.gemini\\antigravity\\brain\\cd4bf42b-0d5d-437b-b69f-58ae531196dc\\scratch\\teradrive_roms\\dosv512.zip",
            "C:\\Users\\ReiKa\\.gemini\\antigravity\\brain\\cd4bf42b-0d5d-437b-b69f-58ae531196dc\\scratch\\teradrive_roms\\manhole.zip"
        };
        const char* tera_tags[2] = { "dosv512", "manhole" };
        for (int ti = 0; ti < 2; ++ti) {
            if (FILE* fchk = std::fopen(tera_files[ti], "rb")) {
                std::fclose(fchk);
                if (storm_mega_load_rom_file(ctx, tera_files[ti]) != 0) {
                    std::printf("[FAIL] TeraDrive(%s) failed to load\n", tera_tags[ti]);
                    ok = false;
                } else {
                    for (int f = 0; f < 150; ++f) {
                        storm_mega_run_frame(ctx);
                    }
                    // Exercise Sc3000KeyboardPanel -> storm_mega_set_keyboard_key -> dosbox-pure on dosv512
                    if (ti == 0) {
                        const int seq[] = { 'd', 'i', 'r', 13 };
                        for (int kc : seq) {
                            storm_mega_set_keyboard_key(ctx, kc, 1);
                            for (int f = 0; f < 3; ++f) storm_mega_run_frame(ctx);
                            storm_mega_set_keyboard_key(ctx, kc, 0);
                            for (int f = 0; f < 3; ++f) storm_mega_run_frame(ctx);
                        }
                    }
                    for (int f = 0; f < 30; ++f) {
                        storm_mega_run_frame(ctx);
                    }
                    int fw = 0, fh = 0;
                    const uint32_t* raw_fb = nullptr;
                    if (storm_mega_get_raw_frame_rgba(ctx, &raw_fb, &fw, &fh) != 0 || !raw_fb || fw <= 0 || fh <= 0) {
                        float fps = 0.0f;
                        storm_mega_get_video_info(ctx, &fw, &fh, &fps);
                    }
                    std::vector<uint32_t> rgba(static_cast<size_t>(std::max(1, fw)) * static_cast<size_t>(std::max(1, fh)), 0u);
                    int got = (fw > 0 && fh > 0 && storm_mega_copy_frame(ctx, rgba.data(), fw, STORM_PIXEL_FORMAT_RGBA8888) == 0)
                        ? (fw * fh) : 0;
                    uint32_t first_px = rgba.empty() ? 0u : rgba[0];
                    int diff_cnt = 0;
                    for (uint32_t p : rgba) {
                        if (p != first_px) { ++diff_cnt; }
                    }
                    StormMegaRomInfo ri{};
                    storm_mega_get_rom_info(ctx, &ri);
                    if (got <= 0 || fw < 320 || fh < 200 || diff_cnt < 100 || ri.platform != STORM_PLATFORM_TERADRIVE) {
                        std::printf("[FAIL] TeraDrive(%s) frame invalid: got=%d %dx%d diff=%d plat=%d\n",
                                    tera_tags[ti], got, fw, fh, diff_cnt, ri.platform);
                        ok = false;
                    } else {
                        char ppm_path[512];
                        std::snprintf(ppm_path, sizeof(ppm_path),
                            "C:\\Users\\ReiKa\\.gemini\\antigravity\\brain\\cd4bf42b-0d5d-437b-b69f-58ae531196dc\\scratch\\teradrive_roms\\%s_frame.ppm",
                            tera_tags[ti]);
                        if (FILE* pf = std::fopen(ppm_path, "wb")) {
                            std::fprintf(pf, "P6\n%d %d\n255\n", fw, fh);
                            for (uint32_t p : rgba) {
                                uint8_t rgb[3] = { static_cast<uint8_t>(p & 0xFFu), static_cast<uint8_t>((p >> 8) & 0xFFu), static_cast<uint8_t>((p >> 16) & 0xFFu) };
                                std::fwrite(rgb, 1, 3, pf);
                            }
                            std::fclose(pf);
                        }
                        std::printf("[PASS] TeraDrive(%s) REAL x86 VGA boot: %dx%d diff_px=%d plat=%d\n",
                                    tera_tags[ti], fw, fh, diff_cnt, ri.platform);
                    }
                    storm_mega_unload_rom(ctx);
                }
            }
        }
    }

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
    ok &= test_b2_optimizations_and_netplay();
    std::printf(ok ? "ALL SMOKE TESTS PASSED\n" : "SMOKE TESTS FAILED\n");
    ok &= test_stereo_panorama_e319();
    return ok ? 0 : 1;
}
