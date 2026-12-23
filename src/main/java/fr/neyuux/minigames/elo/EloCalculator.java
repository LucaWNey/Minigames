package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.database.repositories.RatingRepository;
import fr.neyuux.minigames.elo.performance_calculator.FfaPerformanceCalculator;
import fr.neyuux.minigames.elo.performance_calculator.PerformanceCalculator;
import fr.neyuux.minigames.elo.performance_calculator.TeamPerformanceCalculator;
import lombok.AllArgsConstructor;
import lombok.Getter;

import javax.annotation.Nullable;
import java.util.*;

public class EloCalculator {

    private final EloConfig config;

    public EloCalculator(EloConfig config) {
        this.config = config;
    }

    /**
     * Calcule les nouveaux ratings et deltas à partir d'un {@link MatchRecord} en utilisant sa stratégie
     * de {@link PerformanceCalculator} (par défaut {@link TeamPerformanceCalculator} si par équipes,
     * sinon {@link FfaPerformanceCalculator}).
     */
    public Map<UUID, CalculationResult> calculate(MatchRecord record, Map<UUID, EloRating> currentRatings) {
        if (record == null || record.getGame() == null) {
            return Collections.emptyMap();
        }
        Map<UUID, Double> perfs = record.resolvePerformanceCalculator().calculate(record, currentRatings, config);
        return calculate(
                record.getGame().name(),
                record.getRanking(),
                currentRatings,
                record.getTeamIds(),
                record.isTeamBased(),
                record.getGame().isHasPodiums(),
                perfs
        );
    }

    /**
     * Calcule les nouveaux ratings et deltas pour une partie FFA / 1v1 / Équipes avec gestion des ex-æquo.
     *
     * @param gameId         identifiant du jeu
     * @param ranking        Classement groupé du 1er au dernier (chaque sous-liste = joueurs ex-æquo)
     * @param currentRatings Ratings actuels des participants (non modifiés par cette méthode)
     * @param teamIds        Optionnel : association UUID -> teamId si match par équipes
     * @param teamBased      true si les joueurs d'une même équipe partagent un MMR d'équipe
     * @return Résultat par joueur (nouveau EloRating + EloDelta sans override dynamique)
     */
    public Map<UUID, CalculationResult> calculate(
            String gameId,
            List<List<UUID>> ranking,
            Map<UUID, EloRating> currentRatings,
            Map<UUID, String> teamIds,
            boolean teamBased
    ) {
        Map<UUID, Double> perfs = teamBased
                ? TeamPerformanceCalculator.INSTANCE.calculate(ranking, currentRatings, teamIds, config)
                : FfaPerformanceCalculator.INSTANCE.calculate(ranking, currentRatings, config);
        return calculate(gameId, ranking, currentRatings, teamIds, teamBased, true, perfs);
    }

    /**
     * Calcule les nouveaux ratings et deltas à partir de performances déjà calculées (bornées dans [-1.0, +1.0]).
     */
    public Map<UUID, CalculationResult> calculate(
            String gameId,
            List<List<UUID>> ranking,
            Map<UUID, EloRating> currentRatings,
            Map<UUID, String> teamIds,
            boolean teamBased,
            boolean hasPodiums,
            Map<UUID, Double> perfs
    ) {
        Map<UUID, Integer> placements = computePlacements(ranking, teamIds, teamBased);
        List<UUID> allPlayers = new ArrayList<>(placements.keySet());

        int n = allPlayers.size();
        Map<UUID, CalculationResult> results = new LinkedHashMap<>();
        if (n < 2) {
            return results;
        }

        for (UUID uuid : allPlayers) {
            EloRating before = currentRatings.get(uuid);
            if (before == null) continue;

            int myPlace = placements.get(uuid);
            double rawPerf = (perfs != null && perfs.containsKey(uuid) && perfs.get(uuid) != null)
                    ? perfs.get(uuid)
                    : 0.0;
            double perf = clamp(rawPerf, -1.0, 1.0);

            // 1. Mise à jour du MMR caché
            double k = resolveKFactor(before.getGamesPlayed(), before.getHiddenMmr());
            double mmrAfter = Math.max(config.getMinHiddenMmr(), before.getHiddenMmr() + k * perf);

            // 2. Conversion vers les points visibles (LP) avec rappel anti-inflation
            double mmrRef = config.getMmrRefBase() + config.getMmrRefPerLp() * before.getRankPoints();
            double mmrDiff = clamp(mmrAfter - mmrRef, -config.getMmrDiffClamp(), config.getMmrDiffClamp());

            int lpDelta = this.computeLpDelta(gameId, perf, n, mmrDiff);

            int pointsAfter = Math.max(0, before.getRankPoints() + lpDelta);
            int actualDelta = pointsAfter - before.getRankPoints();

            EloRating after = before.copy();
            after.setRankPoints(pointsAfter);
            after.setPeakPoints(Math.max(before.getPeakPoints(), pointsAfter));
            after.setHiddenMmr(mmrAfter);
            after.setGamesPlayed(before.getGamesPlayed() + 1);
            if (myPlace == 1) {
                after.setWins(before.getWins() + 1);
            }
            if (hasPodiums && myPlace <= 3) {
                after.setPodiums(before.getPodiums() + 1);
            }

            results.put(uuid, new CalculationResult(uuid, myPlace, before.copy(), after, actualDelta));
        }

        return results;
    }

