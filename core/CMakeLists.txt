cmake_minimum_required(VERSION 3.22)
project(storm_mega_core LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

if(MSVC)
    add_compile_options(/MP2 /wd4244 /wd4267 /wd4146 /wd4996)
    add_compile_definitions(_CRT_SECURE_NO_WARNINGS NOMINMAX WIN32_LEAN_AND_MEAN)
endif()

# ------------------------------------------------------------------------------
# 1. Shared zlib, zstd, lzma, and libchdr static targets (deduplicated)
# ------------------------------------------------------------------------------
set(ZLIB_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/genplusgx/core/cd_hw/libchdr/deps/zlib-1.3.1")
set(ZLIB_SRC
    "${ZLIB_DIR}/adler32.c"
    "${ZLIB_DIR}/compress.c"
    "${ZLIB_DIR}/crc32.c"
    "${ZLIB_DIR}/deflate.c"
    "${ZLIB_DIR}/gzclose.c"
    "${ZLIB_DIR}/gzlib.c"
    "${ZLIB_DIR}/gzread.c"
    "${ZLIB_DIR}/gzwrite.c"
    "${ZLIB_DIR}/infback.c"
    "${ZLIB_DIR}/inffast.c"
    "${ZLIB_DIR}/inflate.c"
    "${ZLIB_DIR}/inftrees.c"
    "${ZLIB_DIR}/trees.c"
    "${ZLIB_DIR}/uncompr.c"
    "${ZLIB_DIR}/zutil.c"
)
add_library(storm_zlib STATIC ${ZLIB_SRC})
target_include_directories(storm_zlib PUBLIC "${ZLIB_DIR}")
if(MSVC)
    target_compile_options(storm_zlib PRIVATE /wd4244 /wd4267 /wd4996 /wd4131 $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot>)
else()
    target_compile_definitions(storm_zlib PRIVATE HAVE_UNISTD_H)
    target_compile_options(storm_zlib PRIVATE -Wno-unused-parameter -Wno-deprecated-non-prototype $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer>)
endif()

set(ZSTD_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/zstd/lib")
file(GLOB STORM_ZSTD_SRC
    "${ZSTD_DIR}/common/*.c"
    "${ZSTD_DIR}/decompress/*.c"
)
add_library(storm_zstd STATIC ${STORM_ZSTD_SRC})
target_include_directories(storm_zstd
    PUBLIC "${ZSTD_DIR}"
    PRIVATE "${ZSTD_DIR}/common" "${ZSTD_DIR}/decompress"
)
target_compile_definitions(storm_zstd PUBLIC ZSTD_DISABLE_ASM)
if(MSVC)
    target_compile_options(storm_zstd PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot>)
else()
    target_compile_options(storm_zstd PRIVATE -Wno-unused-parameter $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer>)
endif()

set(LIBCHDR_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/libchdr")
set(LZMA_DIR "${LIBCHDR_DIR}/deps/lzma-26.02")
add_library(storm_lzma STATIC "${LZMA_DIR}/src/LzmaDec.c")
target_include_directories(storm_lzma PUBLIC "${LZMA_DIR}/include")
target_compile_definitions(storm_lzma PUBLIC Z7_ST)
if(MSVC)
    target_compile_options(storm_lzma PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot>)
else()
    target_compile_options(storm_lzma PRIVATE -Wno-unused-parameter $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer>)
endif()

file(GLOB STORM_LIBCHDR_SRC "${LIBCHDR_DIR}/src/*.c")
add_library(storm_libchdr STATIC ${STORM_LIBCHDR_SRC})
target_include_directories(storm_libchdr PUBLIC "${LIBCHDR_DIR}/include")
target_compile_definitions(storm_libchdr PRIVATE
    CHDR_SYSTEM_ZLIB
    CHDR_SYSTEM_ZSTD
    WANT_RAW_DATA_SECTOR=1
    WANT_SUBCODE=1
    VERIFY_BLOCK_CRC=1
    LOWRAM_TARGET=0
)
target_link_libraries(storm_libchdr PUBLIC storm_zlib storm_zstd storm_lzma)
if(MSVC)
    target_compile_options(storm_libchdr PRIVATE /wd4244 /wd4267 /wd4996 /wd4100 $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot>)
else()
    target_compile_options(storm_libchdr PRIVATE -Wno-unused-parameter -Wno-sign-compare $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer>)
endif()

# Shared libretro entrypoint prefix macro list
set(GPGX_RETRO_DEFS
    retro_api_version=gpgx_retro_api_version
    retro_cheat_reset=gpgx_retro_cheat_reset
    retro_cheat_set=gpgx_retro_cheat_set
    retro_deinit=gpgx_retro_deinit
    retro_get_memory_data=gpgx_retro_get_memory_data
    retro_get_memory_size=gpgx_retro_get_memory_size
    retro_get_region=gpgx_retro_get_region
    retro_get_system_av_info=gpgx_retro_get_system_av_info
    retro_get_system_info=gpgx_retro_get_system_info
    retro_init=gpgx_retro_init
    retro_load_game=gpgx_retro_load_game
    retro_load_game_special=gpgx_retro_load_game_special
    retro_reset=gpgx_retro_reset
    retro_run=gpgx_retro_run
    retro_serialize=gpgx_retro_serialize
    retro_serialize_size=gpgx_retro_serialize_size
    retro_set_audio_sample=gpgx_retro_set_audio_sample
    retro_set_audio_sample_batch=gpgx_retro_set_audio_sample_batch
    retro_set_controller_port_device=gpgx_retro_set_controller_port_device
    retro_set_environment=gpgx_retro_set_environment
    retro_set_input_poll=gpgx_retro_set_input_poll
    retro_set_input_state=gpgx_retro_set_input_state
    retro_set_video_refresh=gpgx_retro_set_video_refresh
    retro_unload_game=gpgx_retro_unload_game
    retro_unserialize=gpgx_retro_unserialize
)

set(PICO_RETRO_DEFS
    retro_api_version=pico_retro_api_version
    retro_cheat_reset=pico_retro_cheat_reset
    retro_cheat_set=pico_retro_cheat_set
    retro_deinit=pico_retro_deinit
    retro_get_memory_data=pico_retro_get_memory_data
    retro_get_memory_size=pico_retro_get_memory_size
    retro_get_region=pico_retro_get_region
    retro_get_system_av_info=pico_retro_get_system_av_info
    retro_get_system_info=pico_retro_get_system_info
    retro_init=pico_retro_init
    retro_load_game=pico_retro_load_game
    retro_load_game_special=pico_retro_load_game_special
    retro_reset=pico_retro_reset
    retro_run=pico_retro_run
    retro_serialize=pico_retro_serialize
    retro_serialize_size=pico_retro_serialize_size
    retro_set_audio_sample=pico_retro_set_audio_sample
    retro_set_audio_sample_batch=pico_retro_set_audio_sample_batch
    retro_set_controller_port_device=pico_retro_set_controller_port_device
    retro_set_environment=pico_retro_set_environment
    retro_set_input_poll=pico_retro_set_input_poll
    retro_set_input_state=pico_retro_set_input_state
    retro_set_video_refresh=pico_retro_set_video_refresh
    retro_unload_game=pico_retro_unload_game
    retro_unserialize=pico_retro_unserialize
)

# ------------------------------------------------------------------------------
# 2. genplusgx_core static library (MD/Genesis, CD, SMS, Mark III, GG, SG-1000, SC-3000, Pico)
# ------------------------------------------------------------------------------
set(GPGX_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/genplusgx")
file(GLOB GPGX_CORE_SRC
    "${GPGX_DIR}/core/*.c"
    "${GPGX_DIR}/core/z80/*.c"
    "${GPGX_DIR}/core/m68k/*.c"
    "${GPGX_DIR}/core/ntsc/*.c"
    "${GPGX_DIR}/core/sound/*.c"
    "${GPGX_DIR}/core/sound/tremor/*.c"
    "${GPGX_DIR}/core/input_hw/*.c"
    "${GPGX_DIR}/core/cd_hw/*.c"
    "${GPGX_DIR}/core/cart_hw/*.c"
    "${GPGX_DIR}/core/cart_hw/svp/*.c"
)
set(GPGX_LIBRETRO_COMMON_SRC
    "${GPGX_DIR}/libretro/libretro-common/streams/file_stream.c"
    "${GPGX_DIR}/libretro/libretro-common/streams/file_stream_transforms.c"
    "${GPGX_DIR}/libretro/libretro-common/compat/fopen_utf8.c"
    "${GPGX_DIR}/libretro/libretro-common/compat/compat_strl.c"
    "${GPGX_DIR}/libretro/libretro-common/encodings/encoding_utf.c"
    "${GPGX_DIR}/libretro/libretro-common/vfs/vfs_implementation.c"
)
set(GPGX_SRC
    ${GPGX_CORE_SRC}
    ${GPGX_LIBRETRO_COMMON_SRC}
    "${GPGX_DIR}/libretro/libretro.c"
    "${GPGX_DIR}/libretro/scrc32.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/src/storm_gpgx_bridge.c"
)

add_library(genplusgx_core STATIC ${GPGX_SRC})
target_include_directories(genplusgx_core
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${GPGX_DIR}/core"
        "${GPGX_DIR}/core/z80"
        "${GPGX_DIR}/core/m68k"
        "${GPGX_DIR}/core/ntsc"
        "${GPGX_DIR}/core/sound"
        "${GPGX_DIR}/core/sound/tremor"
        "${GPGX_DIR}/core/sound/minimp3"
        "${GPGX_DIR}/core/input_hw"
        "${GPGX_DIR}/core/cd_hw"
        "${GPGX_DIR}/core/cart_hw"
        "${GPGX_DIR}/core/cart_hw/svp"
        "${GPGX_DIR}/libretro"
        "${GPGX_DIR}/libretro/libretro-common/include"
)
target_link_libraries(genplusgx_core PUBLIC storm_libchdr storm_zlib)
target_compile_definitions(genplusgx_core PRIVATE
    ${GPGX_RETRO_DEFS}
    __LIBRETRO__
    USE_LIBRETRO_VFS
    USE_LIBTREMOR
    USE_LIBCHDR
    HAVE_LROUND
    HAVE_STDINT_H
    HAVE_ZLIB
    USE_16BPP_RENDERING
    FRONTEND_SUPPORTS_RGB565
    LSB_FIRST
    BYTE_ORDER=LITTLE_ENDIAN
    MAXROMSIZE=33554432
    ENABLE_SUB_68K_ADDRESS_ERROR_EXCEPTIONS
    M68K_OVERCLOCK_SHIFT=20
    Z80_OVERCLOCK_SHIFT=20
    HAVE_YM3438_CORE
    HAVE_OPLL_CORE
)
if(MSVC)
    target_compile_definitions(genplusgx_core PRIVATE
        INLINE=__inline
        flac_max=MAX
        flac_min=MIN
        fseeko=fseek
        ftello=ftell
    )
    target_compile_options(genplusgx_core PRIVATE /wd4018 /wd4100 /wd4127 /wd4146 /wd4200 /wd4244 /wd4245 /wd4267 /wd4311 /wd4312 /wd4701 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot>)
else()
    target_compile_definitions(genplusgx_core PRIVATE
        "INLINE=static __inline__"
        HAVE_SYS_PARAM_H
    )
    target_compile_options(genplusgx_core PRIVATE -std=gnu11 -Wno-unused-parameter -Wno-sign-compare -Wno-unused-variable -Wno-missing-field-initializers -Wno-shift-negative-value $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer>)
endif()

# ------------------------------------------------------------------------------
# 3. picodrive_core static library (Sega 32X SH2 DRC + fast MD/CD/Pico/SC-3000)
# ------------------------------------------------------------------------------
set(PICO_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/picodrive")
set(PICO_COMM_DIR "${PICO_DIR}/platform/libretro/libretro-common")
set(PICO_SRC
    "${PICO_DIR}/platform/libretro/libretro.c"
    "${PICO_COMM_DIR}/formats/png/rpng.c"
    "${PICO_COMM_DIR}/streams/trans_stream.c"
    "${PICO_COMM_DIR}/streams/trans_stream_pipe.c"
    "${PICO_COMM_DIR}/streams/trans_stream_zlib.c"
    "${PICO_COMM_DIR}/file/file_path_io.c"
    "${PICO_COMM_DIR}/file/file_path.c"
    "${PICO_COMM_DIR}/vfs/vfs_implementation.c"
    "${PICO_COMM_DIR}/time/rtime.c"
    "${PICO_COMM_DIR}/string/stdstring.c"
    "${PICO_COMM_DIR}/compat/compat_strcasestr.c"
    "${PICO_COMM_DIR}/encodings/encoding_utf.c"
    "${PICO_COMM_DIR}/compat/compat_strl.c"
    "${PICO_COMM_DIR}/compat/compat_posix_string.c"
    "${PICO_COMM_DIR}/compat/fopen_utf8.c"
    "${PICO_COMM_DIR}/streams/file_stream.c"
    "${PICO_COMM_DIR}/streams/file_stream_transforms.c"
    "${PICO_COMM_DIR}/memmap/memmap.c"
    "${PICO_DIR}/platform/common/mp3.c"
    "${PICO_DIR}/platform/common/mp3_sync.c"
    "${PICO_DIR}/platform/common/mp3_drmp3.c"
    "${PICO_DIR}/platform/common/ogg.c"
    "${PICO_DIR}/platform/common/tremor/block.c"
    "${PICO_DIR}/platform/common/tremor/codebook.c"
    "${PICO_DIR}/platform/common/tremor/floor0.c"
    "${PICO_DIR}/platform/common/tremor/floor1.c"
    "${PICO_DIR}/platform/common/tremor/info.c"
    "${PICO_DIR}/platform/common/tremor/mapping0.c"
    "${PICO_DIR}/platform/common/tremor/mdct.c"
    "${PICO_DIR}/platform/common/tremor/registry.c"
    "${PICO_DIR}/platform/common/tremor/res012.c"
    "${PICO_DIR}/platform/common/tremor/sharedbook.c"
    "${PICO_DIR}/platform/common/tremor/synthesis.c"
    "${PICO_DIR}/platform/common/tremor/window.c"
    "${PICO_DIR}/platform/common/tremor/vorbisfile.c"
    "${PICO_DIR}/platform/common/tremor/framing.c"
    "${PICO_DIR}/platform/common/tremor/bitwise.c"
    "${PICO_DIR}/unzip/unzip.c"
    "${PICO_DIR}/pico/pico.c"
    "${PICO_DIR}/pico/cart.c"
    "${PICO_DIR}/pico/memory.c"
    "${PICO_DIR}/pico/state.c"
    "${PICO_DIR}/pico/sek.c"
    "${PICO_DIR}/pico/z80if.c"
    "${PICO_DIR}/pico/videoport.c"
    "${PICO_DIR}/pico/draw2.c"
    "${PICO_DIR}/pico/draw.c"
    "${PICO_DIR}/pico/mode4.c"
    "${PICO_DIR}/pico/misc.c"
    "${PICO_DIR}/pico/eeprom.c"
    "${PICO_DIR}/pico/patch.c"
    "${PICO_DIR}/pico/debug.c"
    "${PICO_DIR}/pico/media.c"
    "${PICO_DIR}/pico/sms.c"
    "${PICO_DIR}/pico/cd/mcd.c"
    "${PICO_DIR}/pico/cd/memory.c"
    "${PICO_DIR}/pico/cd/sek.c"
    "${PICO_DIR}/pico/cd/cdc.c"
    "${PICO_DIR}/pico/cd/cdd.c"
    "${PICO_DIR}/pico/cd/cd_image.c"
    "${PICO_DIR}/pico/cd/cd_parse.c"
    "${PICO_DIR}/pico/cd/gfx.c"
    "${PICO_DIR}/pico/cd/gfx_dma.c"
    "${PICO_DIR}/pico/cd/misc.c"
    "${PICO_DIR}/pico/cd/pcm.c"
    "${PICO_DIR}/pico/cd/megasd.c"
    "${PICO_DIR}/pico/32x/32x.c"
    "${PICO_DIR}/pico/32x/memory.c"
    "${PICO_DIR}/pico/32x/draw.c"
    "${PICO_DIR}/pico/32x/sh2soc.c"
    "${PICO_DIR}/pico/32x/pwm.c"
    "${PICO_DIR}/pico/pico/pico.c"
    "${PICO_DIR}/pico/pico/memory.c"
    "${PICO_DIR}/pico/pico/xpcm.c"
    "${PICO_DIR}/pico/carthw/carthw.c"
    "${PICO_DIR}/pico/carthw/eeprom_spi.c"
    "${PICO_DIR}/pico/carthw/svp/svp.c"
    "${PICO_DIR}/pico/carthw/svp/memory.c"
    "${PICO_DIR}/pico/carthw/svp/ssp16.c"
    "${PICO_DIR}/pico/sound/sound.c"
    "${PICO_DIR}/pico/sound/resampler.c"
    "${PICO_DIR}/pico/sound/sn76496.c"
    "${PICO_DIR}/pico/sound/ym2612.c"
    "${PICO_DIR}/pico/sound/ym2413.c"
    "${PICO_DIR}/pico/sound/vgm.c"
    "${PICO_DIR}/pico/sound/mix.c"
    "${PICO_DIR}/cpu/fame/famec.c"
    "${PICO_DIR}/cpu/cz80/cz80.c"
    "${PICO_DIR}/cpu/drc/cmn.c"
    "${PICO_DIR}/cpu/sh2/sh2.c"
    "${PICO_DIR}/cpu/sh2/compiler.c"
    "${PICO_DIR}/cpu/sh2/mame/sh2pico.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/src/storm_pico_bridge.c"
)

add_library(picodrive_core STATIC ${PICO_SRC})
target_include_directories(picodrive_core
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${PICO_DIR}"
        "${PICO_DIR}/pico"
        "${PICO_DIR}/platform/libretro"
        "${PICO_COMM_DIR}/include"
        "${PICO_COMM_DIR}/include/compat"
        "${PICO_COMM_DIR}/include/encodings"
        "${PICO_COMM_DIR}/include/formats"
        "${PICO_COMM_DIR}/include/streams"
        "${PICO_COMM_DIR}/include/string"
        "${PICO_COMM_DIR}/include/vfs"
        "${PICO_DIR}/platform/common"
        "${PICO_DIR}/platform/common/tremor"
)
target_link_libraries(picodrive_core PUBLIC storm_libchdr storm_zlib)
target_compile_definitions(picodrive_core PRIVATE
    ${PICO_RETRO_DEFS}
    __LIBRETRO__
    USE_LIBRETRO_VFS
    USE_LIBCHDR
    USE_TREMOR
    HAVE_ZLIB
    EMU_F68K
    FAMEC_NO_GOTOS
    _USE_CZ80
    DRC_SH2
    REVISION="-storm"
)
if(WIN32)
    target_compile_definitions(picodrive_core PRIVATE __WIN32__ __WIN32_LIBRETRO__ HAVE_VSNPRINTF)
endif()
if(MSVC)
    target_compile_options(picodrive_core PRIVATE
        /FI "${CMAKE_CURRENT_SOURCE_DIR}/src/pico_sym_prefix.h"
        /wd4018 /wd4100 /wd4101 /wd4127 /wd4146 /wd4200 /wd4202 /wd4244 /wd4245 /wd4267 /wd4311 /wd4312 /wd4701 /wd4702 /wd4711 /wd4996
        $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot>
    )
    set_source_files_properties("${PICO_DIR}/cpu/fame/famec.c" PROPERTIES COMPILE_OPTIONS "/Od")
else()
    target_compile_options(picodrive_core PRIVATE
        -std=gnu11
        -include "${CMAKE_CURRENT_SOURCE_DIR}/src/pico_sym_prefix.h"
        -fno-strict-aliasing
        -Wno-unused-parameter -Wno-sign-compare -Wno-unused-variable -Wno-missing-field-initializers -Wno-shift-negative-value
        $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer>
    )
    set_source_files_properties("${PICO_DIR}/cpu/fame/famec.c" PROPERTIES COMPILE_OPTIONS "-O2")
endif()

# ------------------------------------------------------------------------------
# 4. rcheevos static library (RetroAchievements hashing + runtime incl. Sega CD)
# ------------------------------------------------------------------------------
file(GLOB_RECURSE RCHEEVOS_SRC
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/api/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/hash/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/runtime/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/util/*.c"
)
add_library(rcheevos STATIC ${RCHEEVOS_SRC})
target_include_directories(rcheevos
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
    PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src"
)
target_compile_definitions(rcheevos PRIVATE RC_HASH_NO_ENCRYPTED)
if(MSVC)
    target_compile_options(rcheevos PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot>)
else()
    target_compile_options(rcheevos PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer>)
endif()

# ------------------------------------------------------------------------------
# 5. Oboe & libadrenotools (Android only)
# ------------------------------------------------------------------------------
if(ANDROID)
    option(STORM_ENABLE_ADRENOTOOLS "Enable libadrenotools custom Vulkan driver loader on arm64-v8a" ON)
    add_subdirectory(third_party/oboe EXCLUDE_FROM_ALL)
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a" AND STORM_ENABLE_ADRENOTOOLS)
        add_subdirectory(third_party/libadrenotools EXCLUDE_FROM_ALL)
    endif()
endif()

# ------------------------------------------------------------------------------
# 6. Unified storm_mega_core shared library
# ------------------------------------------------------------------------------
set(STORM_CORE_SRC
    src/storm_mega_core.cpp
    src/storm_compiler.cpp
    src/storm_color_lut.cpp
    src/storm_audio_dsp.cpp
    src/storm_rewind.cpp
    src/storm_patcher.cpp
    src/storm_cheats.cpp
    src/storm_upscaler.cpp
    src/storm_mem_search.cpp
    src/storm_ra_runtime.cpp
    src/storm_netplay_transport.cpp
)

if(ANDROID)
    list(APPEND STORM_CORE_SRC
        jni/storm_gbca_jni.cpp
        jni/storm_oboe_audio.cpp
        jni/storm_librashader.cpp
        jni/storm_gles3_renderer.cpp
        jni/storm_vulkan_renderer.cpp
        jni/storm_adpf.cpp
        jni/storm_cpu_policy.cpp
    )
endif()

add_library(storm_mega_core SHARED ${STORM_CORE_SRC})
target_include_directories(storm_mega_core
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/include"
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${CMAKE_CURRENT_SOURCE_DIR}/jni"
        "${GPGX_DIR}/libretro/libretro-common/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/librashader"
)
target_compile_definitions(storm_mega_core PRIVATE STORM_MEGA_EXPORTS)
if(MSVC)
    target_compile_options(storm_mega_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:/O2;/Oi;/Ot;/Oy>)
else()
    target_compile_options(storm_mega_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3;-fno-math-errno;-fno-trapping-math;-fomit-frame-pointer;-funroll-loops>)
    if(CMAKE_CXX_COMPILER_ID MATCHES "Clang")
        target_compile_options(storm_mega_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-fvectorize;-fslp-vectorize>)
    endif()
endif()

target_link_libraries(storm_mega_core PRIVATE genplusgx_core picodrive_core storm_libchdr storm_zlib rcheevos)

if(ANDROID)
    target_link_libraries(storm_mega_core PRIVATE oboe GLESv3 EGL android log dl)
    target_link_options(storm_mega_core PRIVATE "-Wl,-z,max-page-size=16384")
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a" AND STORM_ENABLE_ADRENOTOOLS)
        target_link_libraries(storm_mega_core PRIVATE adrenotools)
        target_compile_definitions(storm_mega_core PRIVATE STORM_HAS_ADRENOTOOLS=1 STORM_ENABLE_ADRENOTOOLS=1)
    endif()
elseif(WIN32)
    target_link_libraries(storm_mega_core PRIVATE ws2_32 shlwapi)
    set_target_properties(storm_mega_core PROPERTIES PREFIX "" OUTPUT_NAME "storm_mega_core")
endif()

# ------------------------------------------------------------------------------
# 7. Native smoke test executable (Desktop)
# ------------------------------------------------------------------------------

if(MSVC AND CMAKE_SIZEOF_VOID_P EQUAL 8 AND NOT CMAKE_SYSTEM_PROCESSOR MATCHES "ARM64|aarch64")
    set_source_files_properties("src/storm_compiler.cpp" "src/storm_upscaler.cpp" PROPERTIES COMPILE_OPTIONS "/arch:AVX2")
endif()

if(NOT ANDROID)
    add_executable(core_smoke_test tests/core_smoke_test.cpp)
    target_include_directories(core_smoke_test PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/include" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(core_smoke_test PRIVATE storm_mega_core)
endif()
