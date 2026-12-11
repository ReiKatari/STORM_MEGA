using System;
using System.Collections.Generic;
using System.IO;

namespace StormMega.Core.Configuration;

public static class ArcadeTitleResolver
{
    private static readonly Dictionary<string, string> s_titles = new(StringComparer.OrdinalIgnoreCase)
    {
        ["astrofl"] = "Astro Flash",
        ["bloxeed"] = "Bloxeed",
        ["bloxeedc"] = "Bloxeed",
        ["borench"] = "Borench",
        ["columns"] = "Columns",
        ["columns2"] = "Columns II: The Voyage Through Time",
        ["columns2j"] = "Columns II: The Voyage Through Time",
        ["columnsj"] = "Columns",
        ["fantzn2"] = "Fantasy Zone II: The Tears of Opa-Opa",
        ["fantzn2x"] = "Fantasy Zone II: The Tears of Opa-Opa",
        ["hangonjr"] = "Hang-On Jr.",
        ["ichidant"] = "Puzzle & Action: Ichidant-R",
        ["megano"] = "Megumi Rescue",
        ["megumi"] = "Megumi Rescue",
        ["mp_bio"] = "Bio-Hazard Battle",
        ["mp_col3"] = "Columns III: Revenge of Columns",
        ["mp_gaxe2"] = "Golden Axe II",
        ["mp_gslam"] = "Grand Slam",
        ["mp_gunhe"] = "Gunstar Heroes",
        ["mp_mazin"] = "Mazin Wars",
        ["mp_shnb3"] = "Shinobi III: Return of the Ninja Master",
        ["mp_soni2"] = "Sonic the Hedgehog 2",
        ["mp_sonic"] = "Sonic the Hedgehog",
        ["mp_sor2"] = "Streets of Rage 2",
        ["mp_twc"] = "Tecmo World Cup",
        ["mt_aftrb"] = "After Burner",
        ["mt_alien"] = "Alien Storm",
        ["mt_altrb"] = "Altered Beast",
        ["mt_arrow"] = "Arrow Flash",
        ["mt_astro"] = "Astro Warrior",
        ["mt_bbros"] = "Bonanza Bros.",
        ["mt_cols"] = "Columns",
        ["mt_crack"] = "Crack Down",
        ["mt_eswat"] = "ESWAT: City Under Siege",
        ["mt_fshrk"] = "Fire Shark",
        ["mt_gaxe"] = "Golden Axe",
        ["mt_gaxe2"] = "Golden Axe II",
        ["mt_ggolf"] = "Great Golf",
        ["mt_gng"] = "Ghouls'n Ghosts",
        ["mt_gsocr"] = "Great Soccer",
        ["mt_kcham"] = "Kid Chameleon",
        ["mt_lastb"] = "Last Battle",
        ["mt_mwalk"] = "Michael Jackson's Moonwalker",
        ["mt_mystd"] = "Mystic Defender",
        ["mt_outdu"] = "OutRun",
        ["mt_parlg"] = "Arnold Palmer Tournament Golf",
        ["mt_revsh"] = "The Revenge of Shinobi",
        ["mt_shang"] = "Super Hang-On",
        ["mt_shar2"] = "Space Harrier II",
        ["mt_shnbi"] = "Shinobi",
        ["mt_smgp"] = "Super Monaco GP",
        ["mt_soni2"] = "Sonic the Hedgehog 2",
        ["mt_sonic"] = "Sonic the Hedgehog",
        ["mt_sor"] = "Streets of Rage",
        ["mt_spman"] = "Spider-Man vs. The Kingpin",
        ["mt_srage"] = "Streets of Rage",
        ["mt_stf"] = "Super Thunder Blade",
        ["mt_tfor2"] = "Thunder Force II",
        ["mt_tgolf"] = "Arnold Palmer Tournament Golf",
        ["mt_tlbba"] = "Tommy Lasorda Baseball",
        ["mt_wcsoc"] = "World Championship Soccer",
        ["mt_wwar"] = "Wrestle War",
        ["opaopa"] = "Opa Opa",
        ["poto"] = "PotoPoto",
        ["potopoto"] = "PotoPoto",
        ["puyo"] = "Puyo Puyo",
        ["puyopuy2"] = "Puyo Puyo 2",
        ["puyopuyo"] = "Puyo Puyo",
        ["ribbit"] = "Ribbit!",
        ["ridleofp"] = "Riddle of Pythagoras",
        ["rinryoku"] = "Riddle of Pythagoras",
        ["slapshtr"] = "Slap Shooter",
        ["stackcol"] = "Stack Columns",
        ["stkclmns"] = "Stack Columns",
        ["tantr"] = "Puzzle & Action: Tant-R",
        ["tetrisse"] = "Tetris (Sega System E)",
        ["tfrceac"] = "Thunder Force AC",
        ["tfrceacj"] = "Thunder Force AC",
        ["thunderf"] = "Thunder Force AC",
        ["transfrm"] = "Transformer",
        ["twinsqua"] = "Twin Squash",
        ["wakuwak7"] = "Waku Waku 7",
        ["wmatch"] = "Wrestle War",
        ["zunkyou"] = "Zunzunkyou no Yabou",
    };

    public static string? ResolveOrNull(string? fileNameOrStem)
    {
        if (string.IsNullOrWhiteSpace(fileNameOrStem)) return null;
        string stem = Path.GetFileNameWithoutExtension(fileNameOrStem).Trim();
        if (stem.Length == 0) return null;
        if (s_titles.TryGetValue(stem, out string? exact)) return exact;
        int cut = stem.IndexOfAny(['(', '[']);
        if (cut > 0)
        {
            string baseStem = stem[..cut].Trim();
            if (baseStem.Length > 0 && s_titles.TryGetValue(baseStem, out string? mapped)) return mapped;
        }
        return null;
    }
}