    /**
     * Calcule les placements de chaque joueur.
     * En mode par équipes, le placement s'incrémente par équipe distincte (#1, #2, #3...)
     * quelle que soit la taille des équipes.
     */
    public static Map<UUID, Integer> computePlacements(
            List<List<UUID>> ranking,
            Map<UUID, String> teamIds,
            boolean teamBased
    ) {
        Map<UUID, Integer> placements = new LinkedHashMap<>();
        if (ranking == null) {
            return placements;
        }

        int currentPlace = 1;
        for (List<UUID> group : ranking) {
            if (group == null || group.isEmpty()) continue;

            int addedPlayers = 0;
            Set<String> groupTeams = new HashSet<>();
            for (UUID uuid : group) {
                if (uuid == null || placements.containsKey(uuid)) continue;
                placements.put(uuid, currentPlace);
                addedPlayers++;
                if (teamBased) {
                    groupTeams.add(TeamPerformanceCalculator.resolveTeamKey(uuid, teamIds));
                }
            }

            if (addedPlayers > 0) {
                currentPlace += teamBased ? groupTeams.size() : addedPlayers;
            }
        }
        return placements;
    }

    /**
     * Résout les rangs dynamiques THE_ONE (#1..#theOneSlots + ex-æquo) et PARAGON (suivants jusqu'à paragonMaxSlots + ex-æquo)
     * à partir des candidats triés par rank_points décroissant.
     */
    public Map<UUID, RankTier> resolveDynamicTiers(List<RatingRepository.HighRankCandidate> sortedCandidates) {
        Map<UUID, RankTier> overrides = new HashMap<>();
        if (sortedCandidates == null || sortedCandidates.isEmpty()) {
            return overrides;
        }

        int minPoints = config.getHighRankMinPoints();
        List<RatingRepository.HighRankCandidate> eligible = new ArrayList<>();
        for (RatingRepository.HighRankCandidate c : sortedCandidates) {
            if (c.getRankPoints() >= minPoints) {
                eligible.add(c);
            }
        }
        if (eligible.isEmpty()) {
            return overrides;
        }

        // Top slots (+ ex-æquo sur le dernier score retenu) -> THE_ONE
        int theOneMax = Math.max(1, config.getTheOneSlots());
        int theOneCount = 0;
        Integer lastTheOneScore = null;
        int index = 0;
        while (index < eligible.size()) {
            RatingRepository.HighRankCandidate candidate = eligible.get(index);
            if (theOneCount < theOneMax) {
                overrides.put(candidate.getPlayerUuid(), RankTier.THE_ONE);
                lastTheOneScore = candidate.getRankPoints();
                theOneCount++;
            } else if (lastTheOneScore != null && candidate.getRankPoints() == lastTheOneScore) {
                overrides.put(candidate.getPlayerUuid(), RankTier.THE_ONE);
            } else {
                break;
            }
            index++;
        }

        // Suivants jusqu'à PARAGON_MAX_SLOTS (+ ex-æquo sur le dernier score retenu) -> PARAGON
        int paragonCount = 0;
        Integer lastParagonScore = null;
        while (index < eligible.size()) {
            RatingRepository.HighRankCandidate candidate = eligible.get(index);
            if (paragonCount < config.getParagonMaxSlots()) {
                overrides.put(candidate.getPlayerUuid(), RankTier.PARAGON);
                lastParagonScore = candidate.getRankPoints();
                paragonCount++;
            } else if (lastParagonScore != null && candidate.getRankPoints() == lastParagonScore) {
                overrides.put(candidate.getPlayerUuid(), RankTier.PARAGON);
            } else {
                break;
            }
            index++;
        }

        return overrides;
    }

    private double resolveKFactor(int gamesPlayed, double hiddenMmr) {
        if (gamesPlayed < config.getPlacementGames()) {
            return config.getKPlacement();
        }
        if (hiddenMmr >= config.getHighMmrThreshold()) {
            return config.getKHighMmr();
        }
        return config.getKStandard();
    }

