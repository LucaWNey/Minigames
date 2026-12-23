package fr.neyuux.minigames.elo.performance_calculator;

import fr.neyuux.minigames.elo.EloCalculator;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.EloRating;
import fr.neyuux.minigames.elo.MatchRecord;

import java.util.*;

/**
 * Calculateur de performance par équipes : comparaison équipe contre équipe à partir du MMR moyen
 * de chaque équipe, ajusté par un handicap logarithmique en cas d'effectifs asymétriques :
 * {@code handicap * log2(nB / nA)}.
 */
public class TeamPerformanceCalculator implements PerformanceCalculator {

    public static final TeamPerformanceCalculator INSTANCE = new TeamPerformanceCalculator();

    private static final double LOG_2 = Math.log(2.0);

    @Override
    public Map<UUID, Double> calculate(MatchRecord record, Map<UUID, EloRating> currentRatings, EloConfig config) {
        return calculate(record.getRanking(), currentRatings, record.getTeamIds(), config);
    }

    public Map<UUID, Double> calculate(
            List<List<UUID>> ranking,
            Map<UUID, EloRating> currentRatings,
            Map<UUID, String> teamIds,
            EloConfig config
    ) {
        Map<UUID, Integer> placements = EloCalculator.computePlacements(ranking, teamIds, true);
        Map<UUID, Double> perfs = new LinkedHashMap<>();

        if (placements.size() < 2) {
            return perfs;
        }

        Map<String, List<UUID>> teamMembers = new LinkedHashMap<>();
        Map<String, Integer> teamPlacements = new LinkedHashMap<>();

        for (Map.Entry<UUID, Integer> entry : placements.entrySet()) {
            UUID uuid = entry.getKey();
            String teamKey = resolveTeamKey(uuid, teamIds);
            teamMembers.computeIfAbsent(teamKey, k -> new ArrayList<>()).add(uuid);
            teamPlacements.merge(teamKey, entry.getValue(), Math::min);
        }

        if (teamMembers.size() < 2) {
            return perfs;
        }

        Map<String, Double> teamAvgMmr = new LinkedHashMap<>();
        for (Map.Entry<String, List<UUID>> entry : teamMembers.entrySet()) {
            double sum = 0.0;
            for (UUID uuid : entry.getValue()) {
                EloRating r = currentRatings.get(uuid);
                sum += (r != null) ? r.getHiddenMmr() : config.getStartHiddenMmr();
            }
            teamAvgMmr.put(entry.getKey(), sum / entry.getValue().size());
        }

        double handicap = config.getTeamSizeMmrHandicap();
        double eloScale = config.getEloScale();

        for (Map.Entry<String, List<UUID>> entryA : teamMembers.entrySet()) {
            String teamA = entryA.getKey();
            List<UUID> membersA = entryA.getValue();
            int sizeA = membersA.size();
            int placeA = teamPlacements.get(teamA);
            double mmrA = teamAvgMmr.get(teamA);

            double sumDelta = 0.0;
            int opposingTeams = 0;

            for (Map.Entry<String, List<UUID>> entryB : teamMembers.entrySet()) {
                String teamB = entryB.getKey();
                if (teamA.equals(teamB)) continue;

                int sizeB = entryB.getValue().size();
                int placeB = teamPlacements.get(teamB);
                double mmrB = teamAvgMmr.get(teamB);

                double actualScore;
                if (placeA < placeB) {
                    actualScore = 1.0;
                } else if (placeA == placeB) {
                    actualScore = 0.5;
                } else {
                    actualScore = 0.0;
                }

                double sizeHandicap = computeSizeMmrHandicap(sizeA, sizeB, handicap);
                double expectedScore = 1.0 / (1.0 + Math.pow(10.0, (mmrB - mmrA + sizeHandicap) / eloScale));

                sumDelta += (actualScore - expectedScore);
                opposingTeams++;
            }

            double teamPerf = (opposingTeams > 0) ? (sumDelta / opposingTeams) : 0.0;
            for (UUID uuid : membersA) {
                if (currentRatings.containsKey(uuid)) {
                    perfs.put(uuid, teamPerf);
                }
            }
        }

        return perfs;
    }

    /**
     * Calcule l'ajustement de MMR effectif {@code handicap * log2(sizeB / sizeA)}.
     */
    public static double computeSizeMmrHandicap(int sizeA, int sizeB, double handicap) {
        if (sizeA <= 0 || sizeB <= 0 || sizeA == sizeB) {
            return 0.0;
        }
        return handicap * (Math.log((double) sizeB / (double) sizeA) / LOG_2);
    }

    public static String resolveTeamKey(UUID uuid, Map<UUID, String> teamIds) {
        if (teamIds != null) {
            String teamId = teamIds.get(uuid);
            if (teamId != null && !teamId.isEmpty()) {
                return teamId;
            }
        }
        return "__solo_" + uuid;
    }
}
