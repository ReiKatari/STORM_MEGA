#include "storm_compiler.h"

#include <atomic>
#include <cstring>

namespace {

constexpr size_t kFastSlots = 4096u;
constexpr size_t kFastMask = kFastSlots - 1u;

struct X86FastEntry {
    uint32_t ip_point = 0;
    uint32_t phys_page = 0;
    uint8_t code_big = 0;
    uint64_t epoch = 0;
    void* chandler = nullptr;
    void* block = nullptr;
};

X86FastEntry g_fast_cache[kFastSlots];
std::atomic<uint64_t> g_epoch{1u};
std::atomic<int> g_dyn_exec_ok{1};

inline size_t slot_index(uint32_t ip_point, uint32_t phys_page) {
    uint32_t h = ip_point ^ (phys_page * 2654435761u);
    h ^= (h >> 16);
    return static_cast<size_t>(h & kFastMask);
}

} // namespace

extern "C" {

int32_t storm_compiler_get_mode(void) {
    return STORM_COMPILER_BALANCED;
}

size_t storm_compiler_get_x86_cache_bytes(void) {
    return 16u * 1024u * 1024u;
}

void storm_compiler_set_dyn_exec_ok(int ok) {
    g_dyn_exec_ok.store(ok ? 1 : 0, std::memory_order_release);
}

int storm_compiler_is_dyn_exec_ok(void) {
    return g_dyn_exec_ok.load(std::memory_order_acquire);
}

void storm_compiler_x86_invalidate_all(void) {
    g_epoch.fetch_add(1u, std::memory_order_acq_rel);
}

void storm_compiler_x86_invalidate_page(uint32_t phys_page) {
    const uint64_t ep = g_epoch.load(std::memory_order_acquire);
    for (size_t i = 0; i < kFastSlots; ++i) {
        if (g_fast_cache[i].epoch == ep && g_fast_cache[i].phys_page == phys_page) {
            g_fast_cache[i].epoch = 0;
            g_fast_cache[i].block = nullptr;
        }
    }
}

void* storm_compiler_x86_lookup_fast(uint32_t ip_point, uint32_t phys_page, uint8_t code_big, void* cur_chandler, void** out_chandler) {
    const uint64_t ep = g_epoch.load(std::memory_order_acquire);
    const X86FastEntry& e = g_fast_cache[slot_index(ip_point, phys_page)];
    if (e.epoch == ep && e.ip_point == ip_point && e.phys_page == phys_page && e.code_big == code_big && e.block != nullptr) {
        if (cur_chandler == nullptr || e.chandler == cur_chandler) {
            if (out_chandler) *out_chandler = e.chandler;
            return e.block;
        }
    }
    return nullptr;
}

void storm_compiler_x86_insert_fast(uint32_t ip_point, uint32_t phys_page, uint8_t code_big, void* chandler, void* block) {
    X86FastEntry& e = g_fast_cache[slot_index(ip_point, phys_page)];
    e.ip_point = ip_point;
    e.phys_page = phys_page;
    e.code_big = code_big;
    e.chandler = chandler;
    e.block = block;
    e.epoch = g_epoch.load(std::memory_order_acquire);
}

void storm_compiler_x86_record_compile(uint32_t /*bytes_used*/) {
}

int storm_compiler_x86_is_clean_page(uint32_t /*phys_page*/, void* /*chandler*/) {
    return 0;
}

void storm_compiler_x86_mark_clean_page(uint32_t /*phys_page*/, void* /*chandler*/) {
}

int storm_windos_mouse_is_absolute(void) {
    return 0;
}

} // extern "C"
