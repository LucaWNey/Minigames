package fr.neyuux.minigames.elo.performance_calculator;

import fr.neyuux.minigames.elo.EloCalculator;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.EloRating;
import fr.neyuux.minigames.elo.MatchRecord;

import java.util.*;

/**
 * Calculateur de performance FFA (pairwise joueur contre joueur).
 */
public class FfaPerformanceCalculator implements PerformanceCalculator {

    public static final FfaPerformanceCalculator INSTANCE = new FfaPerformanceCalculator();

    @Override
    public Map<UUID, Double> calculate(MatchRecord record, Map<UUID, EloRating> currentRatings, EloConfig config) {
        return calculate(record.getRanking(), currentRatings, config);
    }

    public Map<UUID, Double> calculate(
            List<List<UUID>> ranking,
            Map<UUID, EloRating> currentRatings,
            EloConfig config
    ) {
        Map<UUID, Integer> placements = EloCalculator.computePlacements(ranking, null, false);
        List<UUID> allPlayers = new ArrayList<>(placements.keySet());
        Map<UUID, Double> perfs = new LinkedHashMap<>();

        if (allPlayers.size() < 2) {
            return perfs;
        }

        for (UUID uuid : allPlayers) {
            EloRating rating = currentRatings.get(uuid);
            if (rating == null) continue;

            int myPlace = placements.get(uuid);
            double myMmr = rating.getHiddenMmr();

            double sumDelta = 0.0;
            int opponentCount = 0;

            for (UUID other : allPlayers) {
                if (uuid.equals(other)) continue;

                EloRating otherRating = currentRatings.get(other);
                double otherMmr = (otherRating != null) ? otherRating.getHiddenMmr() : config.getStartHiddenMmr();
                int otherPlace = placements.get(other);

                double actualScore;
                if (myPlace < otherPlace) {
                    actualScore = 1.0;
                } else if (myPlace == otherPlace) {
                    actualScore = 0.5;
                } else {
                    actualScore = 0.0;
                }

                double expectedScore = 1.0 / (1.0 + Math.pow(10.0, (otherMmr - myMmr) / config.getEloScale()));
                sumDelta += (actualScore - expectedScore);
                opponentCount++;
            }

            double perf = (opponentCount > 0) ? (sumDelta / opponentCount) : 0.0;
            perfs.put(uuid, perf);
        }

        return perfs;
    }
}
