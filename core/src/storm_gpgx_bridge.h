#ifndef STORM_GPGX_BRIDGE_H
#define STORM_GPGX_BRIDGE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

void storm_gpgx_set_pico_page(int page);
int  storm_gpgx_get_pico_page(void);
int  storm_gpgx_get_system_hw(void);
int  storm_gpgx_get_memory(int region, void** out_ptr, size_t* out_size);
void storm_gpgx_set_arcade_mode(int mode, const char* game_hint, const uint8_t* aux_rom, size_t aux_size);
void storm_gpgx_set_arcade_inputs(uint32_t p1_mask, uint32_t p2_mask);

#ifdef __cplusplus
}
#endif

#endif /* STORM_GPGX_BRIDGE_H */
