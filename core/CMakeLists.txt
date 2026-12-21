cmake_minimum_required(VERSION 3.22)
project(storm_mega_core LANGUAGES C CXX)


# STORM Fast-Build: auto-enable sccache / ccache compiler launcher when available
if((ANDROID OR NOT MSVC) AND NOT CMAKE_C_COMPILER_LAUNCHER AND NOT CMAKE_CXX_COMPILER_LAUNCHER)
    find_program(STORM_SCCACHE_BIN NAMES sccache sccache.exe ccache ccache.exe
        PATHS
            "$ENV{LOCALAPPDATA}/Microsoft/WinGet/Packages/Mozilla.sccache_Microsoft.Winget.Source_8wekyb3d8bbwe/sccache-v0.21.0-x86_64-pc-windows-msvc"
            "$ENV{LOCALAPPDATA}/Microsoft/WinGet/Links"
    )
    if(STORM_SCCACHE_BIN)
        message(STATUS "STORM Fast-Build: using compiler cache ${STORM_SCCACHE_BIN}")
        set(CMAKE_C_COMPILER_LAUNCHER "${STORM_SCCACHE_BIN}")
        set(CMAKE_CXX_COMPILER_LAUNCHER "${STORM_SCCACHE_BIN}")
    endif()
endif()

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

