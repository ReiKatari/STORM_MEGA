#ifndef STORM_PICO_BRIDGE_H
#define STORM_PICO_BRIDGE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

void storm_pico_set_keyboard(uint16_t kbd_state);
void storm_pico_set_keyboard_key(int pevb_key, int pressed);
void storm_pico_clear_keyboard(void);
void storm_pico_set_pico_state(int x_320, int y_screen, int max_y, int pen_down, int on_pad, int page);
void storm_pico_get_drc_stats(int* out_active, int* out_fallback_interp, uint64_t* out_compiled, uint64_t* out_executed);
int  storm_pico_get_pico_page(void);
int  storm_pico_get_ahw(void);
int  storm_pico_get_memory(int region, void** out_ptr, size_t* out_size);

#ifdef __cplusplus
}
#endif

#endif /* STORM_PICO_BRIDGE_H */
