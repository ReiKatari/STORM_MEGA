/*
 * Sega System E arcade hardware driver for GenPlusGX inside STORM MEGA.
 * Hardware reference: MAME segae.cpp, 315_5124.cpp, and segacrp2_device.cpp (315-5177).
 *
 * Architecture:
 *   CPU      : Z80B @ 5.3693175 MHz (342 Z80 cycles/line = 5130 M-cycles/line, 262 lines NTSC)
 *   Memory   : $0000-$7FFF fixed ROM (optional Sega 315-5177 opcode/data decryption for Astro Flash)
 *              $8000-$BFFF read: 16KB banked ROM ($10000 + (port_f7 & 0x0F) * $4000)
 *                          write: direct 16KB VRAM write into selected VDP/bank (port_f7 >> 5)
 *              $C000-$FFFF 16KB Work RAM (work_ram[0..0x3FFF])
 *   Video    : Dual Sega 315-5124 (SMS Mode 4) VDPs, each with 2x16KB banked VRAM + 32B CRAM
 *              VDP1 (background): ports $BA/$BB, bank = (port_f7 >> 7) & 1
 *              VDP2 (foreground): ports $BE/$BF, bank = (port_f7 >> 6) & 1, drives Z80 IRQ
 *              Composite: pixel = vdp2_y1 ? vdp2_rgb : vdp1_rgb
 *   Audio    : Dual SN76489 PSG (ports $7B and $7E/$7F routed to GenPlusGX PSG)
 *   I/O      : $7E read = VDP1 V-counter, $E0/$E1/$E2 = inputs, $F2/$F3 = DIPs,
 *              $F7 = banking, $F8-$FB = 8255 PPI (+ ADC0804 steering/throttle for Hang-On Jr.)
 */

#include "shared.h"
#include "storm_arcade.h"
#include <ctype.h>
#include <string.h>

typedef struct {
    uint8_t  vram[2][0x4000];
    uint8_t  cram[32];
    uint16_t cram_rgb565[32];
    uint8_t  reg[16];
    uint16_t addr;
    uint8_t  code;
    uint8_t  latch;
    uint8_t  pending;
    uint8_t  read_buf;
    uint8_t  status;
    uint8_t  h_counter;
    uint8_t  vscroll_latch;
    uint8_t  vint_pending;
    uint8_t  hint_pending;
    uint8_t  bank;
} SysEVdp;

uint8_t *storm_syse_dec_op = NULL;

static SysEVdp syse_vdp[2]; /* [0] = VDP1 (back), [1] = VDP2 (front) */
static uint8_t syse_port_f7 = 0;
static uint8_t syse_rom_bank = 0;
static uint8_t *syse_vram_write_ptr = NULL;
static uint8_t syse_vcount = 0;
static uint8_t syse_zero_page[0x400];

/* 315-5177 decrypted opcode & data buffers (Astro Flash) */
static int     syse_is_encrypted_5177 = 0;
static uint8_t syse_dec_opcodes[0x8000];
static uint8_t syse_dec_data[0x8000];

/* Game-specific hardware flags */
static int     syse_is_hangonjr = 0;
static int     syse_is_tetrisse = 0;

/* 8255 PPI + ADC0804 state (Hang-On Jr.) */
static uint8_t syse_ppi_ctrl = 0x9B;
static uint8_t syse_ppi_port_b = 0;
static uint8_t syse_ppi_port_c = 0;
static uint8_t syse_adc_prev_wr = 1;
static uint8_t syse_adc_intr = 1; /* active-low /INTR: 1=idle, 0=data ready */
static uint8_t syse_adc_result = 0x80;

static inline uint16_t syse_cram_to_rgb565(uint8_t val)
{
    /* 6-bit SMS CRAM: 00BBGGRR -> expand 2-bit channels to RGB565 */
    int r2 = (val >> 0) & 3;
    int g2 = (val >> 2) & 3;
    int b2 = (val >> 4) & 3;
    int r5 = (r2 << 3) | (r2 << 1) | (r2 >> 1);
    int g6 = (g2 << 4) | (g2 << 2) | g2;
    int b5 = (b2 << 3) | (b2 << 1) | (b2 >> 1);
    return (uint16_t)((r5 << 11) | (g6 << 5) | b5);
}