    private double computePlayerCountMultiplier(int playerCount, int referencePlayers) {
        if (referencePlayers <= 0) return 1.0;
        double ratio = (double) (playerCount - referencePlayers) / referencePlayers;
        double delta = clamp(config.getPlayerCountFactor() * ratio,
                -config.getPlayerCountMaxDelta(),
                config.getPlayerCountMaxDelta());
        return 1.0 + delta;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public double computeReferenceMmr(int rankPoints) {
        return config.getMmrRefBase() + config.getMmrRefPerLp() * Math.max(0, rankPoints);
    }

    public int computeLpDelta(String gameId, double perf, int playerCount, double rawMmrDiff) {
        EloConfig.GameEloSettings settings = config.getGameSettings(gameId);
        double playerCountMultiplier = computePlayerCountMultiplier(playerCount, settings.getReferencePlayers());
        double mmrDiff = clamp(rawMmrDiff, -config.getMmrDiffClamp(), config.getMmrDiffClamp());

        if (perf > 1e-6) {
            double multiplier = (1.0 + config.getMmrDiffFactor() * mmrDiff) * playerCountMultiplier;
            int rawGain = (int) Math.round(settings.getLpBaseGain() * perf * multiplier);
            return (int) clamp(rawGain, config.getMinWinLp(), config.getMaxWinLp());
        } else if (perf < -1e-6) {
            double multiplier = (1.0 - config.getMmrDiffFactor() * mmrDiff) * playerCountMultiplier;
            int rawLoss = (int) Math.round(settings.getLpBaseLoss() * Math.abs(perf) * multiplier);
            return -(int) clamp(rawLoss, config.getMinLossLp(), config.getMaxLossLp());
        }
        return 0;
    }

    public SimulationResult simulate(
            String gameId,
            double perf,
            int playerCount,
            @Nullable Double explicitMmrDiff,
            @Nullable Integer currentPoints,
            @Nullable Double currentMmr
    ) {
        EloConfig.GameEloSettings settings = config.getGameSettings(gameId);
        double playerCountMultiplier = computePlayerCountMultiplier(playerCount, settings.getReferencePlayers());

        double mmrDelta = 0.0;
        Double mmrAfter = null;
        if (currentMmr != null) {
            double k = resolveKFactor(config.getPlacementGames(), currentMmr); // K standard ou high MMR
            mmrDelta = k * perf;
            mmrAfter = Math.max(config.getMinHiddenMmr(), currentMmr + mmrDelta);
        }

        double effectiveMmrDiff;
        if (explicitMmrDiff != null) {
            effectiveMmrDiff = explicitMmrDiff;
        } else if (currentPoints != null && mmrAfter != null) {
            effectiveMmrDiff = mmrAfter - computeReferenceMmr(currentPoints);
        } else {
            effectiveMmrDiff = 0.0;
        }

        double clampedMmrDiff = clamp(effectiveMmrDiff, -config.getMmrDiffClamp(), config.getMmrDiffClamp());
        int lpDelta = computeLpDelta(gameId, perf, playerCount, clampedMmrDiff);

        Integer pointsAfter = (currentPoints != null) ? Math.max(0, currentPoints + lpDelta) : null;
        return new SimulationResult(
                gameId, perf, playerCount, settings.getReferencePlayers(),
                playerCountMultiplier, effectiveMmrDiff, clampedMmrDiff,
                lpDelta, currentPoints, pointsAfter, currentMmr, mmrAfter, mmrDelta
        );
    }

    @Getter
    @AllArgsConstructor
    public static class SimulationResult {
        private final String gameId;
        private final double perf;
        private final int playerCount;
        private final int referencePlayers;
        private final double playerCountMultiplier;
        private final double rawMmrDiff;
        private final double clampedMmrDiff;
        private final int lpDelta;
        @Nullable private final Integer pointsBefore;
        @Nullable private final Integer pointsAfter;
        @Nullable private final Double mmrBefore;
        @Nullable private final Double mmrAfter;
        private final double mmrDelta;
    }

    public static class CalculationResult {
        private final UUID playerUuid;
        private final int placement;
        private final EloRating before;
        private final EloRating after;
        private final int pointsDelta;

        public CalculationResult(UUID playerUuid, int placement, EloRating before, EloRating after, int pointsDelta) {
            this.playerUuid = playerUuid;
            this.placement = placement;
            this.before = before;
            this.after = after;
            this.pointsDelta = pointsDelta;
        }

        public UUID getPlayerUuid() { return playerUuid; }
        public int getPlacement() { return placement; }
        public EloRating getBefore() { return before; }
        public EloRating getAfter() { return after; }
        public int getPointsDelta() { return pointsDelta; }
    }
}