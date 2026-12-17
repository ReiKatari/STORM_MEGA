#include "storm_gpgx_bridge.h"
#include "storm_mega_core.h"
#include "shared.h"
#include "scd.h"
#include "md_cart.h"
#include "sms_cart.h"
#include "storm_arcade.h"
#include <string.h>

extern uint8 pico_current;

int storm_arcade_mode = STORM_ARCADE_NONE;
char storm_arcade_game_hint[128] = {0};
uint32_t storm_arcade_p1_keys = 0;
uint32_t storm_arcade_p2_keys = 0;
const uint8_t *storm_arcade_aux_rom = NULL;
size_t storm_arcade_aux_size = 0;

/* ==================== Sega Mega Play Hardware State ==================== */
uint8_t storm_mp_ic36_ram[0x2000];

enum {
    MP_ST_IDLE        = 0,
    MP_ST_TX_DATA     = 1,
    MP_ST_TX_WAIT_REQ = 2,
    MP_ST_TX_DONE     = 3,
    MP_ST_RX_READY    = 4,
    MP_ST_RX_ACK      = 5,
    MP_ST_RX_DONE     = 6
};

static int      mp_state = MP_ST_IDLE;
static uint8_t  mp_bios_out = 0x00;
static int      mp_has_tx = 0;
static uint16_t mp_tx_word = 0;
static int      mp_tx_chunks = 0;
static uint16_t mp_rx_word = 0;
static int      mp_rx_chunks = 0;
static int      mp_rx_saw_strobe = 0;
static uint32_t mp_prev_p1 = 0;
static uint8_t  mp_credits = 2;
static int      mp_slot_assigned = 0;
static int      mp_boot_sent = 0;
static int      mp_frames_since_slot = 0;
static uint16_t mp_pending_cmd = 0;

static void mp_queue_tx(uint16_t word) {
    mp_tx_word = word;
    mp_has_tx = 1;
    mp_tx_chunks = 0;
    if (mp_state == MP_ST_IDLE) {
        mp_bios_out = 0x20;
    }
}

void storm_megaplay_reset(void) {
    memset(storm_mp_ic36_ram, 0, sizeof(storm_mp_ic36_ram));
    /* Default Mega Play DIP switches shared via IC36 RAM ($A02000-$A02001):
     * [0] = DSW1 (per-game: 3 lives, normal difficulty), [1] = DSW0 (1C/1C, demo sound ON). */
    storm_mp_ic36_ram[0x00] = 0x0D;
    storm_mp_ic36_ram[0x01] = 0xFF;
    storm_mp_ic36_ram[0x02] = 0x01;
    storm_mp_ic36_ram[0x03] = 0x02; /* credits */
    mp_state = MP_ST_IDLE;
    mp_bios_out = 0x00;
    mp_has_tx = 0;
    mp_tx_word = 0;
    mp_tx_chunks = 0;
    mp_rx_word = 0;
    mp_rx_chunks = 0;
    mp_rx_saw_strobe = 0;
    mp_prev_p1 = 0;
    mp_credits = 2;
    mp_slot_assigned = 0;
    mp_boot_sent = 0;
    mp_frames_since_slot = 0;
    mp_pending_cmd = 0;
}

void storm_megaplay_frame_tick(void) {
    uint32_t newly = storm_arcade_p1_keys & ~mp_prev_p1;
    mp_prev_p1 = storm_arcade_p1_keys;

    if (mp_slot_assigned && !mp_boot_sent) {
        mp_frames_since_slot++;
        if (mp_frames_since_slot >= 12 && mp_state == MP_ST_IDLE && !mp_has_tx) {
            mp_boot_sent = 1;
            mp_queue_tx(0xFF03u); /* Launch selected cartridge title/game */
        }
    }

    if (newly & (STORM_ARC_KEY_COIN | STORM_ARC_KEY_SELECT)) {
        if (mp_credits < 9) mp_credits++;
        storm_mp_ic36_ram[0x03] = mp_credits;
        if (mp_state == MP_ST_IDLE && !mp_has_tx)
            mp_queue_tx(0xFF0Au); /* Add credit / time */
        else
            mp_pending_cmd = 0xFF0Au;
    } else if (newly & STORM_ARC_KEY_START) {
        if (mp_credits == 0) mp_credits = 1;
        storm_mp_ic36_ram[0x03] = mp_credits;
        if (mp_state == MP_ST_IDLE && !mp_has_tx)
            mp_queue_tx(0xFF03u); /* Start game */
        else
            mp_pending_cmd = 0xFF03u;
    } else if (mp_pending_cmd && mp_state == MP_ST_IDLE && !mp_has_tx) {
        uint16_t cmd = mp_pending_cmd;
        mp_pending_cmd = 0;
        mp_queue_tx(cmd);
    }
}

unsigned int storm_megaplay_exp_read(unsigned int io_reg_val, unsigned int ctrl_val) {
    unsigned int out_mask = 0x80u | (ctrl_val & 0x7Fu);
    unsigned int in_bits  = (unsigned int)(mp_bios_out & 0x38u);
    return (io_reg_val & out_mask) | (in_bits & ~out_mask);
}

