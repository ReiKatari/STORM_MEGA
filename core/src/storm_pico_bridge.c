#include "storm_pico_bridge.h"
#include "storm_mega_core.h"
#include <pico/pico_int.h>

extern void storm_pico_sms_set_kbd_key(int pevb_key, int pressed);
extern void storm_pico_sms_clear_kbd(void);
extern int pico_drc_exec_blocked;
#ifdef DRC_SH2
extern void storm_sh2_drc_get_counters(uint64_t *compiled, uint64_t *executed);
#endif

void storm_pico_set_keyboard(uint16_t kbd_state) {
    PicoIn.kbd = kbd_state;
}

void storm_pico_set_keyboard_key(int pevb_key, int pressed) {
    storm_pico_sms_set_kbd_key(pevb_key, pressed);
}

void storm_pico_clear_keyboard(void) {
    storm_pico_sms_clear_kbd();
    PicoIn.kbd = 0;
}

void storm_pico_set_pico_state(int x_320, int y_screen, int max_y, int pen_down, int on_pad, int page) {
    if (x_320 < 0) x_320 = 0;
    if (x_320 > 319) x_320 = 319;
    if (max_y < 191) max_y = 223;
    if (max_y > 239) max_y = 239;
    if (y_screen < 0) y_screen = 0;
    if (y_screen > max_y) y_screen = max_y;
    if (page >= 0 && page <= 7) {
        PicoPicohw.page = page;
    }
    uint16_t flag = pen_down ? 0x0000u : 0x8000u;
    PicoPicohw.pen_pos[0] = (uint16_t)(flag | (0x03c + x_320));
    PicoPicohw.pen_pos[1] = (uint16_t)(flag | ((on_pad ? 0x1fc : 0x2f8) + y_screen));
}

void storm_pico_get_drc_stats(int* out_active, int* out_fallback_interp, uint64_t* out_compiled, uint64_t* out_executed) {
    int blocked = pico_drc_exec_blocked ? 1 : 0;
    int enabled = (PicoIn.opt & POPT_EN_DRC) ? 1 : 0;
    if (out_active) *out_active = (!blocked && enabled) ? 1 : 0;
    if (out_fallback_interp) *out_fallback_interp = blocked;
#ifdef DRC_SH2
    storm_sh2_drc_get_counters(out_compiled, out_executed);
#else
    if (out_compiled) *out_compiled = 0;
    if (out_executed) *out_executed = 0;
#endif
}

int storm_pico_get_pico_page(void) {
    return PicoPicohw.page;
}

int storm_pico_get_ahw(void) {
    return (int)PicoIn.AHW;
}

int storm_pico_get_memory(int region, void** out_ptr, size_t* out_size) {
    if (!out_ptr || !out_size) return -1;
    *out_ptr = NULL;
    *out_size = 0;
    switch (region) {
        case STORM_MEM_CART_ROM:
            *out_ptr = Pico.rom;
            *out_size = Pico.romsize;
            return (*out_ptr && *out_size) ? 0 : -1;
        case STORM_MEM_CART_RAM:
            if ((PicoIn.AHW & PAHW_MCD) && Pico_mcd && !(PicoIn.opt & POPT_EN_MCD_RAMCART)) {
                *out_ptr = Pico_mcd->bram;
                *out_size = sizeof(Pico_mcd->bram);
            } else {
                *out_ptr = Pico.sv.data;
                *out_size = Pico.sv.size;
            }
            return (*out_ptr && *out_size) ? 0 : -1;
        case STORM_MEM_WRAM:
            if (PicoIn.AHW & PAHW_SMS) {
                *out_ptr = PicoMem.zram;
                *out_size = sizeof(PicoMem.zram);
            } else {
                *out_ptr = PicoMem.ram;
                *out_size = sizeof(PicoMem.ram);
            }
            return 0;
        case STORM_MEM_CD_PRG_RAM:
            if ((PicoIn.AHW & PAHW_MCD) && Pico_mcd) {
                *out_ptr = Pico_mcd->prg_ram;
                *out_size = sizeof(Pico_mcd->prg_ram);
                return 0;
            }
            return -1;
        case STORM_MEM_CD_WORD_RAM:
            if ((PicoIn.AHW & PAHW_MCD) && Pico_mcd) {
                *out_ptr = Pico_mcd->word_ram2M;
                *out_size = sizeof(Pico_mcd->word_ram2M);
                return 0;
            }
            return -1;
        case STORM_MEM_32X_SDRAM:
            if ((PicoIn.AHW & PAHW_32X) && Pico32xMem) {
                *out_ptr = Pico32xMem->sdram;
                *out_size = sizeof(Pico32xMem->sdram);
                return 0;
            }
            return -1;
        case STORM_MEM_VRAM:
            *out_ptr = PicoMem.vram;
            *out_size = sizeof(PicoMem.vram);
            return 0;
        case STORM_MEM_CRAM:
            *out_ptr = PicoMem.cram;
            *out_size = sizeof(PicoMem.cram);
            return 0;
        default:
            return -1;
    }
}