if(MSVC)
    add_compile_options(/MP2 /Gy /wd4244 /wd4267 /wd4146 /wd4996)
    add_link_options($<$<NOT:$<CONFIG:Debug>>:/OPT:REF> $<$<NOT:$<CONFIG:Debug>>:/OPT:ICF>)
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
    target_compile_options(storm_zlib PRIVATE /wd4244 /wd4267 /wd4996 /wd4131 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_definitions(storm_zlib PRIVATE HAVE_UNISTD_H)
    target_compile_options(storm_zlib PRIVATE -Wno-unused-parameter -Wno-deprecated-non-prototype $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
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
    target_compile_options(storm_zstd PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(storm_zstd PRIVATE -Wno-unused-parameter $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
endif()

set(LIBCHDR_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/libchdr")
set(LZMA_DIR "${LIBCHDR_DIR}/deps/lzma-26.02")
add_library(storm_lzma STATIC "${LZMA_DIR}/src/LzmaDec.c")
target_include_directories(storm_lzma PUBLIC "${LZMA_DIR}/include")
target_compile_definitions(storm_lzma PUBLIC Z7_ST)
if(MSVC)
    target_compile_options(storm_lzma PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(storm_lzma PRIVATE -Wno-unused-parameter $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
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
    target_compile_options(storm_libchdr PRIVATE /wd4244 /wd4267 /wd4996 /wd4100 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(storm_libchdr PRIVATE -Wno-unused-parameter -Wno-sign-compare $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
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
    "${GPGX_DIR}/core/storm_sega_c2.c"
    "${GPGX_DIR}/core/storm_sega_syse.c"
    "${GPGX_DIR}/libretro/libretro.c"
    "${GPGX_DIR}/libretro/scrc32.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/src/storm_gpgx_bridge.c"
)
list(REMOVE_DUPLICATES GPGX_SRC)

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
    target_compile_options(genplusgx_core PRIVATE /wd4018 /wd4100 /wd4127 /wd4146 /wd4200 /wd4244 /wd4245 /wd4267 /wd4311 /wd4312 /wd4701 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_definitions(genplusgx_core PRIVATE
        "INLINE=static __inline__"
        HAVE_SYS_PARAM_H
    )
    target_compile_options(genplusgx_core PRIVATE -std=gnu11 -Wno-unused-parameter -Wno-sign-compare -Wno-unused-variable -Wno-missing-field-initializers -Wno-shift-negative-value $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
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
    $<$<BOOL:${MSVC}>:FAMEC_NO_GOTOS>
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
        $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>
    )
else()
    target_compile_options(picodrive_core PRIVATE
        -std=gnu11
        -include "${CMAKE_CURRENT_SOURCE_DIR}/src/pico_sym_prefix.h"
        -fno-strict-aliasing
        -Wno-unused-parameter -Wno-sign-compare -Wno-unused-variable -Wno-missing-field-initializers -Wno-shift-negative-value
        $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>
    )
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
    target_compile_options(rcheevos PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(rcheevos PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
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
    src/storm_archive_arcade.cpp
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
        jni/storm_mega_jni.cpp
        jni/storm_oboe_audio.cpp
        jni/storm_librashader.cpp
        jni/storm_gles3_renderer.cpp
        jni/storm_vulkan_renderer.cpp
        jni/storm_adpf.cpp
        jni/storm_cpu_policy.cpp
    )
endif()

# Target Architecture Definitions for dosbox-pure Dynarec
# ------------------------------------------------------------------------------
if(CMAKE_SIZEOF_VOID_P EQUAL 8)
    if(CMAKE_SYSTEM_PROCESSOR MATCHES "aarch64|arm64|ARM64")
        set(DBP_TARGETCPU_VAL "0x07") # ARMV8LE
    else()
        set(DBP_TARGETCPU_VAL "0x02") # X86_64
    endif()
else()
    if(CMAKE_SYSTEM_PROCESSOR MATCHES "arm|ARM")
        set(DBP_TARGETCPU_VAL "0x05") # ARMV7LE
    else()
        set(DBP_TARGETCPU_VAL "0x01") # X86
    endif()
endif()

# ------------------------------------------------------------------------------
# 1. dosbox-pure static core (MS-DOS, Windows 3x, Windows 9x)
# ------------------------------------------------------------------------------
set(DOSBOX_PURE_SOURCES
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/dosbox_pure_libretro.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/src/storm_teradrive_compiler_shim.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/keyb2joypad.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/callback.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/core_dynrec.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/core_dyn_x86.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/core_full.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/core_normal.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/core_prefetch.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/core_simple.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/cpu.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/flags.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/modrm.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/cpu/paging.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dbp_network.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dbp_serialize.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dosbox.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/cdrom.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/cdrom_image.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_classes.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_devices.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_execute.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_files.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_ioctl.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_keyboard_layout.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_memory.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_misc.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_mscdex.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_programs.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/dos_tables.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drives.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_cache.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_fat.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_iso.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_local.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_memory.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_overlay.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_patch.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_mirror.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_union.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_virtual.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/dos/drive_zip.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/fpu/fpu.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/gui/midi.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/gui/render.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/gui/render_scalers.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/adlib.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/cmos.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/dbopl.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/disney.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/dma.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/gameblaster.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/gus.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/hardware.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/ide.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/iohandler.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/joystick.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/keyboard.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/mame/saa1099.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/mame/sn76496.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/memory.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/mixer.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/mpu401.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/nukedopl3.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/nukedsc55.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/pci_bus.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/pcspeaker.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/pic.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/sblaster.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/serialport/serialdummy.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/serialport/serialport.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/tandy_sound.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/timer.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_attr.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_crtc.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_dac.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_draw.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_gfx.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_memory.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_misc.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_other.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_paradise.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_s3.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_seq.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_tseng.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/vga_xga.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/hardware/voodoo.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/bios.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/bios_disk.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/bios_keyboard.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/ems.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_char.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_memory.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_misc.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_modes.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_pal.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_put_pixel.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_vesa.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_video_state.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/int10_vptable.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/mouse.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/ints/xms.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/misc/cross.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/misc/messages.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/misc/programs.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/misc/setup.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/misc/support.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/shell/shell.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/shell/shell_batch.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/shell/shell_cmds.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src/shell/shell_misc.cpp"
)

add_library(dosbox_pure_core STATIC ${DOSBOX_PURE_SOURCES})
target_include_directories(dosbox_pure_core
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/src"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dosbox-pure/libretro-common/include"
)
target_compile_definitions(dosbox_pure_core PRIVATE
    __LIBRETRO__
    STATIC_LINKING=1
    _HAS_EXCEPTIONS=1
)
if(WIN32)
    target_compile_definitions(dosbox_pure_core PRIVATE WIN32 _WINDOWS)
endif()
if(ANDROID)
    target_compile_definitions(dosbox_pure_core PRIVATE ANDROID)
endif()

if(MSVC)
    target_compile_options(dosbox_pure_core PRIVATE /FIdosbox_pure_prefix.h /EHsc)
else()
    target_compile_options(dosbox_pure_core PRIVATE -include dosbox_pure_prefix.h -fexceptions -Wno-switch -Wno-address-of-packed-member -Wno-psabi -Wno-incompatible-function-pointer-types -Wno-incompatible-pointer-types)
endif()
if(MSVC)
    target_compile_options(dosbox_pure_core PRIVATE /wd4244 /wd4267 /wd4996 /wd4146 /wd4100 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(dosbox_pure_core PRIVATE -Wno-unused-parameter -Wno-sign-compare -Wno-deprecated-declarations $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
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
    target_compile_options(storm_mega_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot> $<$<NOT:$<CONFIG:Debug>>:/Oy>)
else()
    target_compile_options(storm_mega_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer> $<$<NOT:$<CONFIG:Debug>>:-funroll-loops> $<$<NOT:$<CONFIG:Debug>>:-fno-semantic-interposition>)
    if(CMAKE_CXX_COMPILER_ID MATCHES "Clang")
        target_compile_options(storm_mega_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-fvectorize> $<$<NOT:$<CONFIG:Debug>>:-fslp-vectorize>)
    endif()
endif()

if(ANDROID)
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
        foreach(_t storm_zlib storm_zstd storm_lzma storm_libchdr genplusgx_core picodrive_core rcheevos storm_mega_core)
            target_compile_definitions(${_t} PRIVATE ANDROID_ARM_NEON=TRUE)
            target_compile_options(${_t} PRIVATE $<$<NOT:$<CONFIG:Debug>>:-march=armv8-a> $<$<NOT:$<CONFIG:Debug>>:-mtune=cortex-a55>)
            if(CMAKE_C_COMPILER_ID MATCHES "Clang" OR CMAKE_CXX_COMPILER_ID MATCHES "Clang")
                target_compile_options(${_t} PRIVATE $<$<NOT:$<CONFIG:Debug>>:-fvectorize> $<$<NOT:$<CONFIG:Debug>>:-fslp-vectorize>)
            endif()
        endforeach()
    elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "armeabi-v7a")
        foreach(_t storm_zlib storm_zstd storm_lzma storm_libchdr genplusgx_core picodrive_core rcheevos storm_mega_core)
            target_compile_definitions(${_t} PRIVATE _FILE_OFFSET_BITS=64)
            if(CMAKE_C_COMPILER_ID MATCHES "Clang" OR CMAKE_CXX_COMPILER_ID MATCHES "Clang")
                target_compile_options(${_t} PRIVATE $<$<NOT:$<CONFIG:Debug>>:-fvectorize> $<$<NOT:$<CONFIG:Debug>>:-fslp-vectorize>)
            endif()
        endforeach()
    endif()
endif()

target_link_libraries(storm_mega_core PRIVATE genplusgx_core picodrive_core dosbox_pure_core storm_libchdr storm_zlib storm_lzma rcheevos)

if(ANDROID)
    target_link_libraries(storm_mega_core PRIVATE oboe GLESv3 EGL android log dl)
    target_link_options(storm_mega_core PRIVATE "-Wl,-z,max-page-size=16384" $<$<NOT:$<CONFIG:Debug>>:-Wl,-Bsymbolic-functions>)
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
