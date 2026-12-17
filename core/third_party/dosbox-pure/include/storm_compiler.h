#ifndef STORM_COMPILER_H
#define STORM_COMPILER_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef enum StormCompilerMode {
    STORM_COMPILER_OFF           = 0,
    STORM_COMPILER_COMPATIBILITY = 0,
    STORM_COMPILER_BALANCED      = 1,
    STORM_COMPILER_TURBO         = 2,
    STORM_COMPILER_PERFORMANCE   = 2,
    STORM_COMPILER_MAX           = 3,
    STORM_COMPILER_ULTRA         = 3,
    STORM_COMPILER_AUTO          = 4
} StormCompilerMode;

int32_t storm_compiler_get_mode(void);
size_t storm_compiler_get_x86_cache_bytes(void);
void storm_compiler_set_dyn_exec_ok(int ok);
int storm_compiler_is_dyn_exec_ok(void);
void storm_compiler_x86_invalidate_all(void);
void storm_compiler_x86_invalidate_page(uint32_t phys_page);
void* storm_compiler_x86_lookup_fast(uint32_t ip_point, uint32_t phys_page, uint8_t code_big, void* cur_chandler, void** out_chandler);
void storm_compiler_x86_insert_fast(uint32_t ip_point, uint32_t phys_page, uint8_t code_big, void* chandler, void* block);
void storm_compiler_x86_record_compile(uint32_t bytes_used);
int storm_compiler_x86_is_clean_page(uint32_t phys_page, void* chandler);
void storm_compiler_x86_mark_clean_page(uint32_t phys_page, void* chandler);

#ifdef __cplusplus
}
#endif

#endif
