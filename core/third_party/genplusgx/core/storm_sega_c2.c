/*
 * Sega System C / System C2 arcade hardware driver for GenPlusGX inside STORM MEGA.
 * Hardware reference: MAME segac2.cpp & 315_5296.cpp.
 *
 * 68K Memory Map ($800000-$9FFFFF, mirrored with 0x13xxxx):
 *   $800000-$800001 : Protection chip (EPM5032 / 317-xxxx) + sp_palbase / bg_palbase
 *   $800200-$800201 : System control (bit0=!display_en, bit1=prot_reset, bit2=!alt_palette)
 *   $840000-$84001F : Sega 315-5296 I/O chip (Ports A-H, 'SEGA' ID, CNT, DDR)
 *   $840100-$840107 : YM3438 FM synthesizer (IRQ wired to 68K Level 2)
 *   $880000-$880001 : uPD7759 ADPCM trigger (System C2)
 *   $880100-$880101 : Counter / timer I/O
 *   $8C0000-$8C0FFF : 2KB x 4-bank external 15-bit Palette RAM (xBGRBBBBGGGGRRRR)
 */

#include "shared.h"
#include "storm_arcade.h"
#include <ctype.h>
#include <string.h>

#define C2_BIT(x, n) (((x) >> (n)) & 1)

typedef int (*c2_prot_fn_t)(int in);

static int prot_func_dummy(int in)
{
    (void)in;
    return 0;
}

