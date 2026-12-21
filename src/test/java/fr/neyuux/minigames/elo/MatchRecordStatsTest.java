package fr.neyuux.minigames.elo;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.neyuux.minigames.Games;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MatchRecordStatsTest {

    @Test
    void serializesDiamantsMetadataAndPlayerStatsAsJson() {
        UUID playerUuid = UUID.randomUUID();
        MatchRecord record = MatchRecord.builder(
                        Games.DIAMANTS,
                        Collections.singletonList(Collections.singletonList(playerUuid))
                )
                .ranked(true)
                .meta("expeditions_played", 5)
                .meta("expeditions_configured", 5)
                .meta("treasures_claimed", 2)
                .meta("fatal_traps_triggered", Arrays.asList("ARAIGNEE", "BACKROOM", "ARAIGNEE"))
                .meta("total_rounds", 19)
                .meta("total_diamonds_lost", 14)
                .playerStat(playerUuid, "chest_diamonds", 42)
                .playerStat(playerUuid, "diamonds_lost_in_pocket", 7)
                .playerStat(playerUuid, "trap_deaths", 2)
                .playerStat(playerUuid, "total_returns", 3)
                .playerStat(playerUuid, "solo_returns", 1)
                .playerStat(playerUuid, "treasures_claimed", 2)
                .playerStat(playerUuid, "max_pocket_banked", 21)
                .playerStat(playerUuid, "rounds_survived", 16)
                .build();

        String metaJson = record.getMetadataJson();
        assertNotNull(metaJson);
        JsonObject meta = new JsonParser().parse(metaJson).getAsJsonObject();
        assertEquals(5, meta.get("expeditions_played").getAsInt());
        assertEquals(5, meta.get("expeditions_configured").getAsInt());
        assertEquals(2, meta.get("treasures_claimed").getAsInt());
        assertEquals(19, meta.get("total_rounds").getAsInt());
        assertEquals(14, meta.get("total_diamonds_lost").getAsInt());
        JsonArray traps = meta.getAsJsonArray("fatal_traps_triggered");
        assertEquals(3, traps.size());
        assertEquals("ARAIGNEE", traps.get(0).getAsString());
        assertEquals("BACKROOM", traps.get(1).getAsString());
        assertEquals("ARAIGNEE", traps.get(2).getAsString());

        String statsJson = record.getPlayerStatsJson(playerUuid);
        assertNotNull(statsJson);
        JsonObject stats = new JsonParser().parse(statsJson).getAsJsonObject();
        assertEquals(42, stats.get("chest_diamonds").getAsInt());
        assertEquals(7, stats.get("diamonds_lost_in_pocket").getAsInt());
        assertEquals(2, stats.get("trap_deaths").getAsInt());
        assertEquals(3, stats.get("total_returns").getAsInt());
        assertEquals(1, stats.get("solo_returns").getAsInt());
        assertEquals(2, stats.get("treasures_claimed").getAsInt());
        assertEquals(21, stats.get("max_pocket_banked").getAsInt());
        assertEquals(16, stats.get("rounds_survived").getAsInt());
    }

    @Test
    void serializesEmptyFatalTrapsListAsEmptyJsonArray() {
        UUID playerUuid = UUID.randomUUID();
        MatchRecord record = MatchRecord.builder(
                        Games.DIAMANTS,
                        Collections.singletonList(Collections.singletonList(playerUuid))
                )
                .meta("fatal_traps_triggered", Collections.emptyList())
                .build();

        JsonObject meta = new JsonParser().parse(record.getMetadataJson()).getAsJsonObject();
        assertTrue(meta.get("fatal_traps_triggered").isJsonArray());
        assertEquals(0, meta.getAsJsonArray("fatal_traps_triggered").size());
    }
}
