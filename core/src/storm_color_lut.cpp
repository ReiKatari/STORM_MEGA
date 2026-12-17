#include "storm_internal.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace storm {

namespace {

inline uint8_t clamp_u8(float v) {
    if (v <= 0.0f) return 0;
    if (v >= 255.0f) return 255;
    return static_cast<uint8_t>(v + 0.5f);
}

struct ColorLutTables {
    float pow_16[256];
    float pow_22[256];
    float pow_32[256];
    float inv_16[4097];
    float inv_22[4097];

    ColorLutTables() {
        for (int i = 0; i < 256; ++i) {
            const double x = static_cast<double>(i) / 255.0;
            pow_16[i] = static_cast<float>(std::pow(x, 1.6));
            pow_22[i] = static_cast<float>(std::pow(x, 2.2));
            pow_32[i] = static_cast<float>(std::pow(x, 3.2));
        }
        for (int i = 0; i <= 4096; ++i) {
            const double x = std::clamp(static_cast<double>(i) / 4095.0, 0.0, 1.0);
            inv_16[i] = static_cast<float>(std::pow(x, 1.0 / 1.6) * 255.0);
            inv_22[i] = static_cast<float>(std::pow(x, 1.0 / 2.2) * 255.0);
        }
    }
};

const ColorLutTables& get_color_luts() {
    static const ColorLutTables kLuts;
    return kLuts;
}

inline float lookup_inv_lut(const float* inv_lut, float x) {
    const float clamped = std::clamp(x, 0.0f, 1.0f) * 4095.0f;
    const int idx = static_cast<int>(clamped);
    const float frac = clamped - static_cast<float>(idx);
    return inv_lut[idx] + (inv_lut[idx + 1] - inv_lut[idx]) * frac;
}

inline uint32_t pack_px(uint8_t r, uint8_t g, uint8_t b, int pixel_format) {
    if (pixel_format == STORM_PIXEL_FORMAT_BGRA8888) {
        return (0xFFu << 24) | (static_cast<uint32_t>(r) << 16) |
               (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(b);
    }
    return (0xFFu << 24) | (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
}

inline void unpack_rgba(uint32_t px, uint8_t& r, uint8_t& g, uint8_t& b) {
    r = static_cast<uint8_t>(px & 0xFFu);
    g = static_cast<uint8_t>((px >> 8) & 0xFFu);
    b = static_cast<uint8_t>((px >> 16) & 0xFFu);
}

inline size_t rgb555_key(uint32_t px) {
    return static_cast<size_t>(((px & 0xF8u) >> 3) | (((px >> 8) & 0xF8u) << 2) | (((px >> 16) & 0xF8u) << 7));
}

void apply_color_correction(uint8_t& r, uint8_t& g, uint8_t& b, int mode, bool is_handheld_lcd) {
    if (mode == STORM_COLOR_CORRECTION_DISABLED) {
        return;
    }

    const ColorLutTables& luts = get_color_luts();

    // Authentic Sega VDP non-linear DAC staircase / CRT Sony Trinitron / Game Gear STN / Nomad LCD LUTs (MEGA-044)
    static const uint8_t kSegaVdpCurve[32] = {
        0, 12, 24, 38, 52, 62, 70, 79,
        87, 94, 102, 109, 116, 123, 130, 137,
        144, 151, 158, 165, 172, 180, 189, 197,
        206, 215, 224, 232, 239, 245, 250, 255
    };
    static const uint8_t kGameGearStnCurve[32] = {
        4, 12, 20, 29, 38, 48, 58, 69,
        80, 91, 102, 113, 124, 135, 145, 155,
        165, 174, 183, 192, 200, 208, 215, 222,
        228, 234, 239, 244, 248, 251, 253, 255
    };

    if (mode == STORM_COLOR_CORRECTION_CRT_NTSC) {
        // CRT NTSC 1990 Sony Trinitron (SMPTE-C / NTSC-J warm P22 phosphor gamut)
        const float lr = luts.pow_22[r];
        const float lg = luts.pow_22[g];
        const float lb = luts.pow_22[b];

        const float cr = std::clamp(0.955f * lr + 0.045f * lg - 0.012f * lb, 0.0f, 1.0f);
        const float cg = std::clamp(-0.015f * lr + 0.960f * lg + 0.055f * lb, 0.0f, 1.0f);
        const float cb = std::clamp(0.010f * lr + 0.040f * lg + 0.920f * lb, 0.0f, 1.0f);

        r = clamp_u8(lookup_inv_lut(luts.inv_22, cr));
        g = clamp_u8(lookup_inv_lut(luts.inv_22, cg));
        b = clamp_u8(lookup_inv_lut(luts.inv_22, cb));
        return;
    }

    if (mode == STORM_COLOR_CORRECTION_CORRECT_CURVES) {
        const uint8_t* curve = is_handheld_lcd ? kGameGearStnCurve : kSegaVdpCurve;
        r = curve[r >> 3];
        g = curve[g >> 3];
        b = curve[b >> 3];
        return;
    }

    if (mode == STORM_COLOR_CORRECTION_REDUCE_CONTRAST) {
        // Game Gear STN passive LCD profile
        const float sr = static_cast<float>(kGameGearStnCurve[r >> 3]);
        const float sg = static_cast<float>(kGameGearStnCurve[g >> 3]);
        const float sb = static_cast<float>(kGameGearStnCurve[b >> 3]);
        const float nr = sr * 0.86f + sg * 0.10f + sb * 0.04f;
        const float ng = sr * 0.06f + sg * 0.88f + sb * 0.06f;
        const float nb = sr * 0.04f + sg * 0.10f + sb * 0.86f;
        r = clamp_u8(nr * (226.0f - 18.0f) / 255.0f + 18.0f);
        g = clamp_u8(ng * (228.0f - 18.0f) / 255.0f + 18.0f);
        b = clamp_u8(nb * (220.0f - 16.0f) / 255.0f + 16.0f);
        return;
    }

    if (mode == STORM_COLOR_CORRECTION_LOW_CONTRAST) {
        // Sega Nomad passive backlit LCD profile
        const float lr = luts.pow_22[r];
        const float lg = luts.pow_22[g];
        const float lb = luts.pow_22[b];
        const float cr = std::clamp(0.84f * lr + 0.11f * lg + 0.05f * lb, 0.0f, 1.0f);
        const float cg = std::clamp(0.08f * lr + 0.84f * lg + 0.08f * lb, 0.0f, 1.0f);
        const float cb = std::clamp(0.05f * lr + 0.11f * lg + 0.80f * lb, 0.0f, 1.0f);
        r = clamp_u8(lookup_inv_lut(luts.inv_22, cr) * 0.84f + 22.0f);
        g = clamp_u8(lookup_inv_lut(luts.inv_22, cg) * 0.84f + 22.0f);
        b = clamp_u8(lookup_inv_lut(luts.inv_22, cb) * 0.82f + 20.0f);
        return;
    }

    const float lr = luts.pow_22[kSegaVdpCurve[r >> 3]];
    const float lg = luts.pow_22[kSegaVdpCurve[g >> 3]];
    const float lb = luts.pow_22[kSegaVdpCurve[b >> 3]];
    float cr = lr, cg = lg, cb = lb;

    if (mode == STORM_COLOR_CORRECTION_MODERN_BALANCED) {
        // Sega Modern Balanced: slight warm CRT balance with full black level
        cr = std::clamp(0.96f * lr + 0.04f * lg, 0.0f, 1.0f);
        cg = std::clamp(0.02f * lr + 0.96f * lg + 0.02f * lb, 0.0f, 1.0f);
        cb = std::clamp(0.02f * lg + 0.94f * lb, 0.0f, 1.0f);
    } else if (mode == STORM_COLOR_CORRECTION_MODERN_BOOST) {
        // Sega Arcade / Modern Boost: vivid color punch
        cr = std::clamp(lr * 1.12f - lg * 0.04f - lb * 0.02f, 0.0f, 1.0f);
        cg = std::clamp(-lr * 0.03f + lg * 1.12f - lb * 0.03f, 0.0f, 1.0f);
        cb = std::clamp(-lr * 0.02f - lg * 0.04f + lb * 1.10f, 0.0f, 1.0f);
    } else if (mode == STORM_COLOR_CORRECTION_MODERN_ACCURATE) {
        // Sega VDP Accurate D65
        cr = std::clamp(0.98f * lr + 0.02f * lg, 0.0f, 1.0f);
        cg = std::clamp(0.98f * lg + 0.02f * lb, 0.0f, 1.0f);
        cb = std::clamp(0.02f * lg + 0.97f * lb, 0.0f, 1.0f);
    }

    r = clamp_u8(lookup_inv_lut(luts.inv_22, cr));
    g = clamp_u8(lookup_inv_lut(luts.inv_22, cg));
    b = clamp_u8(lookup_inv_lut(luts.inv_22, cb));
}

} // namespace

void VideoPostProcessor::reset() {
    prev_frame.clear();
    prev_w = 0;
    prev_h = 0;
}

void VideoPostProcessor::ensure_lut(int cc_mode, bool is_handheld_lcd, int pixel_format) {
    if (!rgb555_lut.empty() &&
        lut_cc_mode == cc_mode &&
        lut_is_handheld_lcd == is_handheld_lcd &&
        lut_pixel_format == pixel_format) {
        return;
    }
    lut_cc_mode = cc_mode;
    lut_is_handheld_lcd = is_handheld_lcd;
    lut_pixel_format = pixel_format;
    rgb555_lut.resize(32768);
    for (int b5 = 0; b5 < 32; ++b5) {
        const uint8_t b8 = static_cast<uint8_t>((b5 << 3) | (b5 >> 2));
        for (int g5 = 0; g5 < 32; ++g5) {
            const uint8_t g8 = static_cast<uint8_t>((g5 << 3) | (g5 >> 2));
            for (int r5 = 0; r5 < 32; ++r5) {
                uint8_t r = static_cast<uint8_t>((r5 << 3) | (r5 >> 2));
                uint8_t g = g8;
                uint8_t b = b8;
                apply_color_correction(r, g, b, cc_mode, is_handheld_lcd);
                const size_t key = static_cast<size_t>(r5 | (g5 << 5) | (b5 << 10));
                rgb555_lut[key] = pack_px(r, g, b, pixel_format);
            }
        }
    }
}

void VideoPostProcessor::process_frame(const uint32_t* src_rgba, int w, int h,
                                       int color_correction_mode,
                                       int ghosting_pct,
                                       int video_filter,
                                       bool is_handheld_lcd,
                                       uint32_t* dst, int dst_stride_px, int pixel_format,
                                       bool use_simd) {
    if (!src_rgba || !dst || w <= 0 || h <= 0) return;
    if (dst_stride_px < w) dst_stride_px = w;

    const int ghost_alpha = std::clamp(ghosting_pct, 0, 100) * 140 / 100;
    const bool sw_scan = (video_filter == STORM_VIDEO_FILTER_CRT_SCANLINES);
    const bool sw_bilin = (video_filter == STORM_VIDEO_FILTER_BILINEAR);

    // Fast Path 1: Zero ghosting, no color correction, GPU handles shader pass
    if (ghost_alpha == 0 && color_correction_mode == STORM_COLOR_CORRECTION_DISABLED && !sw_scan && !sw_bilin) {
        if (pixel_format == STORM_PIXEL_FORMAT_RGBA8888) {
            if (dst_stride_px == w) {
                std::memcpy(dst, src_rgba, static_cast<size_t>(w) * static_cast<size_t>(h) * sizeof(uint32_t));
            } else {
                for (int y = 0; y < h; ++y) {
                    std::memcpy(dst + static_cast<size_t>(y) * dst_stride_px,
                                src_rgba + static_cast<size_t>(y) * w,
                                static_cast<size_t>(w) * sizeof(uint32_t));
                }
            }
        } else {
            if (dst_stride_px == w) {
                StormCompiler::swizzle_rgba_to_bgra(src_rgba, dst, w * h, use_simd);
            } else {
                for (int y = 0; y < h; ++y) {
                    StormCompiler::swizzle_rgba_to_bgra(src_rgba + static_cast<size_t>(y) * w,
                                                        dst + static_cast<size_t>(y) * dst_stride_px,
                                                        w, use_simd);
                }
            }
        }
        return;
    }

    // Fast Path 2: Zero ghosting + Color Correction via 128 KiB cached RGB555 LUT (single pass)
    if (ghost_alpha == 0 && !sw_scan && !sw_bilin) {
        ensure_lut(color_correction_mode, is_handheld_lcd, pixel_format);
        const uint32_t* lut = rgb555_lut.data();
        if (dst_stride_px == w) {
            StormCompiler::apply_rgb555_lut_row(src_rgba, dst, w * h, lut, use_simd);
        } else {
            for (int y = 0; y < h; ++y) {
                StormCompiler::apply_rgb555_lut_row(src_rgba + static_cast<size_t>(y) * w,
                                                    dst + static_cast<size_t>(y) * dst_stride_px,
                                                    w, lut, use_simd);
            }
        }
        return;
    }

    const size_t total = static_cast<size_t>(w) * static_cast<size_t>(h);
    if (ghost_alpha > 0 && (prev_w != w || prev_h != h || prev_frame.size() != total)) {
        prev_frame.assign(src_rgba, src_rgba + total);
        prev_w = w;
        prev_h = h;
    }

    // Fast Path 3: SIMD LCD ghosting without color correction / software filter
    if (ghost_alpha > 0 && color_correction_mode == STORM_COLOR_CORRECTION_DISABLED && !sw_scan && !sw_bilin) {
        const bool bgra_out = (pixel_format == STORM_PIXEL_FORMAT_BGRA8888);
        if (dst_stride_px == w) {
            StormCompiler::blend_ghosting_row(src_rgba, prev_frame.data(), dst, static_cast<int>(total),
                                              ghost_alpha, bgra_out, use_simd);
        } else {
            for (int y = 0; y < h; ++y) {
                StormCompiler::blend_ghosting_row(src_rgba + static_cast<size_t>(y) * w,
                                                  prev_frame.data() + static_cast<size_t>(y) * w,
                                                  dst + static_cast<size_t>(y) * dst_stride_px,
                                                  w, ghost_alpha, bgra_out, use_simd);
            }
        }
        return;
    }

    // General Path (LCD ghosting + Color Correction / software scanline or bilinear fallback)
    const bool use_lut = (color_correction_mode != STORM_COLOR_CORRECTION_DISABLED);
    if (use_lut) {
        ensure_lut(color_correction_mode, is_handheld_lcd, STORM_PIXEL_FORMAT_RGBA8888);
    }
    const uint32_t* lut = use_lut ? rgb555_lut.data() : nullptr;

    for (int y = 0; y < h; ++y) {
        const uint32_t* srow = src_rgba + static_cast<size_t>(y) * w;
        uint32_t* prow = (ghost_alpha > 0) ? (prev_frame.data() + static_cast<size_t>(y) * w) : nullptr;
        uint32_t* drow = dst + static_cast<size_t>(y) * dst_stride_px;

        for (int x = 0; x < w; ++x) {
            uint32_t c = srow[x];
            if (ghost_alpha > 0) {
                uint8_t r, g, b, pr, pg, pb;
                unpack_rgba(c, r, g, b);
                unpack_rgba(prow[x], pr, pg, pb);
                r = static_cast<uint8_t>((r * (256 - ghost_alpha) + pr * ghost_alpha) >> 8);
                g = static_cast<uint8_t>((g * (256 - ghost_alpha) + pg * ghost_alpha) >> 8);
                b = static_cast<uint8_t>((b * (256 - ghost_alpha) + pb * ghost_alpha) >> 8);
                c = 0xFF000000u | (static_cast<uint32_t>(b) << 16) | (static_cast<uint32_t>(g) << 8) | r;
                prow[x] = c;
            }
            if (lut) {
                c = lut[rgb555_key(c)];
            }
            uint8_t r, g, b;
            unpack_rgba(c, r, g, b);
            if (sw_scan && (y & 1)) {
                r = static_cast<uint8_t>((r * 224) >> 8);
                g = static_cast<uint8_t>((g * 224) >> 8);
                b = static_cast<uint8_t>((b * 224) >> 8);
            } else if (sw_bilin && x + 1 < w) {
                uint32_t nc = srow[x + 1];
                if (lut) nc = lut[rgb555_key(nc)];
                uint8_t nr, ng, nb;
                unpack_rgba(nc, nr, ng, nb);
                r = static_cast<uint8_t>((r * 3 + nr) >> 2);
                g = static_cast<uint8_t>((g * 3 + ng) >> 2);
                b = static_cast<uint8_t>((b * 3 + nb) >> 2);
            }
            drow[x] = pack_px(r, g, b, pixel_format);
        }
    }
}

} // namespace storm