static int syse_str_icontains(const char *hay, const char *needle)
{
    size_t nlen;
    if (!hay || !needle || !needle[0]) return 0;
    nlen = strlen(needle);
    for (; *hay; hay++)
    {
        size_t i = 0;
        while (i < nlen && hay[i] &&
               tolower((unsigned char)hay[i]) == tolower((unsigned char)needle[i]))
        {
            i++;
        }
        if (i == nlen) return 1;
    }
    return 0;
}

static inline uint8_t syse_bitswap8(uint8_t src, int b7, int b6, int b5, int b4, int b3, int b2, int b1, int b0)
{
    return (uint8_t)(
        (((src >> b7) & 1u) << 7) |
        (((src >> b6) & 1u) << 6) |
        (((src >> b5) & 1u) << 5) |
        (((src >> b4) & 1u) << 4) |
        (((src >> b3) & 1u) << 3) |
        (((src >> b2) & 1u) << 2) |
        (((src >> b1) & 1u) << 1) |
        (((src >> b0) & 1u) << 0));
}

/* Exact Sega 315-5177 decryption from MAME segacrp2_device.cpp (Astro Flash) */
static void syse_decrypt_315_5177(const uint8_t *src_rom)
{
    static const uint8_t swaptable[24][4] = {
        { 6,4,2,0 }, { 4,6,2,0 }, { 2,4,6,0 }, { 0,4,2,6 },
        { 6,2,4,0 }, { 6,0,2,4 }, { 6,4,0,2 }, { 2,6,4,0 },
        { 4,2,6,0 }, { 4,6,0,2 }, { 6,0,4,2 }, { 0,6,4,2 },
        { 4,0,6,2 }, { 0,4,6,2 }, { 6,2,0,4 }, { 2,6,0,4 },
        { 0,6,2,4 }, { 2,0,6,4 }, { 0,2,6,4 }, { 4,2,0,6 },
        { 2,4,0,6 }, { 4,0,2,6 }, { 2,0,4,6 }, { 0,2,4,6 }
    };
    static const uint8_t xor_table[128] = {
        0x04,0x54,0x51,0x15,0x40,0x44,0x01,0x51,0x55,0x10,0x44,0x41,
        0x05,0x55,0x50,0x14,0x41,0x45,0x00,0x50,0x54,0x11,0x45,0x40,
        0x04,0x54,0x51,0x15,0x40,0x44,0x01,0x51,0x55,0x10,0x44,0x41,
        0x05,0x55,0x50,0x14,0x41,0x45,0x00,0x50,0x54,0x11,0x45,0x40,
        0x04,0x54,0x51,0x15,0x40,0x44,0x01,0x51,0x55,0x10,0x44,0x41,
        0x05,0x55,0x50,0x14,

        0x04,0x54,0x51,0x15,0x40,0x44,0x01,0x51,0x55,0x10,0x44,0x41,
        0x05,0x55,0x50,0x14,0x41,0x45,0x00,0x50,0x54,0x11,0x45,0x40,
        0x04,0x54,0x51,0x15,0x40,0x44,0x01,0x51,0x55,0x10,0x44,0x41,
        0x05,0x55,0x50,0x14,0x41,0x45,0x00,0x50,0x54,0x11,0x45,0x40,
        0x04,0x54,0x51,0x15,0x40,0x44,0x01,0x51,0x55,0x10,0x44,0x41,
        0x05,0x55,0x50,0x14
    };
    static const int swap_table[128] = {
        0,0,0,0,
        1,1,1,1,1,
        2,2,2,2,2,
        3,3,3,3,
        4,4,4,4,4,
        5,5,5,5,5,
        6,6,6,6,6,
        7,7,7,7,7,
        8,8,8,8,
        9,9,9,9,9,
        10,10,10,10,10,
        11,11,11,11,11,
        12,12,12,12,12,
        13,13,

        8,8,8,8,
        9,9,9,9,9,
        10,10,10,10,10,
        11,11,11,11,
        12,12,12,12,12,
        13,13,13,13,13,
        14,14,14,14,14,
        15,15,15,15,15,
        16,16,16,16,
        17,17,17,17,17,
        18,18,18,18,18,
        19,19,19,19,19,
        20,20,20,20,20,
        21,21
    };

    int a;
    for (a = 0; a < 0x8000; a++)
    {
        uint8_t src = src_rom[a];
        int row = (((a >> 14) & 1) << 5)
                | (((a >> 12) & 1) << 4)
                | (((a >>  9) & 1) << 3)
                | (((a >>  6) & 1) << 2)
                | (((a >>  3) & 1) << 1)
                |  (a & 1);
        const uint8_t *t_op = swaptable[swap_table[2 * row]];
        const uint8_t *t_da = swaptable[swap_table[2 * row + 1]];
        syse_dec_opcodes[a] = syse_bitswap8(src, 7, t_op[0], 5, t_op[1], 3, t_op[2], 1, t_op[3]) ^ xor_table[2 * row];
        syse_dec_data[a]    = syse_bitswap8(src, 7, t_da[0], 5, t_da[1], 3, t_da[2], 1, t_da[3]) ^ xor_table[2 * row + 1];
    }
}