void storm_megaplay_exp_write(unsigned int data) {
    uint8_t v = (uint8_t)(data & 0x07u);
    switch (mp_state) {
        case MP_ST_IDLE:
            if (mp_has_tx) {
                mp_bios_out = 0x20;
                if (v == 0x05) {
                    uint8_t chunk = (uint8_t)((mp_tx_word >> 14) & 3u);
                    mp_tx_word <<= 2;
                    mp_tx_chunks = 1;
                    mp_bios_out = (uint8_t)(chunk << 3);
                    mp_state = MP_ST_TX_DATA;
                }
            } else {
                mp_bios_out = 0x00;
                if (v == 0x04) {
                    mp_rx_word = 0;
                    mp_rx_chunks = 0;
                    mp_rx_saw_strobe = 0;
                    mp_bios_out = 0x28;
                    mp_state = MP_ST_RX_READY;
                }
            }
            break;

        case MP_ST_TX_DATA:
            if (v == 0x06) {
                if (mp_tx_chunks < 8) {
                    mp_bios_out = 0x20;
                    mp_state = MP_ST_TX_WAIT_REQ;
                } else {
                    mp_bios_out = 0x38;
                    mp_state = MP_ST_TX_DONE;
                }
            }
            break;

        case MP_ST_TX_WAIT_REQ:
            if (v == 0x05) {
                uint8_t chunk = (uint8_t)((mp_tx_word >> 14) & 3u);
                mp_tx_word <<= 2;
                mp_tx_chunks++;
                mp_bios_out = (uint8_t)(chunk << 3);
                mp_state = MP_ST_TX_DATA;
            }
            break;

        case MP_ST_TX_DONE:
            if (v == 0x00) {
                mp_has_tx = 0;
                mp_bios_out = 0x00;
                mp_state = MP_ST_IDLE;
            }
            break;

        case MP_ST_RX_READY:
            if (v & 0x04) {
                mp_rx_saw_strobe = 1;
            } else if (mp_rx_saw_strobe) {
                mp_rx_word = (uint16_t)((mp_rx_word << 2) | (v & 3u));
                mp_rx_chunks++;
                mp_rx_saw_strobe = 0;
                mp_bios_out = 0x30;
                mp_state = MP_ST_RX_ACK;
            }
            break;

        case MP_ST_RX_ACK:
            if (mp_rx_chunks < 8) {
                if (v == 0x04) {
                    mp_rx_saw_strobe = 0;
                    mp_bios_out = 0x28;
                    mp_state = MP_ST_RX_READY;
                }
            } else {
                if (v == 0x07) {
                    mp_bios_out = 0x00;
                    mp_state = MP_ST_RX_DONE;
                }
            }
            break;

        case MP_ST_RX_DONE:
            if (v == 0x00) {
                mp_state = MP_ST_IDLE;
                if (mp_rx_word == 0xF000u) {
                    /* Acknowledge Mega Play boot handshake (0xF000 -> 0xF001 = slot 0 @ $A02000) */
                    mp_slot_assigned = 1;
                    mp_frames_since_slot = 0;
                    mp_queue_tx(0xF001u);
                } else if (mp_rx_word == 0xFF0Cu || mp_rx_word == 0xFFFCu) {
                    /* Cartridge entered BIOS standby (mp_sonic=0xFF0C, mp_sor2=0xFFFC):
                     * send 0xFF03 to launch Title/Game immediately! */
                    mp_boot_sent = 1;
                    mp_queue_tx(0xFF03u);
                } else {
                    mp_bios_out = mp_has_tx ? 0x20 : 0x00;
                }
            }
            break;

        default:
            mp_state = MP_ST_IDLE;
            mp_bios_out = 0x00;
            break;
    }
}

void storm_gpgx_set_arcade_mode(int mode, const char* game_hint, const uint8_t* aux_rom, size_t aux_size) {
    storm_arcade_mode = mode;
    storm_arcade_game_hint[0] = '\0';
    if (game_hint && game_hint[0]) {
        strncpy(storm_arcade_game_hint, game_hint, sizeof(storm_arcade_game_hint) - 1);
        storm_arcade_game_hint[sizeof(storm_arcade_game_hint) - 1] = '\0';
    }
    storm_arcade_aux_rom = aux_rom;
    storm_arcade_aux_size = aux_size;
    storm_arcade_p1_keys = 0;
    storm_arcade_p2_keys = 0;
    if (mode == STORM_ARCADE_NONE) {
        storm_syse_dec_op = NULL;
    }
}

void storm_gpgx_set_arcade_inputs(uint32_t p1_mask, uint32_t p2_mask) {
    storm_arcade_p1_keys = p1_mask;
    storm_arcade_p2_keys = p2_mask;
}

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
            if (storm_arcade_mode == STORM_ARCADE_SYSTEM_E) {
                *out_size = 0x4000u;
            } else {
                *out_size = (system_hw & SYSTEM_MD) ? sizeof(work_ram) : 0x2000u;
            }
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
