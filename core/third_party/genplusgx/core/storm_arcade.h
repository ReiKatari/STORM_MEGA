#ifndef STORM_ARCADE_H
#define STORM_ARCADE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

enum StormArcadeMode {
    STORM_ARCADE_NONE      = 0,
    STORM_ARCADE_MEGAPLAY  = 1,
    STORM_ARCADE_SYSTEM_C  = 2,
    STORM_ARCADE_SYSTEM_C2 = 3,
    STORM_ARCADE_SYSTEM_E  = 4
};

/* Mirror of STORM_KEY_* bitmasks from storm_mega_core.h */
#define STORM_ARC_KEY_A      (1u << 0)
#define STORM_ARC_KEY_B      (1u << 1)
#define STORM_ARC_KEY_SELECT (1u << 2)
#define STORM_ARC_KEY_START  (1u << 3)
#define STORM_ARC_KEY_RIGHT  (1u << 4)
#define STORM_ARC_KEY_LEFT   (1u << 5)
#define STORM_ARC_KEY_UP     (1u << 6)
#define STORM_ARC_KEY_DOWN   (1u << 7)
#define STORM_ARC_KEY_R      (1u << 8)
#define STORM_ARC_KEY_L      (1u << 9)
#define STORM_ARC_KEY_C      (1u << 10)
#define STORM_ARC_KEY_Y      (1u << 11)
#define STORM_ARC_KEY_PAUSE  (1u << 12)
#define STORM_ARC_KEY_COIN   (1u << 13)

extern int storm_arcade_mode;
extern char storm_arcade_game_hint[128];
extern uint32_t storm_arcade_p1_keys;
extern uint32_t storm_arcade_p2_keys;
extern const uint8_t *storm_arcade_aux_rom;
extern size_t storm_arcade_aux_size;

/* ==================== Sega Mega Play ==================== */
extern uint8_t storm_mp_ic36_ram[0x2000];
void storm_megaplay_reset(void);
void storm_megaplay_frame_tick(void);
unsigned int storm_megaplay_exp_read(unsigned int io_reg_val, unsigned int ctrl_val);
void storm_megaplay_exp_write(unsigned int data);
unsigned int storm_mp_a0_read_byte(unsigned int address);
unsigned int storm_mp_a0_read_word(unsigned int address);
void storm_mp_a0_write_byte(unsigned int address, unsigned int data);
void storm_mp_a0_write_word(unsigned int address, unsigned int data);

/* ==================== Sega System C / System C2 ==================== */
void storm_c2_init(void);
void storm_c2_reset(void);
unsigned int storm_c2_read_byte(unsigned int address);
unsigned int storm_c2_read_word(unsigned int address);
void storm_c2_write_byte(unsigned int address, unsigned int data);
void storm_c2_write_word(unsigned int address, unsigned int data);
int storm_c2_display_enabled(void);
uint16_t storm_c2_lookup_pixel(int is_sprite, int color6, int shade);
void storm_c2_vblank_tick(void);
void storm_c2_line_tick(int line);
int storm_c2_irq2_active(void);
void storm_c2_irq2_ack(void);

/* ==================== Sega System E ==================== */
extern uint8_t *storm_syse_dec_op;
void storm_syse_init(void);
void storm_syse_reset(void);
void storm_syse_frame(int do_skip);

#ifdef __cplusplus
}
#endif

#endif /* STORM_ARCADE_H */