static void syse_update_z80_readmap(void)
{
    int i;
    uint8_t *fixed_base = syse_is_encrypted_5177 ? syse_dec_data : cart.rom;
    uint32_t bank_off = 0x10000u + ((uint32_t)syse_rom_bank * 0x4000u);

    /* $0000-$7FFF: 32KB fixed ROM */
    for (i = 0; i < 32; i++)
    {
        z80_readmap[i] = (cart.romsize >= 0x8000u) ? (fixed_base + (i << 10)) : syse_zero_page;
    }

    /* $8000-$BFFF: 16KB banked ROM */
    for (i = 0; i < 16; i++)
    {
        uint32_t off = bank_off + ((uint32_t)i << 10);
        if (off + 0x400u <= (uint32_t)cart.romsize)
            z80_readmap[32 + i] = cart.rom + off;
        else
            z80_readmap[32 + i] = syse_zero_page;
    }

    /* $C000-$FFFF: 16KB Work RAM */
    for (i = 0; i < 16; i++)
    {
        z80_readmap[48 + i] = work_ram + (i << 10);
    }
}

static void syse_bank_write(uint8_t data)
{
    int idx = (data >> 5) & 7;
    int which_vdp, bank_sel;

    syse_port_f7 = data;
    syse_vdp[0].bank = (data >> 7) & 1;
    syse_vdp[1].bank = (data >> 6) & 1;

    if (idx & 1)
    {
        which_vdp = 0;
        bank_sel = (idx & 4) ? 0 : 1;
    }
    else
    {
        which_vdp = 1;
        bank_sel = (idx & 2) ? 0 : 1;
    }
    syse_vram_write_ptr = syse_vdp[which_vdp].vram[bank_sel];

    syse_rom_bank = data & 0x0F;
    syse_update_z80_readmap();
}

static void syse_vdp_update_irq(void)
{
    SysEVdp *v2 = &syse_vdp[1];
    int active = (((v2->reg[1] & 0x20) && v2->vint_pending) ||
                  ((v2->reg[0] & 0x10) && v2->hint_pending)) ? 1 : 0;
    Z80.irq_state = active ? ASSERT_LINE : CLEAR_LINE;
}

static uint8_t syse_vdp_ctrl_r(int which)
{
    SysEVdp *v = &syse_vdp[which];
    uint8_t s = v->status;
    v->status &= 0x1F;
    v->pending = 0;
    v->vint_pending = 0;
    v->hint_pending = 0;
    if (which == 1)
        syse_vdp_update_irq();
    return s;
}

