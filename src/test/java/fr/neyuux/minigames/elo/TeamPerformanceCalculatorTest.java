package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.elo.performance_calculator.PerformanceCalculator;
import fr.neyuux.minigames.elo.performance_calculator.TeamPerformanceCalculator;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TeamPerformanceCalculatorTest {

    private final EloConfig config = new EloConfig();
    private final EloCalculator calculator = new EloCalculator(config);

    @Test
    void sizeHandicapMatchesExpectedLog2Values() {
        assertEquals(0.0, TeamPerformanceCalculator.computeSizeMmrHandicap(2, 2, 200.0), 1e-6);
        assertEquals(0.0, TeamPerformanceCalculator.computeSizeMmrHandicap(3, 3, 200.0), 1e-6);
        assertEquals(200.0, TeamPerformanceCalculator.computeSizeMmrHandicap(1, 2, 200.0), 1e-6);
        assertEquals(200.0, TeamPerformanceCalculator.computeSizeMmrHandicap(2, 4, 200.0), 1e-6);
        assertEquals(-200.0, TeamPerformanceCalculator.computeSizeMmrHandicap(2, 1, 200.0), 1e-6);
        assertEquals(317.0, TeamPerformanceCalculator.computeSizeMmrHandicap(1, 3, 200.0), 0.1);
        assertEquals(117.0, TeamPerformanceCalculator.computeSizeMmrHandicap(2, 3, 200.0), 0.1);
    }

    @Test
    void asymmetricOneVsThreeRewardsUnderdogSignificantlyMore() {
        UUID solo = UUID.randomUUID();
        UUID b1 = UUID.randomUUID();
        UUID b2 = UUID.randomUUID();
        UUID b3 = UUID.randomUUID();

        Map<UUID, EloRating> ratings = new LinkedHashMap<>();
        for (UUID u : Arrays.asList(solo, b1, b2, b3)) {
            ratings.put(u, new EloRating(u, "PVPKITS", 800, 800, 1200.0, 15, 5, 0));
        }

        Map<UUID, String> teamIds = new HashMap<>();
        teamIds.put(solo, "RED");
        teamIds.put(b1, "BLUE");
        teamIds.put(b2, "BLUE");
        teamIds.put(b3, "BLUE");

        List<List<UUID>> soloWins = Arrays.asList(
                Collections.singletonList(solo),
                Arrays.asList(b1, b2, b3)
        );
        Map<UUID, Double> perfsSoloWins = TeamPerformanceCalculator.INSTANCE.calculate(soloWins, ratings, teamIds, config);
        assertTrue(perfsSoloWins.get(solo) > 0.80, "Solo underdog winning 1v3 should have perf > 0.80");
        assertEquals(-perfsSoloWins.get(solo), perfsSoloWins.get(b1), 1e-6);

        List<List<UUID>> trioWins = Arrays.asList(
                Arrays.asList(b1, b2, b3),
                Collections.singletonList(solo)
        );
        Map<UUID, Double> perfsTrioWins = TeamPerformanceCalculator.INSTANCE.calculate(trioWins, ratings, teamIds, config);
        assertTrue(perfsTrioWins.get(b1) < 0.20, "Favored trio winning 3v1 should have perf < 0.20");
        assertEquals(-perfsTrioWins.get(b1), perfsTrioWins.get(solo), 1e-6);
    }

    @Test
    void pvpkitsMatchRecordUsesTeamPlacementsAndSkipsPodiums() {
        UUID r1 = UUID.randomUUID();
        UUID r2 = UUID.randomUUID();
        UUID b1 = UUID.randomUUID();
        UUID b2 = UUID.randomUUID();
        UUID g1 = UUID.randomUUID();

        Map<UUID, EloRating> ratings = new LinkedHashMap<>();
        for (UUID u : Arrays.asList(r1, r2, b1, b2, g1)) {
            ratings.put(u, new EloRating(u, "PVPKITS", 500, 500, 1100.0, 10, 2, 0));
        }

        MatchRecord record = MatchRecord.builder(Games.PVPKITS, Arrays.asList(
                Arrays.asList(r1, r2),
                Arrays.asList(b1, b2),
                Collections.singletonList(g1)
        ))
                .teamBased(true)
                .teamId(r1, "RED")
                .teamId(r2, "RED")
                .teamId(b1, "BLUE")
                .teamId(b2, "BLUE")
                .teamId(g1, "GREEN")
                .build();

        assertSame(TeamPerformanceCalculator.INSTANCE, record.resolvePerformanceCalculator());
        assertFalse(Games.PVPKITS.isHasPodiums());
        assertTrue(Games.DIAMANTS.isHasPodiums());

        Map<UUID, EloCalculator.CalculationResult> results = calculator.calculate(record, ratings);
        assertEquals(1, results.get(r1).getPlacement());
        assertEquals(1, results.get(r2).getPlacement());
        assertEquals(2, results.get(b1).getPlacement());
        assertEquals(2, results.get(b2).getPlacement());
        assertEquals(3, results.get(g1).getPlacement());

        for (EloCalculator.CalculationResult res : results.values()) {
            assertEquals(0, res.getAfter().getPodiums());
        }
    }

    @Test
    void customPerformanceCalculatorIsClampedToUnitInterval() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();

        Map<UUID, EloRating> ratings = new LinkedHashMap<>();
        ratings.put(p1, new EloRating(p1, "PVPKITS", 500, 500, 1100.0, 15, 2, 0));
        ratings.put(p2, new EloRating(p2, "PVPKITS", 500, 500, 1100.0, 15, 2, 0));

        PerformanceCalculator extreme = (rec, rat, cfg) -> {
            Map<UUID, Double> map = new HashMap<>();
            map.put(p1, 5.0);
            map.put(p2, -9.0);
            return map;
        };

        MatchRecord record = MatchRecord.builder(Games.PVPKITS, Arrays.asList(
                Collections.singletonList(p1),
                Collections.singletonList(p2)
        )).performanceCalculator(extreme).build();

        Map<UUID, EloCalculator.CalculationResult> results = calculator.calculate(record, ratings);
        assertEquals(1100.0 + config.getKStandard() * 1.0, results.get(p1).getAfter().getHiddenMmr(), 1e-6);
        assertEquals(1100.0 + config.getKStandard() * -1.0, results.get(p2).getAfter().getHiddenMmr(), 1e-6);
    }
}
