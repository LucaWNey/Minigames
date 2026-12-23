package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.database.repositories.RatingRepository;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class EloCalculatorTest {

    private final EloConfig config = new EloConfig();
    private final EloCalculator calculator = new EloCalculator(config);

    @Test
    void lessThanTwoPlayersReturnsEmptyMap() {
        UUID p1 = UUID.randomUUID();
        Map<UUID, EloRating> ratings = Collections.singletonMap(p1, EloRating.createDefault(p1, "DIAMANTS", config));
        List<List<UUID>> ranking = Collections.singletonList(Collections.singletonList(p1));

        Map<UUID, EloCalculator.CalculationResult> results = calculator.calculate("DIAMANTS", ranking, ratings, null, false);
        assertTrue(results.isEmpty());
    }

    @Test
    void oneVsOneUpdatesWinnerLoserAndRespectsZeroFloor() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();

        Map<UUID, EloRating> ratings = new LinkedHashMap<>();
        ratings.put(p1, EloRating.createDefault(p1, "DIAMANTS", config));
        ratings.put(p2, EloRating.createDefault(p2, "DIAMANTS", config));

        List<List<UUID>> ranking = Arrays.asList(
                Collections.singletonList(p1),
                Collections.singletonList(p2)
        );

        Map<UUID, EloCalculator.CalculationResult> results = calculator.calculate("DIAMANTS", ranking, ratings, null, false);
        assertEquals(2, results.size());

        EloCalculator.CalculationResult winRes = results.get(p1);
        assertEquals(1, winRes.getPlacement());
        assertTrue(winRes.getPointsDelta() > 0);
        assertTrue(winRes.getAfter().getHiddenMmr() > winRes.getBefore().getHiddenMmr());
        assertEquals(winRes.getAfter().getRankPoints(), winRes.getAfter().getPeakPoints());
        assertEquals(1, winRes.getAfter().getGamesPlayed());
        assertEquals(1, winRes.getAfter().getWins());
        assertEquals(1, winRes.getAfter().getPodiums());

        EloCalculator.CalculationResult lossRes = results.get(p2);
        assertEquals(2, lossRes.getPlacement());
        assertEquals(0, lossRes.getAfter().getRankPoints());
        assertEquals(0, lossRes.getPointsDelta());
        assertTrue(lossRes.getAfter().getHiddenMmr() < lossRes.getBefore().getHiddenMmr());
        assertEquals(1, lossRes.getAfter().getGamesPlayed());
        assertEquals(0, lossRes.getAfter().getWins());
        assertEquals(1, lossRes.getAfter().getPodiums()); // top 3
    }

    @Test
    void exactTieAtEqualMmrProducesZeroDelta() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();

        Map<UUID, EloRating> ratings = new LinkedHashMap<>();
        ratings.put(p1, new EloRating(p1, "DIAMANTS", 500, 500, 1200.0, 12, 3, 7));
        ratings.put(p2, new EloRating(p2, "DIAMANTS", 500, 500, 1200.0, 12, 3, 7));

        List<List<UUID>> ranking = Collections.singletonList(Arrays.asList(p1, p2));
        Map<UUID, EloCalculator.CalculationResult> results = calculator.calculate("DIAMANTS", ranking, ratings, null, false);

        assertEquals(0, results.get(p1).getPointsDelta());
        assertEquals(0, results.get(p2).getPointsDelta());
        assertEquals(1200.0, results.get(p1).getAfter().getHiddenMmr(), 1e-6);
        assertEquals(1200.0, results.get(p2).getAfter().getHiddenMmr(), 1e-6);
    }

    @Test
    void freeForAllWithMidTieAssignsCorrectPlacementsAndPodiums() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID p3 = UUID.randomUUID();
        UUID p4 = UUID.randomUUID();

        Map<UUID, EloRating> ratings = new LinkedHashMap<>();
        for (UUID id : Arrays.asList(p1, p2, p3, p4)) {
            ratings.put(id, new EloRating(id, "DIAMANTS", 400, 400, 1100.0, 5, 1, 2));
        }

        List<List<UUID>> ranking = Arrays.asList(
                Collections.singletonList(p1),
                Arrays.asList(p2, p3),
                Collections.singletonList(p4)
        );

        Map<UUID, EloCalculator.CalculationResult> results = calculator.calculate("DIAMANTS", ranking, ratings, null, false);
        assertEquals(1, results.get(p1).getPlacement());
        assertEquals(2, results.get(p2).getPlacement());
        assertEquals(2, results.get(p3).getPlacement());
        assertEquals(4, results.get(p4).getPlacement());

        assertEquals(3, results.get(p2).getAfter().getPodiums());
        assertEquals(3, results.get(p3).getAfter().getPodiums());
        assertEquals(2, results.get(p4).getAfter().getPodiums()); // 4e place != podium
    }

    @Test
    void teamBasedCalculationIgnoresTeammatesAndUsesTeamAverageMmr() {
        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();
        UUID b1 = UUID.randomUUID();
        UUID b2 = UUID.randomUUID();

        Map<UUID, EloRating> ratings = new LinkedHashMap<>();
        ratings.put(a1, new EloRating(a1, "DIAMANTS", 600, 600, 1000.0, 15, 5, 8));
        ratings.put(a2, new EloRating(a2, "DIAMANTS", 600, 600, 1400.0, 15, 5, 8)); // avg team A = 1200
        ratings.put(b1, new EloRating(b1, "DIAMANTS", 600, 600, 1200.0, 15, 5, 8));
        ratings.put(b2, new EloRating(b2, "DIAMANTS", 600, 600, 1200.0, 15, 5, 8)); // avg team B = 1200

        Map<UUID, String> teamIds = new HashMap<>();
        teamIds.put(a1, "A");
        teamIds.put(a2, "A");
        teamIds.put(b1, "B");
        teamIds.put(b2, "B");

        List<List<UUID>> ranking = Arrays.asList(Arrays.asList(a1, a2), Arrays.asList(b1, b2));
        Map<UUID, EloCalculator.CalculationResult> results = calculator.calculate("DIAMANTS", ranking, ratings, teamIds, true);

        // Les deux coéquipiers ont eu exactement la même performance et le même MMR effectif d'équipe => même delta MMR
        double mmrDeltaA1 = results.get(a1).getAfter().getHiddenMmr() - 1000.0;
        double mmrDeltaA2 = results.get(a2).getAfter().getHiddenMmr() - 1400.0;
        assertEquals(mmrDeltaA1, mmrDeltaA2, 1e-6);
        assertEquals(1, results.get(a1).getPlacement());
        assertEquals(1, results.get(a2).getPlacement());
        assertEquals(2, results.get(b1).getPlacement());
    }

    @Test
    void dynamicTiersResolveTheOneParagonTiesAndCutoff() {
        List<RatingRepository.HighRankCandidate> candidates = new ArrayList<>();
        // Min high-rank = 2800 + 100 = 2900
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        UUID u3 = UUID.randomUUID();
        UUID u4 = UUID.randomUUID();
        UUID u5 = UUID.randomUUID();
        UUID u6 = UUID.randomUUID();
        UUID u7 = UUID.randomUUID();
        UUID u8 = UUID.randomUUID();
        UUID u9 = UUID.randomUUID();
        UUID uBelow = UUID.randomUUID();

        // Deux #1 ex-aequo -> THE_ONE
        candidates.add(new RatingRepository.HighRankCandidate(u1, 3500, 2200));
        candidates.add(new RatingRepository.HighRankCandidate(u2, 3500, 2150));
        // 5 slots Paragon + 1 ex-aequo sur le 5e slot (3000) -> 6 joueurs Paragon
        candidates.add(new RatingRepository.HighRankCandidate(u3, 3300, 2000));
        candidates.add(new RatingRepository.HighRankCandidate(u4, 3200, 2000));
        candidates.add(new RatingRepository.HighRankCandidate(u5, 3100, 2000));
        candidates.add(new RatingRepository.HighRankCandidate(u6, 3050, 2000));
        candidates.add(new RatingRepository.HighRankCandidate(u7, 3000, 2000));
        candidates.add(new RatingRepository.HighRankCandidate(u8, 3000, 1990));
        // Hors top Paragon
        candidates.add(new RatingRepository.HighRankCandidate(u9, 2950, 1950));
        // Sous le seuil (2899)
        candidates.add(new RatingRepository.HighRankCandidate(uBelow, 2899, 1950));

        Map<UUID, RankTier> tiers = calculator.resolveDynamicTiers(candidates);
        assertEquals(RankTier.THE_ONE, tiers.get(u1));
        assertEquals(RankTier.THE_ONE, tiers.get(u2));
        assertEquals(RankTier.PARAGON, tiers.get(u3));
        assertEquals(RankTier.PARAGON, tiers.get(u7));
        assertEquals(RankTier.PARAGON, tiers.get(u8));
        assertNull(tiers.get(u9));
        assertNull(tiers.get(uBelow));
    }

    @Test
    void simulateMatchesComputeReferenceMmrAndLpDelta() {
        double refMmr = calculator.computeReferenceMmr(800);
        assertEquals(config.getMmrRefBase() + 800 * config.getMmrRefPerLp(), refMmr, 1e-6);

        EloCalculator.SimulationResult sim = calculator.simulate("DIAMANTS", 0.5, 6, null, 800, 1100.0);
        assertEquals(800, sim.getPointsBefore().intValue());
        assertEquals(800 + sim.getLpDelta(), sim.getPointsAfter().intValue());
        assertTrue(sim.getLpDelta() > 0);
        assertEquals(1100.0 + sim.getMmrDelta(), sim.getMmrAfter(), 1e-6);
    }

    @Test
    void deduplicatesAndIgnoresNullUuidsWithoutShiftingPlacements() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        Map<UUID, EloRating> ratings = new HashMap<>();
        ratings.put(a, EloRating.createDefault(a, "DIAMANTS", config));
        ratings.put(b, EloRating.createDefault(b, "DIAMANTS", config));
        ratings.put(c, EloRating.createDefault(c, "DIAMANTS", config));

        List<List<UUID>> ranking = Arrays.asList(
                Arrays.asList(a, null, a),
                Collections.singletonList(b),
                Collections.singletonList(c)
        );

        Map<UUID, EloCalculator.CalculationResult> results =
                calculator.calculate("DIAMANTS", ranking, ratings, Collections.emptyMap(), false);

        assertEquals(3, results.size());
        assertEquals(1, results.get(a).getPlacement());
        assertEquals(2, results.get(b).getPlacement());
        assertEquals(3, results.get(c).getPlacement());
    }

    @Test
    void defaultConfigMatchesApprovedValues() {
        assertEquals(120, config.getMaxWinLp());
        assertEquals(75, config.getMaxLossLp());
        assertEquals(6, config.getDefaultReferencePlayers());
    }
}