static void syse_vdp_ctrl_w(int which, uint8_t data)
{
    SysEVdp *v = &syse_vdp[which];
    if (!v->pending)
    {
        v->latch = data;
        v->addr = (uint16_t)((v->addr & 0x3F00u) | data);
        v->pending = 1;
    }
    else
    {
        v->pending = 0;
        v->addr = (uint16_t)(((data & 0x3Fu) << 8) | v->latch);
        v->code = (data >> 6) & 3;
        if (v->code == 0)
        {
            v->read_buf = v->vram[v->bank][v->addr & 0x3FFF];
            v->addr = (uint16_t)((v->addr + 1) & 0x3FFF);
        }
        else if (v->code == 2)
        {
            v->reg[data & 0x0F] = v->latch;
            if (which == 1)
                syse_vdp_update_irq();
        }
    }
}

static uint8_t syse_vdp_data_r(int which)
{
    SysEVdp *v = &syse_vdp[which];
    uint8_t r = v->read_buf;
    v->pending = 0;
    v->read_buf = v->vram[v->bank][v->addr & 0x3FFF];
    v->addr = (uint16_t)((v->addr + 1) & 0x3FFF);
    return r;
}

static void syse_vdp_data_w(int which, uint8_t data)
{
    SysEVdp *v = &syse_vdp[which];
    v->pending = 0;
    v->read_buf = data;
    if (v->code == 3)
    {
        int idx = v->addr & 0x1F;
        v->cram[idx] = data & 0x3F;
        v->cram_rgb565[idx] = syse_cram_to_rgb565(data & 0x3F);
    }
    else
    {
        v->vram[v->bank][v->addr & 0x3FFF] = data;
    }
    v->addr = (uint16_t)((v->addr + 1) & 0x3FFF);
}

/* ==================== Hang-On Jr. 8255 PPI + ADC0804 ==================== */
static void syse_adc_update_pins(void)
{
    uint8_t wr = (syse_ppi_port_c >> 3) & 1;
    uint8_t rd = (syse_ppi_port_c >> 2) & 1;

    if (wr == 0)
    {
        /* /WR low resets /INTR */
        syse_adc_intr = 1;
    }
    else if (syse_adc_prev_wr == 0 && wr == 1)
    {
        /* Rising edge on /WR starts & completes ADC0804 conversion */
        int ch = syse_ppi_port_c & 1;
        if (ch == 0)
        {
            /* Steering handlebar: center=0x80, left=0x30, right=0xD0 */
            if (storm_arcade_p1_keys & STORM_ARC_KEY_LEFT)       syse_adc_result = 0x30;
            else if (storm_arcade_p1_keys & STORM_ARC_KEY_RIGHT) syse_adc_result = 0xD0;
            else                                                 syse_adc_result = 0x80;
        }
        else
        {
            /* Throttle grip: 0x00 idle .. 0xE0 full gas */
            if (storm_arcade_p1_keys & (STORM_ARC_KEY_A | STORM_ARC_KEY_B | STORM_ARC_KEY_UP))
                syse_adc_result = 0xE0;
            else
                syse_adc_result = 0x00;
        }
        syse_adc_intr = 0; /* /INTR asserted low = conversion done */
    }
    syse_adc_prev_wr = wr;

    if (rd == 0)
    {
        /* /RD low clears /INTR */
        syse_adc_intr = 1;
    }
}

static uint8_t syse_ppi_read(unsigned int port)
{
    switch (port & 3)
    {
        case 0: /* Port A: ADC0804 output on Hang-On Jr. */
            if (syse_is_hangonjr)
            {
                syse_adc_intr = 1;
                return syse_adc_result;
            }
            return 0xFF;
        case 1: /* Port B */
            return syse_ppi_port_b;
        case 2: /* Port C: bit 4 = ADC /INTR on Hang-On Jr. */
            if (syse_is_hangonjr)
            {
                return (uint8_t)((syse_ppi_port_c & 0x0Fu) | ((syse_adc_intr & 1u) << 4) | 0xE0u);
            }
            return syse_ppi_port_c;
        case 3:
            return syse_ppi_ctrl;
    }
    return 0xFF;
}