/* 317-0149: Columns */
static int prot_func_columns(int in)
{
    int b0 = C2_BIT( in,2) ^ ((C2_BIT(~in,0) & C2_BIT( in,7)) | (C2_BIT( in,4) & C2_BIT( in,6)));
    int b1 = C2_BIT(~in,0) ^ ( C2_BIT( in,2) | (C2_BIT( in,5) & C2_BIT(~in,6) & C2_BIT( in,7)));
    int b2 = C2_BIT( in,3) ^ ((C2_BIT( in,0) & C2_BIT( in,1)) | (C2_BIT( in,4) & C2_BIT( in,6)));
    int b3 = C2_BIT( in,1) ^ ((C2_BIT( in,0) & C2_BIT( in,1)) | (C2_BIT( in,4) & C2_BIT( in,5)) | (C2_BIT(~in,6) & C2_BIT( in,7)));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0160: Columns II */
static int prot_func_columns2(int in)
{
    int b0 =  C2_BIT( in,2) ^ (C2_BIT( in,1) | (C2_BIT( in,4) & C2_BIT( in,5)));
    int b1 = (C2_BIT( in,0) & C2_BIT( in,3) & C2_BIT( in,4)) ^ (C2_BIT( in,6) | (C2_BIT( in,5) & C2_BIT( in,7)));
    int b2 = (C2_BIT( in,3) & C2_BIT(~in,2) & C2_BIT( in,4)) ^ (C2_BIT( in,5) | (C2_BIT( in,0) & C2_BIT( in,1)) | (C2_BIT( in,4) & C2_BIT( in,6)));
    int b3 = (C2_BIT( in,1) & C2_BIT( in,0) & C2_BIT( in,2)) ^ ((C2_BIT( in,4) & C2_BIT(~in,6)) | (C2_BIT( in,6) & C2_BIT( in,7)));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0172: Thunder Force AC */
static int prot_func_tfrceac(int in)
{
    int b0 = C2_BIT(~in,2) ^ ((C2_BIT( in,0) & C2_BIT(~in,7)) | (C2_BIT( in,3) & C2_BIT( in,4)));
    int b1 = (C2_BIT( in,4) & C2_BIT(~in,5) & C2_BIT( in,7)) ^ ((C2_BIT(~in,0) | C2_BIT(~in,3)) & (C2_BIT(~in,6) | C2_BIT(~in,7)));
    int b2 = C2_BIT( in,2) ^ ((C2_BIT( in,4) & C2_BIT(~in,5) & C2_BIT( in,7)) | (C2_BIT(~in,1) & C2_BIT( in,6)));
    int b3 = C2_BIT( in,0) ^ ((C2_BIT( in,1) & C2_BIT( in,4) & C2_BIT( in,6)) | (C2_BIT( in,1) & C2_BIT( in,4) & C2_BIT( in,7)));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0173: Borench */
static int prot_func_borench(int in)
{
    int b0 = (C2_BIT( in,1) & C2_BIT( in,2) & C2_BIT( in,3) & C2_BIT( in,7))   ^ (C2_BIT( in,5) | (C2_BIT(~in,0) & C2_BIT(~in,4)));
    int b1 = (C2_BIT(~in,2) & C2_BIT( in,3) & C2_BIT( in,5))                   ^ (C2_BIT( in,1) | (C2_BIT( in,0) & C2_BIT(~in,4)));
    int b2 = (C2_BIT( in,1) & C2_BIT(~in,4) & C2_BIT(~in,6))                   ^ (C2_BIT( in,2) | C2_BIT( in,3) | (C2_BIT( in,5) & C2_BIT( in,7)));
    int b3 = (C2_BIT(~in,0) & C2_BIT( in,5) & (C2_BIT( in,6) | C2_BIT( in,7))) ^ (C2_BIT( in,1) | (C2_BIT( in,3) & C2_BIT( in,4)));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0178: Ribbit! */
static int prot_func_ribbit(int in)
{
    int b0 = (C2_BIT( in,0) & C2_BIT( in,4)) ^ ((C2_BIT( in,1) & C2_BIT( in,2)) | C2_BIT( in,3) | C2_BIT(~in,5));
    int b1 = (C2_BIT( in,1) & C2_BIT( in,5)) ^ ((C2_BIT( in,2) & C2_BIT( in,3)) | C2_BIT( in,0) | C2_BIT(~in,6));
    int b2 = (C2_BIT( in,2) & C2_BIT( in,7)) ^ ((C2_BIT( in,3) & C2_BIT( in,0)) | C2_BIT(~in,1) | C2_BIT( in,7));
    int b3 = (C2_BIT( in,3) & C2_BIT( in,6)) ^ ((C2_BIT( in,0) & C2_BIT( in,1)) | C2_BIT(~in,2) | C2_BIT( in,4));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0193: Twin Squash */
static int prot_func_twinsqua(int in)
{
    int b0 = (C2_BIT( in,2) & C2_BIT(~in,5)) ^ (C2_BIT( in,3) | C2_BIT(~in,4));
    int b1 = (C2_BIT( in,0) & C2_BIT(~in,2) & C2_BIT( in,4)) ^ (C2_BIT(~in,0) | C2_BIT(~in,4) | C2_BIT(~in,6));
    int b2 = (C2_BIT( in,3) & C2_BIT(~in,5)) ^ (C2_BIT( in,4) & C2_BIT( in,7));
    int b3 =  C2_BIT( in,1) ^ ((C2_BIT(~in,3) & C2_BIT(~in,6)) | (C2_BIT( in,4) & C2_BIT(~in,6)) | (C2_BIT(~in,1) & C2_BIT( in,3) & C2_BIT(~in,4)));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0203: Puyo Puyo */
static int prot_func_puyo(int in)
{
    int b0 = (C2_BIT(~in,3) & C2_BIT( in,7)) ^ ((C2_BIT(~in,0) & C2_BIT(~in,1)) | (C2_BIT(~in,1) & C2_BIT(~in,4)));
    int b1 = (C2_BIT( in,3) & C2_BIT( in,5)) ^ (C2_BIT(~in,2) | C2_BIT( in,4) | C2_BIT( in,6));
    int b2 = (C2_BIT(~in,2) & C2_BIT(~in,5)) ^ (C2_BIT( in,1) | C2_BIT(~in,3) | C2_BIT(~in,6));
    int b3 =  C2_BIT( in,1)                 ^ ((C2_BIT( in,0) & C2_BIT( in,3) & C2_BIT( in,7)) | C2_BIT( in,4));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0211: Tant-R */
static int prot_func_tantr(int in)
{
    int b0 = (C2_BIT( in,0) & C2_BIT( in,4)) ^ ( C2_BIT( in,5) | C2_BIT(~in,6) | (C2_BIT(~in,3) & C2_BIT( in,7)));
    int b1 = (C2_BIT( in,2) & C2_BIT( in,6)) ^ ((C2_BIT( in,1) & C2_BIT( in,5)) | (C2_BIT( in,3) & C2_BIT( in,4)));
    int b2 = (C2_BIT(~in,0) & C2_BIT( in,2)) ^ ( C2_BIT( in,4) | C2_BIT( in,7) | (C2_BIT( in,1) & C2_BIT(~in,5)));
    int b3 = (C2_BIT(~in,2) & C2_BIT( in,7)) ^ ( C2_BIT(~in,0) | C2_BIT( in,1) | (C2_BIT( in,3) & C2_BIT( in,6)));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* Tant-R (Korea) */
static int prot_func_tantrkor(int in)
{
    int b0 = (C2_BIT(~in,1) & C2_BIT(~in,7)) ^ (C2_BIT(~in,2) & C2_BIT(~in,4));
    int b1 = (C2_BIT( in,2) & C2_BIT( in,6)) ^ (C2_BIT( in,0) & C2_BIT( in,1));
    int b2 = (C2_BIT(~in,3) & C2_BIT(~in,6)) ^ (C2_BIT( in,1) | C2_BIT(~in,4));
    int b3 = (C2_BIT(~in,0) & C2_BIT(~in,2)) ^ (C2_BIT( in,5) & C2_BIT(~in,6));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0218: Poto Poto */
static int prot_func_potopoto(int in)
{
    int b0 = (C2_BIT(~in,2) & C2_BIT(~in,4)) ^ (C2_BIT(~in,1) & C2_BIT( in,3));
    int b1 = (C2_BIT( in,0) & C2_BIT( in,5)) ^ (C2_BIT( in,2) | C2_BIT(~in,7));
    int b2 = (C2_BIT( in,0) & C2_BIT( in,6)) ^ (C2_BIT(~in,1) & C2_BIT( in,7));
    int b3 = (C2_BIT( in,0) & C2_BIT(~in,7)) ^ (C2_BIT(~in,1) & C2_BIT(~in,6));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0219: Stack Columns (Japan) */
static int prot_func_stkclmnj(int in)
{
    int b0 = (C2_BIT( in,1) & C2_BIT( in,4)) ^ (C2_BIT( in,5) & C2_BIT( in,2));
    int b1 = (C2_BIT(~in,2) & C2_BIT( in,6)) ^ (C2_BIT(~in,5) & C2_BIT( in,7));
    int b2 = (C2_BIT(~in,3) & C2_BIT( in,6)) ^ (C2_BIT(~in,5) & C2_BIT(~in,1));
    int b3 = (C2_BIT(~in,3) & C2_BIT( in,5)) ^ (C2_BIT(~in,6) | C2_BIT(~in,7));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0223: Stack Columns (World) */
static int prot_func_stkclmns(int in)
{
    int b0 = (C2_BIT( in,2) & C2_BIT( in,4)) ^ (C2_BIT( in,1) | C2_BIT(~in,3));
    int b1 = (C2_BIT( in,0) & C2_BIT( in,5)) ^ (C2_BIT( in,2) & C2_BIT( in,7));
    int b2 = (C2_BIT( in,0) & C2_BIT(~in,6)) ^ (C2_BIT( in,1) & C2_BIT(~in,7));
    int b3 = (C2_BIT( in,0) & C2_BIT(~in,7)) ^ (C2_BIT(~in,1) & C2_BIT( in,6));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0224: Ichidant-R (Japan) */
static int prot_func_ichirj(int in)
{
    int b0 = (C2_BIT( in,2) & C2_BIT( in,4)) ^ (C2_BIT(~in,5) & C2_BIT(~in,2));
    int b1 = (C2_BIT( in,2) & C2_BIT(~in,6)) ^ (C2_BIT( in,5) & C2_BIT( in,7));
    int b2 = (C2_BIT(~in,3) & C2_BIT( in,6)) ^ (C2_BIT(~in,5) & C2_BIT(~in,1));
    int b3 = (C2_BIT(~in,1) & C2_BIT( in,5)) ^ (C2_BIT(~in,5) & C2_BIT( in,7));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* Ichidant-R (World) */
static int prot_func_ichir(int in)
{
    int b0 = (C2_BIT(~in,2) & C2_BIT( in,4)) ^ (C2_BIT( in,5) & C2_BIT(~in,2));
    int b1 = (C2_BIT( in,1) & C2_BIT( in,6)) ^ (C2_BIT( in,5) | C2_BIT( in,7));
    int b2 = (C2_BIT(~in,3) & C2_BIT( in,6)) ^ (C2_BIT(~in,5) & C2_BIT(~in,3));
    int b3 = (C2_BIT( in,0) & C2_BIT(~in,5)) ^ (C2_BIT( in,5) & C2_BIT( in,7));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* Ichidant-R (Korea) */
static int prot_func_ichirk(int in)
{
    int b0 = (C2_BIT(~in,2) & C2_BIT( in,4)) ^ (C2_BIT( in,5) & C2_BIT(~in,1));
    int b1 = (C2_BIT( in,0) & C2_BIT( in,6)) ^ (C2_BIT( in,5) & C2_BIT( in,4));
    int b2 = (C2_BIT(~in,1) & C2_BIT(~in,6)) ^ (C2_BIT(~in,5) & C2_BIT( in,3));
    int b3 = (C2_BIT( in,1) & C2_BIT( in,5)) ^ (C2_BIT( in,6) & C2_BIT( in,7));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* 317-0228: Puyo Puyo 2 */
static int prot_func_puyopuy2(int in)
{
    int b0 = (C2_BIT(~in,0) & C2_BIT(~in,7)) ^ (C2_BIT( in,1) | C2_BIT(~in,4) | C2_BIT(~in,6));
    int b1 = (C2_BIT( in,0) & C2_BIT(~in,6)) ^ (C2_BIT( in,3) & C2_BIT( in,5));
    int b2 = (C2_BIT(~in,4) & C2_BIT(~in,7)) ^ (C2_BIT( in,0) | C2_BIT(~in,6));
    int b3 = (C2_BIT(~in,1) & C2_BIT( in,4)) ^ (C2_BIT( in,2) & C2_BIT(~in,3));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* Zunzunkyou no Yabou */
static int prot_func_zunkyou(int in)
{
    int b0 = (C2_BIT(~in,1) & C2_BIT( in,6)) ^ (C2_BIT(~in,5) & C2_BIT( in,7));
    int b1 = (C2_BIT( in,0) & C2_BIT(~in,5)) ^ (C2_BIT(~in,3) | C2_BIT( in,4));
    int b2 = (C2_BIT( in,2) & C2_BIT(~in,3)) ^ (C2_BIT( in,4) & C2_BIT(~in,5));
    int b3 = (C2_BIT( in,0) & C2_BIT(~in,4)) ^ (C2_BIT(~in,2) & C2_BIT(~in,6));
    return (b3 << 3) | (b2 << 2) | (b1 << 1) | b0;
}

/* ==================== System C / C2 Hardware State ==================== */
static c2_prot_fn_t c2_prot_fn = prot_func_dummy;
static uint8_t  c2_prot_write_buf = 0;
static uint8_t  c2_prot_read_buf = 0;
static uint8_t  c2_enable_display = 1;
static uint8_t  c2_alt_palette_mode = 0;
static uint8_t  c2_palbank = 0;
static uint8_t  c2_bg_palbase = 0;
static uint8_t  c2_sp_palbase = 0;
static int      c2_bg_pal_lookup[4];
static int      c2_sp_pal_lookup[4];

static uint16_t c2_palram[0x800];       /* 2048 15-bit entries (4 banks x 512) */
static uint16_t c2_rgb565[3][0x800];    /* [0]=shadow, [1]=normal, [2]=highlight */

/* 315-5296 I/O chip state */
static uint8_t  c2_io_dir = 0;
static uint8_t  c2_io_cnt = 0;
static uint8_t  c2_io_latch[8];
static uint8_t  c2_upd_rom_bank = 0;
static int      c2_upd_busy_lines = 0;

/* YM3438 Timer IRQ tracking (68K Level 2) */
static uint8_t  c2_ym_addr_latch = 0;
static uint8_t  c2_ym_reg27 = 0;
static int      c2_ym_irq_asserted = 0;

static inline uint16_t c2_pack_rgb565(int r5, int g5, int b5)
{
    int g6 = (g5 << 1) | (g5 >> 4);
    return (uint16_t)(((r5 & 0x1F) << 11) | ((g6 & 0x3F) << 5) | (b5 & 0x1F));
}

static void c2_update_pal_entry(int idx)
{
    uint16_t w = c2_palram[idx];
    int r = ((w << 1) & 0x1E) | ((w >> 12) & 0x01);
    int g = ((w >> 3) & 0x1E) | ((w >> 13) & 0x01);
    int b = ((w >> 7) & 0x1E) | ((w >> 14) & 0x01);

    int sr = r >> 1;
    int sg = g >> 1;
    int sb = b >> 1;

    c2_rgb565[1][idx] = c2_pack_rgb565(r, g, b);
    c2_rgb565[0][idx] = c2_pack_rgb565(sr, sg, sb);
    c2_rgb565[2][idx] = c2_pack_rgb565(sr | 0x10, sg | 0x10, sb | 0x10);
}

static void c2_recompute_palette_tables(void)
{
    int i;
    for (i = 0; i < 4; i++)
    {
        int bgpal = 0x000 + c2_bg_palbase * 0x40 + i * 0x10;
        int sppal = 0x100 + c2_sp_palbase * 0x40 + i * 0x10;
        if (!c2_alt_palette_mode)
        {
            c2_bg_pal_lookup[i] = 0x200 * c2_palbank + bgpal;
            c2_sp_pal_lookup[i] = 0x200 * c2_palbank + sppal;
        }
        else
        {
            c2_bg_pal_lookup[i] = 0x200 * c2_palbank
                + ((bgpal << 1) & 0x180)
                + ((~bgpal >> 2) & 0x40)
                + (bgpal & 0x30);
            c2_sp_pal_lookup[i] = 0x200 * c2_palbank
                + ((~sppal << 2) & 0x100)
                + ((sppal << 2) & 0x80)
                + ((~sppal >> 2) & 0x40)
                + ((sppal >> 2) & 0x20)
                + (sppal & 0x10);
        }
    }
}

static int c2_str_icontains(const char *hay, const char *needle)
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

static void c2_select_prot_func(void)
{
    const char *h = storm_arcade_game_hint;
    if (c2_str_icontains(h, "bloxeed"))       c2_prot_fn = prot_func_dummy;
    else if (c2_str_icontains(h, "columns2")) c2_prot_fn = prot_func_columns2;
    else if (c2_str_icontains(h, "columns"))  c2_prot_fn = prot_func_columns;
    else if (c2_str_icontains(h, "tantrkor")) c2_prot_fn = prot_func_tantrkor;
    else if (c2_str_icontains(h, "tantr"))    c2_prot_fn = prot_func_tantr;
    else if (c2_str_icontains(h, "puyopuy2")) c2_prot_fn = prot_func_puyopuy2;
    else if (c2_str_icontains(h, "puyo"))     c2_prot_fn = prot_func_puyo;
    else if (c2_str_icontains(h, "tfrceac"))  c2_prot_fn = prot_func_tfrceac;
    else if (c2_str_icontains(h, "borench"))  c2_prot_fn = prot_func_borench;
    else if (c2_str_icontains(h, "ribbit"))   c2_prot_fn = prot_func_ribbit;
    else if (c2_str_icontains(h, "twinsqua")) c2_prot_fn = prot_func_twinsqua;
    else if (c2_str_icontains(h, "potopoto")) c2_prot_fn = prot_func_potopoto;
    else if (c2_str_icontains(h, "stkclmnj")) c2_prot_fn = prot_func_stkclmnj;
    else if (c2_str_icontains(h, "stkclmns")) c2_prot_fn = prot_func_stkclmns;
    else if (c2_str_icontains(h, "ichirj"))   c2_prot_fn = prot_func_ichirj;
    else if (c2_str_icontains(h, "ichirk"))   c2_prot_fn = prot_func_ichirk;
    else if (c2_str_icontains(h, "ichir"))    c2_prot_fn = prot_func_ichir;
    else if (c2_str_icontains(h, "zunkyou"))  c2_prot_fn = prot_func_zunkyou;
    else                                      c2_prot_fn = prot_func_dummy;
}

void storm_c2_init(void)
{
    c2_select_prot_func();
    storm_c2_reset();
}

void storm_c2_reset(void)
{
    c2_select_prot_func();
    c2_prot_write_buf = 0;
    c2_prot_read_buf = 0;
    c2_enable_display = 1;
    c2_alt_palette_mode = 0;
    c2_palbank = 0;
    c2_bg_palbase = 0;
    c2_sp_palbase = 0;
    c2_io_dir = 0;
    c2_io_cnt = 0;
    memset(c2_io_latch, 0, sizeof(c2_io_latch));
    c2_upd_rom_bank = 0;
    c2_upd_busy_lines = 0;
    c2_ym_addr_latch = 0;
    c2_ym_reg27 = 0;
    c2_ym_irq_asserted = 0;
    memset(c2_palram, 0, sizeof(c2_palram));
    memset(c2_rgb565, 0, sizeof(c2_rgb565));
    c2_recompute_palette_tables();
}

static uint8_t c2_pack_player_port(uint32_t keys)
{
    uint8_t v = 0xFF;
    if (keys & STORM_ARC_KEY_A)     v &= (uint8_t)~0x01;
    if (keys & STORM_ARC_KEY_B)     v &= (uint8_t)~0x02;
    if (keys & STORM_ARC_KEY_C)     v &= (uint8_t)~0x04;
    if (keys & STORM_ARC_KEY_DOWN)  v &= (uint8_t)~0x10;
    if (keys & STORM_ARC_KEY_UP)    v &= (uint8_t)~0x20;
    if (keys & STORM_ARC_KEY_RIGHT) v &= (uint8_t)~0x40;
    if (keys & STORM_ARC_KEY_LEFT)  v &= (uint8_t)~0x80;
    return v;
}

static uint8_t c2_pack_service_port(void)
{
    uint8_t v = 0xFF;
    if ((storm_arcade_p1_keys & (STORM_ARC_KEY_COIN | STORM_ARC_KEY_SELECT))) v &= (uint8_t)~0x01; /* COIN1 */
    if ((storm_arcade_p2_keys & (STORM_ARC_KEY_COIN | STORM_ARC_KEY_SELECT))) v &= (uint8_t)~0x02; /* COIN2 */
    if (storm_arcade_p1_keys & STORM_ARC_KEY_START) v &= (uint8_t)~0x10; /* START1 */
    if (storm_arcade_p2_keys & STORM_ARC_KEY_START) v &= (uint8_t)~0x20; /* START2 */
    return v;
}

static uint8_t c2_io_read_reg(unsigned int reg)
{
    reg &= 0x3F;
    switch (reg)
    {
        case 0x00:
            if (c2_io_dir & 0x01) return c2_io_latch[0];
            return c2_pack_player_port(storm_arcade_p1_keys);
        case 0x01:
            if (c2_io_dir & 0x02) return c2_io_latch[1];
            return c2_pack_player_port(storm_arcade_p2_keys);
        case 0x02:
            if (c2_io_dir & 0x04) return c2_io_latch[2];
            /* D6 = uPD7759 /BUSY (1 = ready/idle, 0 = busy) */
            return (uint8_t)(0xBFu | (c2_upd_busy_lines > 0 ? 0x00u : 0x40u));
        case 0x03:
            if (c2_io_dir & 0x08) return c2_io_latch[3];
            return 0xFF;
        case 0x04:
            if (c2_io_dir & 0x10) return c2_io_latch[4];
            return c2_pack_service_port();
        case 0x05: /* SW1 Coinage DIP (1C/1C active-low = 0xFF) */
            if (c2_io_dir & 0x20) return c2_io_latch[5];
            return 0xFF;
        case 0x06: /* SW2 Game Options DIP (normal defaults active-low = 0xFF) */
            if (c2_io_dir & 0x40) return c2_io_latch[6];
            return 0xFF;
        case 0x07:
            if (c2_io_dir & 0x80) return c2_io_latch[7];
            return 0xFF;
        case 0x08: return 'S';
        case 0x09: return 'E';
        case 0x0A: return 'G';
        case 0x0B: return 'A';
        case 0x0C:
        case 0x0E: return c2_io_cnt;
        case 0x0D:
        case 0x0F: return c2_io_dir;
        default:   return 0xFF;
    }
}

static void c2_apply_porth(uint8_t data)
{
    uint8_t newbank = data & 0x03;
    if (newbank != c2_palbank)
    {
        c2_palbank = newbank;
        c2_recompute_palette_tables();
    }
    c2_upd_rom_bank = (data >> 2) & 0x03;
}

static void c2_io_write_reg(unsigned int reg, uint8_t data)
{
    reg &= 0x3F;
    switch (reg)
    {
        case 0x00: case 0x01: case 0x02: case 0x03:
        case 0x04: case 0x05: case 0x06: case 0x07:
            c2_io_latch[reg] = data;
            if (reg == 0x07 && (c2_io_dir & 0x80))
            {
                c2_apply_porth(data);
            }
            break;
        case 0x0E:
            c2_io_cnt = data;
            if (!(data & 0x02))
            {
                /* CNT1 = uPD7759 /RESET */
                c2_upd_busy_lines = 0;
            }
            break;
        case 0x0F:
        {
            uint8_t diff = c2_io_dir ^ data;
            c2_io_dir = data;
            if (diff & 0x80)
            {
                c2_apply_porth((data & 0x80) ? c2_io_latch[7] : 0);
            }
            break;
        }
        default:
            break;
    }
}

static uint8_t c2_prot_r(void)
{
    return (uint8_t)(c2_prot_read_buf | 0xF0);
}

static void c2_prot_w(uint8_t data)
{
    uint8_t new_sp = (data >> 2) & 3;
    uint8_t new_bg = data & 3;
    int table_index = ((int)c2_prot_write_buf << 4) | (int)c2_prot_read_buf;
    c2_prot_write_buf = data & 0x0F;
    c2_prot_read_buf = (uint8_t)(c2_prot_fn(table_index) & 0x0F);
    if (new_sp != c2_sp_palbase || new_bg != c2_bg_palbase)
    {
        c2_sp_palbase = new_sp;
        c2_bg_palbase = new_bg;
        c2_recompute_palette_tables();
    }
}

static void c2_control_w(uint8_t data)
{
    data &= 0x0F;
    c2_enable_display = (~data) & 1;
    if (!(data & 2))
    {
        c2_prot_write_buf = 0;
        c2_prot_read_buf = 0;
    }
    c2_alt_palette_mode = ((~data) & 4) >> 2;
    c2_recompute_palette_tables();
}

static unsigned int c2_pal_offset(unsigned int address)
{
    unsigned int off = (address >> 1) & 0x1FFu;
    if (c2_alt_palette_mode)
    {
        off = ((off << 1) & 0x100u)
            | ((off << 2) & 0x080u)
            | ((~off >> 2) & 0x040u)
            | ((off >> 1) & 0x020u)
            | (off & 0x01Fu);
    }
    return off + (unsigned int)c2_palbank * 0x200u;
}

static void c2_ym_write(unsigned int reg, uint8_t data)
{
    reg &= 3u;
    if (reg == 0)
    {
        c2_ym_addr_latch = data;
    }
    else if (reg == 1 && c2_ym_addr_latch == 0x27)
    {
        c2_ym_reg27 = data;
        if (data & 0x30)
        {
            c2_ym_irq_asserted = 0;
        }
    }
    fm_write(m68k.cycles, reg, data);
}

unsigned int storm_c2_read_byte(unsigned int address)
{
    unsigned int region = (address >> 18) & 3u;
    switch (region)
    {
        case 0: /* $800000: prot_r (low byte) */
            if (!(address & 0x0200u))
                return (address & 1u) ? c2_prot_r() : 0xFFu;
            return 0xFFu;

        case 1: /* $840000: 315-5296 I/O | $840100: YM3438 */
            if (!(address & 1u)) return 0xFFu;
            if (!(address & 0x0100u))
                return c2_io_read_reg((address >> 1) & 0x3Fu);
            return fm_read(m68k.cycles, (address >> 1) & 3u) & 0xFFu;

        case 2: /* $880000: uPD7759 / counter_timer (write-only) */
            return 0xFFu;

        case 3: /* $8C0000: 15-bit Palette RAM */
        {
            unsigned int idx = c2_pal_offset(address);
            uint16_t w = c2_palram[idx];
            return (address & 1u) ? (w & 0xFFu) : ((w >> 8) & 0xFFu);
        }
    }
    return 0xFFu;
}

unsigned int storm_c2_read_word(unsigned int address)
{
    unsigned int region = (address >> 18) & 3u;
    if (region == 3)
    {
        return c2_palram[c2_pal_offset(address)];
    }
    return 0xFF00u | (storm_c2_read_byte(address | 1u) & 0xFFu);
}

void storm_c2_write_byte(unsigned int address, unsigned int data)
{
    unsigned int region = (address >> 18) & 3u;
    switch (region)
    {
        case 0: /* $800000: prot_w | $800200: control_w */
            if (!(address & 1u)) return;
            if (!(address & 0x0200u))
                c2_prot_w((uint8_t)data);
            else
                c2_control_w((uint8_t)data);
            return;

        case 1: /* $840000: 315-5296 I/O | $840100: YM3438 */
            if (!(address & 1u)) return;
            if (!(address & 0x0100u))
                c2_io_write_reg((address >> 1) & 0x3Fu, (uint8_t)data);
            else
                c2_ym_write((address >> 1) & 3u, (uint8_t)data);
            return;

        case 2: /* $880000: uPD7759 | $880100: counter_timer */
            if (!(address & 1u)) return;
            if (!(address & 0x0100u))
            {
                /* Brief busy window so games polling Port C D6 see playback start & complete */
                c2_upd_busy_lines = 12;
            }
            return;

        case 3: /* $8C0000: Palette RAM byte write */
        {
            unsigned int idx = c2_pal_offset(address);
            if (address & 1u)
                c2_palram[idx] = (uint16_t)((c2_palram[idx] & 0xFF00u) | (data & 0xFFu));
            else
                c2_palram[idx] = (uint16_t)((c2_palram[idx] & 0x00FFu) | ((data & 0xFFu) << 8));
            c2_update_pal_entry((int)idx);
            return;
        }
    }
}

void storm_c2_write_word(unsigned int address, unsigned int data)
{
    unsigned int region = (address >> 18) & 3u;
    if (region == 3)
    {
        unsigned int idx = c2_pal_offset(address);
        c2_palram[idx] = (uint16_t)data;
        c2_update_pal_entry((int)idx);
        return;
    }
    storm_c2_write_byte(address | 1u, data & 0xFFu);
}

int storm_c2_display_enabled(void)
{
    return c2_enable_display ? 1 : 0;
}

uint16_t storm_c2_lookup_pixel(int is_sprite, int color6, int shade)
{
    int pal_idx = (color6 >> 4) & 3;
    int col_idx = color6 & 0x0F;
    int base = is_sprite ? c2_sp_pal_lookup[pal_idx] : c2_bg_pal_lookup[pal_idx];
    int entry = (base + col_idx) & 0x7FF;
    if (shade < 0) shade = 0;
    if (shade > 2) shade = 2;
    return c2_rgb565[shade][entry];
}

void storm_c2_line_tick(int line)
{
    (void)line;
    if (c2_upd_busy_lines > 0)
    {
        c2_upd_busy_lines--;
    }
    /* Check YM3438 Timer A / Timer B overflow flags for 68K Level 2 IRQ (used by Bloxeed etc.) */
    if (c2_ym_reg27 & 0x0C)
    {
        unsigned int st = fm_read(mcycles_vdp, 0);
        int timer_irq = (((st & 1u) && (c2_ym_reg27 & 0x04)) ||
                         ((st & 2u) && (c2_ym_reg27 & 0x08))) ? 1 : 0;
        if (timer_irq && !c2_ym_irq_asserted)
        {
            c2_ym_irq_asserted = 1;
            m68k_update_irq(2);
        }
        else if (!timer_irq)
        {
            c2_ym_irq_asserted = 0;
        }
    }
    else
    {
        c2_ym_irq_asserted = 0;
    }
}

void storm_c2_vblank_tick(void)
{
    /* VBlank housekeeping hook (currently handled per-scanline in storm_c2_line_tick) */
}

int storm_c2_irq2_active(void)
{
    return c2_ym_irq_asserted;
}

void storm_c2_irq2_ack(void)
{
    c2_ym_irq_asserted = 0;
}
