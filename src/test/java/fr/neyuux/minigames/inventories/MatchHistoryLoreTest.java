package fr.neyuux.minigames.inventories;

import fr.neyuux.minigames.Games;
import org.bukkit.DyeColor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MatchHistoryLoreTest {

    @Test
    void gamesExposeExpectedColors() {
        assertEquals(DyeColor.LIME, Games.DIAMANTS.getColor());
        assertEquals(DyeColor.ORANGE, Games.NONE.getColor());
    }

    @Test
    void diamantsPlayerStatsLoreContainsOnlyPlayerStats() {
        String statsJson = "{"
                + "\"chest_diamonds\":42,"
                + "\"treasures_claimed\":2,"
                + "\"diamonds_lost_in_pocket\":7,"
                + "\"max_pocket_banked\":21,"
                + "\"total_returns\":3,"
                + "\"solo_returns\":1,"
                + "\"trap_deaths\":2,"
                + "\"rounds_survived\":16,"
                + "\"expeditions_played\":3,"
                + "\"fatal_traps_triggered\":[\"ARAIGNEE\"]"
                + "}";

        List<String> lines = MatchHistoryInv.buildPlayerStatsLore("DIAMANTS", statsJson);

        assertTrue(lines.stream().anyMatch(l -> l.contains("Diamants en coffre") && l.contains("42")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Trésors récupérés") && l.contains("2")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Diamants perdus") && l.contains("7")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Meilleur retour") && l.contains("21")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Retours") && l.contains("3") && l.contains("1") && l.contains("solo")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Morts sur piège") && l.contains("2")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Manches survécues") && l.contains("16")));

        // Aucune metadata de partie ne doit apparaître sur les têtes de joueurs
        assertFalse(lines.stream().anyMatch(l -> l.contains("Expéditions")));
        assertFalse(lines.stream().anyMatch(l -> l.contains("Calamités")));
        assertFalse(lines.stream().anyMatch(l -> l.contains("Manches jouées")));
    }

    @Test
    void diamantsMetadataLoreHidesStandardFiveOfFiveAndShowsDetails() {
        String standardMeta = "{"
                + "\"expeditions_played\":5,"
                + "\"expeditions_configured\":5,"
                + "\"total_rounds\":19,"
                + "\"treasures_claimed\":2,"
                + "\"total_diamonds_lost\":14,"
                + "\"fatal_traps_triggered\":[\"ARAIGNEE\",\"BACKROOM\"]"
                + "}";

        List<String> detailLines = MatchHistoryInv.buildMatchMetadataLore("DIAMANTS", standardMeta, true);

        assertFalse(detailLines.stream().anyMatch(l -> l.contains("Expéditions")));
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Manches jouées") && l.contains("19")));
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Trésors récupérés") && l.contains("2")));
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Diamants perdus") && l.contains("14")));
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Calamités") && l.contains("ARAIGNEE") && l.contains("BACKROOM")));

        List<String> listLines = MatchHistoryInv.buildMatchMetadataLore("DIAMANTS", standardMeta, false);
        assertFalse(listLines.stream().anyMatch(l -> l.contains("Expéditions")));
        assertFalse(listLines.stream().anyMatch(l -> l.contains("Manches jouées")));
        assertFalse(listLines.stream().anyMatch(l -> l.contains("Diamants perdus")));
        assertTrue(listLines.stream().anyMatch(l -> l.contains("Trésors (partie)") && l.contains("2")));
    }

    @Test
    void diamantsMetadataLoreShowsCustomExpeditionsAndEmptyCalamities() {
        String shortGameMeta = "{"
                + "\"expeditions_played\":3,"
                + "\"expeditions_configured\":5,"
                + "\"fatal_traps_triggered\":[]"
                + "}";

        List<String> shortLines = MatchHistoryInv.buildMatchMetadataLore("DIAMANTS", shortGameMeta, true);
        assertTrue(shortLines.stream().anyMatch(l -> l.contains("Expéditions") && l.contains("3/5")));
        assertTrue(shortLines.stream().anyMatch(l -> l.contains("Calamités") && l.contains("Aucune")));

        String sevenGameMeta = "{"
                + "\"expeditions_played\":7,"
                + "\"expeditions_configured\":7,"
                + "\"fatal_traps_triggered\":[]"
                + "}";

        List<String> sevenLines = MatchHistoryInv.buildMatchMetadataLore("DIAMANTS", sevenGameMeta, true);
        assertTrue(sevenLines.stream().anyMatch(l -> l.contains("Expéditions") && l.contains("7/7")));
        assertTrue(sevenLines.stream().anyMatch(l -> l.contains("Calamités") && l.contains("Aucune")));

        List<String> listLines = MatchHistoryInv.buildMatchMetadataLore("DIAMANTS", sevenGameMeta, false);
        assertTrue(listLines.stream().anyMatch(l -> l.contains("Expéditions") && l.contains("7/7")));
        assertFalse(listLines.stream().anyMatch(l -> l.contains("Calamités")));
    }

    @Test
    void genericFallbackWorksForFutureMiniGames() {
        String statsJson = "{\"kills\":5,\"best_streak\":3}";
        String metaJson = "{\"map_name\":\"Canyon\",\"modifiers\":[\"LOW_GRAV\",\"FAST\"]}";

        List<String> playerLines = MatchHistoryInv.buildPlayerStatsLore("SKYWAR", statsJson);
        assertTrue(playerLines.stream().anyMatch(l -> l.contains("Kills") && l.contains("5")));
        assertTrue(playerLines.stream().anyMatch(l -> l.contains("Best streak") && l.contains("3")));

        List<String> metaDetailLines = MatchHistoryInv.buildMatchMetadataLore("SKYWAR", metaJson, true);
        assertTrue(metaDetailLines.stream().anyMatch(l -> l.contains("Map name") && l.contains("Canyon")));
        assertTrue(metaDetailLines.stream().anyMatch(l -> l.contains("Modifiers") && l.contains("LOW_GRAV, FAST")));

        List<String> metaListLines = MatchHistoryInv.buildMatchMetadataLore("SKYWAR", metaJson, false);
        assertTrue(metaListLines.isEmpty());
    }

    @Test
    void handlesJsonNullMalformedAndUnexpectedTypesSafely() {
        String weirdStats = "{"
                + "\"chest_diamonds\":null,"
                + "\"treasures_claimed\":\"not_a_number\","
                + "\"diamonds_lost_in_pocket\":{\"bad\":true},"
                + "\"total_returns\":3,"
                + "\"solo_returns\":null"
                + "}";

        List<String> lines = MatchHistoryInv.buildPlayerStatsLore("DIAMANTS", weirdStats);
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("Retours") && lines.get(0).contains("3"));
        assertFalse(lines.get(0).contains("solo"));

        String weirdMeta = "{"
                + "\"expeditions_played\":null,"
                + "\"treasures_claimed\":\"oops\","
                + "\"fatal_traps_triggered\":[\"ARAIGNEE\", null, {\"x\":1}, \"BACKROOM\"]"
                + "}";
        List<String> metaLines = MatchHistoryInv.buildMatchMetadataLore("DIAMANTS", weirdMeta, true);
        assertEquals(1, metaLines.size());
        assertTrue(metaLines.get(0).contains("ARAIGNEE") && metaLines.get(0).contains("BACKROOM"));

        assertTrue(MatchHistoryInv.buildPlayerStatsLore("DIAMANTS", "{invalid-json").isEmpty());
        assertTrue(MatchHistoryInv.buildMatchMetadataLore("DIAMANTS", null, true).isEmpty());
        assertEquals("1m 05s", MatchHistoryInv.formatDuration(65));
        assertEquals("0s", MatchHistoryInv.formatDuration(-5));
        assertEquals("§6§l#1", MatchHistoryInv.formatPlaceTag(1));
        assertEquals("§e#5", MatchHistoryInv.formatPlaceTag(5));
    }

    @Test
    void pvpkitsPlayerStatsLoreFormatsAllStatsCleanly() {
        String statsJson = "{"
                + "\"kit\":\"TOAD\","
                + "\"kills\":4,"
                + "\"deaths\":1,"
                + "\"damage_dealt\":52.5,"
                + "\"cs_uses\":1,"
                + "\"survived\":true"
                + "}";

        List<String> lines = MatchHistoryInv.buildPlayerStatsLore("PVPKITS", statsJson);

        assertTrue(lines.stream().anyMatch(l -> l.contains("Kit") && l.contains("§2§lo")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Kills") && l.contains("4")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Morts") && l.contains("1")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Dégâts infligés") && l.contains("52.5")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Utilisations C.S.") && l.contains("1")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Statut") && l.contains("Survivant")));

        String deadStatsJson = "{"
                + "\"kit\":\"NONE\","
                + "\"kills\":0,"
                + "\"deaths\":1,"
                + "\"damage_dealt\":10.0,"
                + "\"cs_uses\":0,"
                + "\"survived\":false"
                + "}";
        List<String> deadLines = MatchHistoryInv.buildPlayerStatsLore("PVPKITS", deadStatsJson);
        assertTrue(deadLines.stream().anyMatch(l -> l.contains("Kit") && l.contains("Aucun")));
        assertTrue(deadLines.stream().anyMatch(l -> l.contains("Dégâts infligés") && l.contains("10") && !l.contains("10.0")));
        assertTrue(deadLines.stream().anyMatch(l -> l.contains("Statut") && l.contains("Éliminé")));
    }

    @Test
    void pvpkitsMetadataLoreHidesDefaultsInListAndShowsAllInDetail() {
        String defaultMeta = "{"
                + "\"winning_team\":\"RED\","
                + "\"strength_pct\":25.0,"
                + "\"hide_kits\":false,"
                + "\"total_kills\":8"
                + "}";

        List<String> detailLines = MatchHistoryInv.buildMatchMetadataLore("PVPKITS", defaultMeta, true);
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Équipe gagnante") && l.contains("Rouge")));
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Kills totaux") && l.contains("8")));
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Force") && l.contains("25%")));
        assertTrue(detailLines.stream().anyMatch(l -> l.contains("Kits cachés") && l.contains("Non")));

        List<String> listLines = MatchHistoryInv.buildMatchMetadataLore("PVPKITS", defaultMeta, false);
        assertFalse(listLines.stream().anyMatch(l -> l.contains("Équipe gagnante")));
        assertFalse(listLines.stream().anyMatch(l -> l.contains("Force")));
        assertFalse(listLines.stream().anyMatch(l -> l.contains("Kits cachés")));
        assertTrue(listLines.stream().anyMatch(l -> l.contains("Kills (partie)") && l.contains("8")));

        String customMeta = "{"
                + "\"winning_team\":\"DRAW\","
                + "\"strength_pct\":40.5,"
                + "\"hide_kits\":true,"
                + "\"total_kills\":12"
                + "}";
        List<String> customDetail = MatchHistoryInv.buildMatchMetadataLore("PVPKITS", customMeta, true);
        assertTrue(customDetail.stream().anyMatch(l -> l.contains("Vainqueur") && l.contains("Égalité")));
        assertTrue(customDetail.stream().anyMatch(l -> l.contains("Force") && l.contains("40.5%")));
        assertTrue(customDetail.stream().anyMatch(l -> l.contains("Kits cachés") && l.contains("Oui")));

        List<String> customList = MatchHistoryInv.buildMatchMetadataLore("PVPKITS", customMeta, false);
        assertTrue(customList.stream().anyMatch(l -> l.contains("Force") && l.contains("40.5%")));
        assertTrue(customList.stream().anyMatch(l -> l.contains("Kits cachés") && l.contains("Oui")));
        assertTrue(customList.stream().anyMatch(l -> l.contains("Kills (partie)") && l.contains("12")));
    }

    @Test
    void pvpkitsTeamFormattingAndMalformedJsonSafety() {
        assertEquals(DyeColor.RED, Games.PVPKITS.getColor());
        assertFalse(Games.PVPKITS.isHasPodiums());
        assertEquals("§4Rouge", MatchHistoryInv.formatTeamId("PVPKITS", "RED"));
        assertEquals("§8Gris Foncé", MatchHistoryInv.formatTeamId("PVPKITS", "DARK_GRAY"));
        assertEquals("§eCUSTOM", MatchHistoryInv.formatTeamId("PVPKITS", "CUSTOM"));
        assertEquals("§eRED", MatchHistoryInv.formatTeamId("DIAMANTS", "RED"));

        String weirdStats = "{"
                + "\"kit\":123,"
                + "\"kills\":\"abc\","
                + "\"deaths\":null,"
                + "\"damage_dealt\":\"bad\","
                + "\"cs_uses\":false,"
                + "\"survived\":\"yes\""
                + "}";
        assertTrue(MatchHistoryInv.buildPlayerStatsLore("PVPKITS", weirdStats).isEmpty());

        String weirdMeta = "{"
                + "\"winning_team\":null,"
                + "\"strength_pct\":\"bad\","
                + "\"hide_kits\":1,"
                + "\"total_kills\":\"oops\""
                + "}";
        assertTrue(MatchHistoryInv.buildMatchMetadataLore("PVPKITS", weirdMeta, true).isEmpty());
    }
}