static void syse_ppi_write(unsigned int port, uint8_t data)
{
    switch (port & 3)
    {
        case 0:
            break;
        case 1:
            syse_ppi_port_b = data;
            break;
        case 2:
            syse_ppi_port_c = data;
            if (syse_is_hangonjr) syse_adc_update_pins();
            break;
        case 3:
            if (data & 0x80)
            {
                /* Mode set */
                syse_ppi_ctrl = data;
                syse_ppi_port_b = 0;
                syse_ppi_port_c = 0;
                if (syse_is_hangonjr) syse_adc_update_pins();
            }
            else
            {
                /* Bit Set/Reset (BSR) on Port C */
                int bit = (data >> 1) & 7;
                if (data & 1) syse_ppi_port_c |= (uint8_t)(1u << bit);
                else          syse_ppi_port_c &= (uint8_t)~(1u << bit);
                if (syse_is_hangonjr) syse_adc_update_pins();
            }
            break;
    }
}

/* ==================== Z80 Memory & Port Handlers ==================== */
static unsigned char syse_mem_r(unsigned int address)
{
    address &= 0xFFFFu;
    if (address < 0x8000u)
    {
        if (cart.romsize < 0x8000u) return 0xFF;
        return syse_is_encrypted_5177 ? syse_dec_data[address] : cart.rom[address];
    }
    if (address < 0xC000u)
    {
        uint32_t off = 0x10000u + ((uint32_t)syse_rom_bank * 0x4000u) + (address & 0x3FFFu);
        return (off < (uint32_t)cart.romsize) ? cart.rom[off] : 0xFF;
    }
    return work_ram[address & 0x3FFFu];
}

static void syse_mem_w(unsigned int address, unsigned char data)
{
    address &= 0xFFFFu;
    if (address >= 0xC000u)
    {
        work_ram[address & 0x3FFFu] = data;
    }
    else if (address >= 0x8000u)
    {
        if (syse_vram_write_ptr)
            syse_vram_write_ptr[address & 0x3FFFu] = data;
    }
}

static uint8_t syse_pack_joy(uint32_t keys)
{
    uint8_t v = 0xFF;
    if (keys & STORM_ARC_KEY_UP)    v &= (uint8_t)~0x01;
    if (keys & STORM_ARC_KEY_DOWN)  v &= (uint8_t)~0x02;
    if (keys & STORM_ARC_KEY_LEFT)  v &= (uint8_t)~0x04;
    if (keys & STORM_ARC_KEY_RIGHT) v &= (uint8_t)~0x08;
    if (keys & STORM_ARC_KEY_A)     v &= (uint8_t)~0x10;
    if (keys & STORM_ARC_KEY_B)     v &= (uint8_t)~0x20;
    return v;
}

static unsigned char syse_port_r(unsigned int port)
{
    port &= 0xFFu;
    switch (port)
    {
        case 0x7E: return syse_vcount;
        case 0x7F: return 0x00; /* H-counter */
        case 0xBA: return syse_vdp_data_r(0);
        case 0xBB: return syse_vdp_ctrl_r(0);
        case 0xBE: return syse_vdp_data_r(1);
        case 0xBF: return syse_vdp_ctrl_r(1);
        case 0xE0:
        {
            uint8_t v = 0xFF;
            if (storm_arcade_p1_keys & (STORM_ARC_KEY_COIN | STORM_ARC_KEY_SELECT)) v &= (uint8_t)~0x01;
            if (storm_arcade_p2_keys & (STORM_ARC_KEY_COIN | STORM_ARC_KEY_SELECT)) v &= (uint8_t)~0x02;
            if (syse_is_hangonjr)
            {
                if (storm_arcade_p1_keys & STORM_ARC_KEY_START) v &= (uint8_t)~0x10;
            }
            else
            {
                if (storm_arcade_p1_keys & STORM_ARC_KEY_START) v &= (uint8_t)~0x40;
                if (storm_arcade_p2_keys & STORM_ARC_KEY_START) v &= (uint8_t)~0x80;
            }
            return v;
        }
        case 0xE1:
            return syse_is_hangonjr ? 0xFF : syse_pack_joy(storm_arcade_p1_keys);
        case 0xE2:
            return syse_is_hangonjr ? 0xFF : syse_pack_joy(storm_arcade_p2_keys);
        case 0xF2: /* SW1 Coinage DIP (1C/1C active-low = 0xFF) */
            return 0xFF;
        case 0xF3: /* SW2 Game DIP (normal defaults; Demo Sound ON bit 1 low for Tetris) */
            return syse_is_tetrisse ? 0xFD : 0xFF;
        case 0xF8:
        case 0xF9:
        case 0xFA:
        case 0xFB:
            return syse_ppi_read(port - 0xF8);
        default:
            return 0xFF;
    }
}

