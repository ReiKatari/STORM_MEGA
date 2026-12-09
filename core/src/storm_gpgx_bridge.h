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

#ifdef __cplusplus
}
#endif

#endif /* STORM_GPGX_BRIDGE_H */
