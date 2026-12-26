// Generated per emulator by the STORM Rust migration generator.
// Do not put secrets or personal tokens in this file.

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[allow(dead_code)]
pub enum AbiKind {
    Standard,
    Saturn,
    Spectrum,
    Windos,
    StormDs,
    Libretro3ds,
}

#[derive(Debug, Clone, Copy)]
#[allow(dead_code)]
pub struct EmulatorSpec {
    pub abi_kind: AbiKind,
    pub app_name: &'static str,
    pub slug: &'static str,
    pub gh_repo: &'static str,
    pub sgw_slug: &'static str,
    pub dll_name: &'static str,
    pub companion_dlls: &'static [&'static str],
    pub symbol_prefix: &'static str,
    pub platforms: &'static [&'static str],
    pub sgw_platform_ids: &'static [u32],
    pub libretro_systems: &'static [&'static str],
    pub rom_extensions: &'static [&'static str],
    pub has_dual_screen: bool,
    pub has_touch: bool,
    pub has_lightgun: bool,
    pub has_mic: bool,
    pub has_nfc: bool,
    pub has_disc_swap: bool,
    pub has_rumble: bool,
    pub has_vmu: bool,
    pub has_keyboard: bool,
    pub has_12key: bool,
    pub has_turbo: bool,
    pub has_lid_close: bool,
    pub default_aspect: &'static str,
    pub buttons_spec_json: &'static str,
}

pub const APP_NAME: &str = "STORM MEGA";
pub const SLUG: &str = "MEGA";
pub const GH_REPO: &str = "STORM_MEGA";
pub const SGW_SLUG: &str = "STORM_MEGA";

pub const SPEC: EmulatorSpec = EmulatorSpec {
    abi_kind: AbiKind::Standard,
    app_name: "STORM MEGA",
    slug: "MEGA",
    gh_repo: "STORM_MEGA",
    sgw_slug: "STORM_MEGA",
    dll_name: "storm_mega_core.dll",
    companion_dlls: &[],
    symbol_prefix: "storm_mega",
    platforms: &["Mega Drive", "Genesis", "Sega CD", "32X", "Master System", "Game Gear", "SG-1000", "Pico"],
    sgw_platform_ids: &[229, 608, 241, 258, 235, 224, 234, 228, 248, 249, 247, 243, 518, 547, 256, 257, 548, 549],
    libretro_systems: &["Sega_-_Mega_Drive_-_Genesis", "Sega_-_Mega-CD_-_Sega_CD", "Sega_-_32X", "Sega_-_Master_System_-_Mark_III", "Sega_-_Game_Gear", "Sega_-_SG-1000", "Sega_-_PICO"],
    rom_extensions: &["md", "gen", "bin", "smd", "sms", "gg", "sg", "32x", "cue", "chd", "m3u", "iso", "zip", "7z"],
    has_dual_screen: false,
    has_touch: false,
    has_lightgun: true,
    has_mic: false,
    has_nfc: false,
    has_disc_swap: true,
    has_rumble: false,
    has_vmu: false,
    has_keyboard: true,
    has_12key: false,
    has_turbo: false,
    has_lid_close: false,
    default_aspect: "4:3",
    buttons_spec_json: r#"{"short_name": "MEGA", "buttons": ["UP", "DOWN", "LEFT", "RIGHT", "MODE", "START", "A", "B", "C", "X", "Y", "Z"], "has_turbo": false, "has_keypad": false, "has_dual_screen": false, "has_vmu": false}"#,
};