static void syse_port_w(unsigned int port, unsigned char data)
{
    port &= 0xFFu;
    switch (port)
    {
        case 0x7B:
        case 0x7E:
        case 0x7F:
            psg_write(mcycles_vdp, data);
            break;
        case 0xBA: syse_vdp_data_w(0, data); break;
        case 0xBB: syse_vdp_ctrl_w(0, data); break;
        case 0xBE: syse_vdp_data_w(1, data); break;
        case 0xBF: syse_vdp_ctrl_w(1, data); break;
        case 0xF7: syse_bank_write(data); break;
        case 0xF8:
        case 0xF9:
        case 0xFA:
        case 0xFB:
            syse_ppi_write(port - 0xF8, data);
            break;
        default:
            break;
    }
}

/* ==================== Dual 315-5124 Mode 4 Scanline Renderer ==================== */
static void syse_render_vdp_line(SysEVdp *v, int line, uint16_t *rgb_out, uint8_t *y1_out)
{
    uint8_t col_buf[256];
    uint8_t bg_prio[256];
    uint8_t spr_drawn[256];
    const uint8_t *vr = v->vram[v->bank];
    int x;

    /* Display disabled -> fill with overscan backdrop */
    if (!(v->reg[1] & 0x40))
    {
        uint16_t bgc = v->cram_rgb565[16 + (v->reg[7] & 0x0F)];
        uint8_t bg_y1 = (v->reg[7] & 0x0F) ? 1 : 0;
        for (x = 0; x < 256; x++)
        {
            rgb_out[x] = bgc;
            y1_out[x] = bg_y1;
        }
        return;
    }

    /* 1. Render Background layer (SMS Mode 4, 32x28 nametable) */
    {
        int nt_base = ((int)(v->reg[2] & 0x0E) << 10) & 0x3800;
        int row_hscroll = ((line < 16) && (v->reg[0] & 0x40)) ? 0 : (int)v->reg[8];
        int right_lock = (v->reg[0] & 0x80) ? 1 : 0;
        int vscroll_val = (int)v->vscroll_latch;

        for (x = 0; x < 256; x++)
        {
            int col_screen = x >> 3;
            int vs = (right_lock && col_screen >= 24) ? 0 : vscroll_val;
            int sy = line + vs;
            if (sy >= 224) sy -= 224;
            {
                int sx = (x - row_hscroll) & 0xFF;
                int tx = sx >> 3;
                int px = sx & 7;
                int nt_addr = (nt_base + ((sy >> 3) << 6) + (tx << 1)) & 0x3FFE;
                uint16_t entry = (uint16_t)vr[nt_addr] | ((uint16_t)vr[nt_addr + 1] << 8);
                int tile = entry & 0x1FF;
                int hflip = (entry >> 9) & 1;
                int vflip = (entry >> 10) & 1;
                int pal = (entry >> 11) & 1;
                int prio = (entry >> 12) & 1;
                int ty = vflip ? (7 - (sy & 7)) : (sy & 7);
                int shift = hflip ? px : (7 - px);
                int taddr = ((tile << 5) + (ty << 2)) & 0x3FFC;
                int c = ((vr[taddr + 0] >> shift) & 1)
                      | (((vr[taddr + 1] >> shift) & 1) << 1)
                      | (((vr[taddr + 2] >> shift) & 1) << 2)
                      | (((vr[taddr + 3] >> shift) & 1) << 3);
                col_buf[x] = (uint8_t)(c | (pal << 4));
                bg_prio[x] = (uint8_t)((prio && c != 0) ? 1 : 0);
            }
        }
    }

    /* 2. Render Sprites (up to 8 sprites per scanline, 64 entries in SAT) */
    memset(spr_drawn, 0, sizeof(spr_drawn));
    {
        int sat_base = ((int)(v->reg[5] & 0x7E) << 7) & 0x3F00;
        int spr_pat_base = ((int)(v->reg[6] & 0x04) << 11) & 0x2000;
        int spr_h = (v->reg[1] & 0x02) ? 16 : 8;
        int spr_zoom = (v->reg[1] & 0x01) ? 1 : 0;
        int spr_shift = (v->reg[0] & 0x08) ? 8 : 0;
        int eff_h = spr_zoom ? (spr_h * 2) : spr_h;
        int eff_w = spr_zoom ? 16 : 8;
        int count = 0;
        int s;

        for (s = 0; s < 64; s++)
        {
            int y = (int)vr[sat_base + s];
            int sy, sx, tile, row, taddr, px;
            if (y == 0xD0) break;
            if (y > 0xF0) y -= 256;
            sy = line - (y + 1);
            if (sy < 0 || sy >= eff_h) continue;

            if (count >= 8)
            {
                v->status |= 0x40; /* SOVR */
                break;
            }
            count++;

            sx = (int)vr[sat_base + 128 + (s << 1)] - spr_shift;
            tile = (int)vr[sat_base + 128 + (s << 1) + 1];
            if (spr_h == 16) tile &= 0xFE;
            row = spr_zoom ? (sy >> 1) : sy;
            taddr = (spr_pat_base + (tile << 5) + (row << 2)) & 0x3FFC;

            for (px = 0; px < eff_w; px++)
            {
                int dx = sx + px;
                int shift, c;
                if (dx < 0 || dx >= 256) continue;
                shift = 7 - (spr_zoom ? (px >> 1) : px);
                c = ((vr[taddr + 0] >> shift) & 1)
                  | (((vr[taddr + 1] >> shift) & 1) << 1)
                  | (((vr[taddr + 2] >> shift) & 1) << 2)
                  | (((vr[taddr + 3] >> shift) & 1) << 3);
                if (c == 0) continue;
                if (spr_drawn[dx])
                {
                    v->status |= 0x20; /* SCOL */
                    continue;
                }
                spr_drawn[dx] = 1;
                if (!bg_prio[dx])
                {
                    col_buf[dx] = (uint8_t)(16 | c);
                }
            }
        }
    }

    /* 3. Output RGB565 and y1 transparency mask (exact 315_5124.cpp blit_scanline) */
    x = 0;
    if (v->reg[0] & 0x20)
    {
        uint16_t bgc = v->cram_rgb565[16 + (v->reg[7] & 0x0F)];
        uint8_t bg_y1 = (v->reg[7] & 0x0F) ? 1 : 0;
        for (; x < 8; x++)
        {
            rgb_out[x] = bgc;
            y1_out[x] = bg_y1;
        }
    }
    for (; x < 256; x++)
    {
        uint8_t ci = col_buf[x];
        rgb_out[x] = v->cram_rgb565[ci & 0x1F];
        y1_out[x] = (ci & 0x0F) ? 1 : 0;
    }
}

