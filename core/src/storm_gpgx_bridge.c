#include "storm_gpgx_bridge.h"
#include "storm_mega_core.h"
#include "shared.h"
#include "scd.h"
#include "md_cart.h"
#include "sms_cart.h"

extern uint8 pico_current;

void storm_gpgx_set_pico_page(int page) {
    pico_current = (uint8)(page & 7);
}

int storm_gpgx_get_pico_page(void) {
    return (int)pico_current;
}

int storm_gpgx_get_system_hw(void) {
    return (int)system_hw;
}

int storm_gpgx_get_memory(int region, void** out_ptr, size_t* out_size) {
    if (!out_ptr || !out_size) return -1;
    *out_ptr = NULL;
    *out_size = 0;
    switch (region) {
        case STORM_MEM_CART_ROM:
            *out_ptr = cart.rom;
            *out_size = cart.romsize;
            return (*out_ptr && *out_size) ? 0 : -1;
        case STORM_MEM_CART_RAM:
            if (system_hw == SYSTEM_MCD) {
                *out_ptr = scd.bram;
                *out_size = sizeof(scd.bram);
                return 0;
            }
            if (sram.on) {
                *out_ptr = sram.sram;
                *out_size = sizeof(sram.sram);
                return 0;
            }
            return -1;
        case STORM_MEM_WRAM:
            *out_ptr = work_ram;
            *out_size = (system_hw & SYSTEM_MD) ? sizeof(work_ram) : 0x2000u;
            return 0;
        case STORM_MEM_CD_PRG_RAM:
            if (system_hw == SYSTEM_MCD) {
                *out_ptr = scd.prg_ram;
                *out_size = sizeof(scd.prg_ram);
                return 0;
            }
            return -1;
        case STORM_MEM_CD_WORD_RAM:
            if (system_hw == SYSTEM_MCD) {
                *out_ptr = scd.word_ram_2M;
                *out_size = sizeof(scd.word_ram_2M);
                return 0;
            }
            return -1;
        case STORM_MEM_VRAM:
            *out_ptr = vram;
            *out_size = sizeof(vram);
            return 0;
        case STORM_MEM_CRAM:
            *out_ptr = cram;
            *out_size = sizeof(cram);
            return 0;
        default:
            return -1;
    }
}
