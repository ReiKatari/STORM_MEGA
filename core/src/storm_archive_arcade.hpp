#ifndef STORM_ARCHIVE_ARCADE_HPP
#define STORM_ARCHIVE_ARCADE_HPP

#include <cstddef>
#include <cstdint>
#include <cstdio>
#include <string>
#include <vector>

namespace storm {

FILE* storm_fopen_utf8(const char* path, const char* mode);
std::string to_lower_ext(const char* path);
std::string extract_dir_part(const std::string& path);
std::string extract_stem_part(const std::string& path);
bool is_sega_rom_ext(const std::string& ext);
bool is_disc_extension(const std::string& ext);

bool read_file_bytes(const char* path, std::vector<uint8_t>& out);
bool write_file_atomic(const char* path, const void* data, size_t size);

// Atomic STMC-wrapped savestate write/read with 12-byte trailer: "STMC" + len(le32) + crc32(le32)
bool write_stmc_file(const char* path, const void* data, size_t size);
// Returns: 1 = valid (STMC verified or legacy raw), 0 = file missing/unreadable, -1 = STMC CRC/length corruption
int read_stmc_file(const char* path, std::vector<uint8_t>& out);

// Archive extractors (ZIP + MAME arcade 68K/Z80 chip stitcher + 7z via storm_lzma)
bool extract_rom_from_zip(const char* path, std::vector<uint8_t>& out, std::string& out_name,
                          std::vector<uint8_t>* out_aux_rom = nullptr);
bool extract_rom_from_zip_buffer(const uint8_t* zip_data, size_t zip_size, const char* hint_path,
                                 std::vector<uint8_t>& out, std::string& out_name,
                                 std::vector<uint8_t>* out_aux_rom = nullptr);
bool extract_rom_from_7z(const char* path, std::vector<uint8_t>& out, std::string& out_name,
                         std::vector<uint8_t>* out_aux_rom = nullptr);
bool extract_rom_from_7z_buffer(const uint8_t* data, size_t size, const char* hint_path,
                                std::vector<uint8_t>& out, std::string& out_name,
                                std::vector<uint8_t>* out_aux_rom = nullptr);

// Sega CD / Mega-CD disc inspection (.chd hunk 0, .cue track 1, .iso, .m3u)
bool read_disc_boot_header(const char* path, std::vector<uint8_t>& out_header, uint64_t* out_file_size);
std::vector<std::string> parse_m3u_disc_paths(const char* m3u_path);

// Initialize RetroAchievements cdreader (libchdr for .chd + default cdreader for .cue/.iso)
void ensure_ra_cdreader_initialized();

// Hardware signature helpers for Beena (ARM7TDMI) & TeraDrive (x86 FAT12 floppy)
bool is_beena_arm7_rom(const uint8_t* data, size_t size);
bool is_teradrive_dos_floppy(const uint8_t* data, size_t size);

} // namespace storm

#endif // STORM_ARCHIVE_ARCADE_HPP