/* ==================== Lifecycle & Frame Loop ==================== */
void storm_syse_init(void)
{
    memset(syse_zero_page, 0, sizeof(syse_zero_page));
    syse_is_hangonjr = syse_str_icontains(storm_arcade_game_hint, "hangon");
    syse_is_tetrisse = syse_str_icontains(storm_arcade_game_hint, "tetris");
    syse_is_encrypted_5177 = 0;
    storm_syse_dec_op = NULL;

    /* Detect Sega 315-5177 opcode encryption (Astro Flash: epr-7723.ic7) */
    if (cart.rom && cart.romsize >= 0x8000u &&
        syse_str_icontains(storm_arcade_game_hint, "astrofl"))
    {
        syse_decrypt_315_5177(cart.rom);
        syse_is_encrypted_5177 = 1;
        storm_syse_dec_op = syse_dec_opcodes;
    }

    z80_readmem   = syse_mem_r;
    z80_writemem  = syse_mem_w;
    z80_readport  = syse_port_r;
    z80_writeport = syse_port_w;

    storm_syse_reset();
}

void storm_syse_reset(void)
{
    int i;
    memset(syse_vdp, 0, sizeof(syse_vdp));
    memset(work_ram, 0, 0x4000);
    for (i = 0; i < 2; i++)
    {
        syse_vdp[i].h_counter = 0xFF;
    }
    syse_vcount = 0;
    syse_ppi_ctrl = 0x9B;
    syse_ppi_port_b = 0;
    syse_ppi_port_c = 0;
    syse_adc_prev_wr = 1;
    syse_adc_intr = 1;
    syse_adc_result = 0x80;

    /* Re-apply handlers in case sms_cart_reset touched them */
    z80_readmem   = syse_mem_r;
    z80_writemem  = syse_mem_w;
    z80_readport  = syse_port_r;
    z80_writeport = syse_port_w;
    storm_syse_dec_op = syse_is_encrypted_5177 ? syse_dec_opcodes : NULL;
    Z80.cycles = 0;

    syse_bank_write(0x00);
}

void storm_syse_frame(int do_skip)
{
    /* System E runs Z80B @ 5.3693MHz (342 Z80 cycles/line = 5130 M-cycles/line)
     * while GenPlusGX audio_update() expects mcycles_vdp = 262 * 3420 per NTSC frame. */
    const int total_lines = 262;
    const unsigned int z80_line_cycles = 5130;
    unsigned int z80_target = 0;
    int line;

    /* Ensure clean 256x192 viewport */
    if (bitmap.viewport.w != 256 || bitmap.viewport.h != 192 ||
        bitmap.viewport.x != 0 || bitmap.viewport.y != 0)
    {
        bitmap.viewport.w = 256;
        bitmap.viewport.h = 192;
        bitmap.viewport.ow = 256;
        bitmap.viewport.oh = 192;
        bitmap.viewport.x = 0;
        bitmap.viewport.y = 0;
        bitmap.viewport.changed |= 1;
    }

    mcycles_vdp = 0;
    syse_vdp[0].vscroll_latch = syse_vdp[0].reg[9];
    syse_vdp[1].vscroll_latch = syse_vdp[1].reg[9];
    syse_vdp[0].h_counter = syse_vdp[0].reg[10];
    syse_vdp[1].h_counter = syse_vdp[1].reg[10];

    for (line = 0; line < total_lines; line++)
    {
        /* NTSC 315-5124 V-counter: 0x00..0xDA, then jumps back to 0xD5..0xFF */
        syse_vcount = (uint8_t)((line <= 218) ? line : (line - 6));

        if (line < 192)
        {
            if (!do_skip)
            {
                uint16_t rgb1[256], rgb2[256];
                uint8_t y1_1[256], y1_2[256];
                uint16_t *dst = (uint16_t *)&bitmap.data[line * bitmap.pitch];
                int x;
                syse_render_vdp_line(&syse_vdp[0], line, rgb1, y1_1);
                syse_render_vdp_line(&syse_vdp[1], line, rgb2, y1_2);
                for (x = 0; x < 256; x++)
                {
                    dst[x] = y1_2[x] ? rgb2[x] : rgb1[x];
                }
            }

            /* H-Int counter on VDP2 */
            if (syse_vdp[1].h_counter == 0)
            {
                syse_vdp[1].h_counter = syse_vdp[1].reg[10];
                syse_vdp[1].hint_pending = 1;
                syse_vdp_update_irq();
            }
            else
            {
                syse_vdp[1].h_counter--;
            }
        }
        else if (line == 192)
        {
            /* VBlank start: assert VINT status on both VDPs; VDP2 drives Z80 IRQ */
            syse_vdp[0].status |= 0x80;
            syse_vdp[1].status |= 0x80;
            syse_vdp[1].vint_pending = 1;
            syse_vdp_update_irq();
        }
        else
        {
            syse_vdp[1].h_counter = syse_vdp[1].reg[10];
        }

        z80_target += z80_line_cycles;
        z80_run(z80_target);
        mcycles_vdp += MCYCLES_PER_LINE;
    }

    if (Z80.cycles >= z80_target)
        Z80.cycles -= z80_target;
    else
        Z80.cycles = 0;
}
