package fr.neyuux.minigames.games.diamants.simulation;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Random;

/**
 * Simulateur Monte-Carlo sans allocation en boucle pour le mini-jeu Diamants.
 * Utilise des tableaux primitifs ({@code int[]}) et un mélange Fisher-Yates réutilisé.
 */
public final class DiamantsDeckSimulator {

    private static final int REMOVED_CARD = Integer.MIN_VALUE;

    private static final int PROFILE_STANDARD = 0;
    private static final int PROFILE_PRUDENT = 1;
    private static final int PROFILE_GREEDY = 2;

    private DiamantsDeckSimulator() {
    }

    public static DiamantsSimulationResult simulate(
            DiamantsDeckConfigSnapshot config,
            int iterations,
            Random random
    ) {
        long startMs = System.currentTimeMillis();

        int[] baseDeck = config.getEncodedDeck();
        int baseSize = baseDeck.length;
        int playerCount = config.getPlayerCount();
        int expeditions = config.getExpeditions();
        int baseTreasureValue = config.getBaseTreasureValue();
        int highTreasureValue = config.getHighTreasureValue();

        int[] deck = new int[baseSize];
        int[] pocket = new int[playerCount];
        int[] chest = new int[playerCount];
        boolean[] active = new boolean[playerCount];
        boolean[] leaving = new boolean[playerCount];
        int[] jitter = new int[playerCount];
        int[] profiles = new int[playerCount];
        for (int p = 0; p < playerCount; p++) {
            profiles[p] = p % 3;
        }
        int[] treasureDeckIndices = new int[Math.max(1, config.getTreasures())];

        long[] deathRoundSumByExp = new long[expeditions];
        long[] deathCountByExp = new long[expeditions];
        long totalExpeditionsRun = 0L;
        long totalExpeditionRounds = 0L;
        long totalDeathRounds = 0L;
        long totalFatalExpeditions = 0L;
        long totalTheoreticalDeathRounds = 0L;
        long totalTheoreticalFatalExpeditions = 0L;

        long totalWinnerScore = 0L;
        long totalRevealedAllGames = 0L;
        long totalSecuredAllGames = 0L;
        long totalTreasureDiamondsAllGames = 0L;

        long[] scoreHistogram = new long[1024];
        int maxObservedScore = 0;

        for (int iter = 0; iter < iterations; iter++) {
            System.arraycopy(baseDeck, 0, deck, 0, baseSize);
            int deckSize = baseSize;
            int claimedTreasures = 0;
            Arrays.fill(chest, 0);

            long gameRevealedDiamonds = 0L;
            long gameTreasureDiamonds = 0L;

            for (int exp = 0; exp < expeditions; exp++) {
                if (deckSize <= 0) break;
                totalExpeditionsRun++;

                shuffle(deck, deckSize, random);

                Arrays.fill(pocket, 0);
                Arrays.fill(active, true);
                for (int p = 0; p < playerCount; p++) {
                    jitter[p] = random.nextInt(5) - 2;
                }

                int activeCount = playerCount;
                int diamondsOnPath = 0;
                int treasuresOnPath = 0;
                int seenDangersMask = 0;
                int dangersSeenCount = 0;
                int round = 0;
                int removedCount = 0;
                boolean hitFatal = false;

                for (int drawIdx = 0; drawIdx < deckSize && activeCount > 0; drawIdx++) {
                    int card = deck[drawIdx];
                    round++;

                    if (card < 0) {
                        int dangerBit = 1 << (-(card + 1));
                        if ((seenDangersMask & dangerBit) != 0) {
                            // Double calamité : perte des poches et retrait définitif de cette copie du piège
                            deck[drawIdx] = REMOVED_CARD;
                            removedCount++;
                            hitFatal = true;
                            deathRoundSumByExp[exp] += round;
                            deathCountByExp[exp]++;
                            totalDeathRounds += round;
                            totalFatalExpeditions++;
                            totalTheoreticalDeathRounds += round;
                            totalTheoreticalFatalExpeditions++;
                            activeCount = 0;
                            break;
                        }
                        seenDangersMask |= dangerBit;
                        dangersSeenCount++;
                    } else if (card == 0) {
                        if (treasuresOnPath < treasureDeckIndices.length) {
                            treasureDeckIndices[treasuresOnPath] = drawIdx;
                        }
                        treasuresOnPath++;
                    } else {
                        gameRevealedDiamonds += card;
                        int part = card / activeCount;
                        int rem = card % activeCount;
                        diamondsOnPath += rem;
                        if (part > 0) {
                            for (int p = 0; p < playerCount; p++) {
                                if (active[p]) {
                                    pocket[p] += part;
                                }
                            }
                        }
                    }

                    // Phase de choix : décision de sortie selon le profil de chaque explorateur actif
                    int leavingCount = 0;
                    for (int p = 0; p < playerCount; p++) {
                        if (!active[p]) {
                            leaving[p] = false;
                            continue;
                        }
                        boolean wantLeave = shouldLeave(
                                profiles[p],
                                dangersSeenCount,
                                pocket[p],
                                diamondsOnPath,
                                treasuresOnPath,
                                activeCount,
                                jitter[p]
                        );
                        leaving[p] = wantLeave;
                        if (wantLeave) {
                            leavingCount++;
                        }
                    }

                    if (leavingCount > 0) {
                        int pathShare = diamondsOnPath / leavingCount;
                        diamondsOnPath = diamondsOnPath % leavingCount;

                        int treasureGain = 0;
                        if (leavingCount == 1 && treasuresOnPath > 0) {
                            int removable = Math.min(treasuresOnPath, treasureDeckIndices.length);
                            for (int t = 0; t < treasuresOnPath; t++) {
                                int val = claimedTreasures >= 3 ? highTreasureValue : baseTreasureValue;
                                treasureGain += val;
                                gameTreasureDiamonds += val;
                                claimedTreasures++;
                                if (t < removable) {
                                    deck[treasureDeckIndices[t]] = REMOVED_CARD;
                                    removedCount++;
                                }
                            }
                            treasuresOnPath = 0;
                        }

                        for (int p = 0; p < playerCount; p++) {
                            if (leaving[p]) {
                                chest[p] += pocket[p] + pathShare + treasureGain;
                                pocket[p] = 0;
                                active[p] = false;
                            }
                        }
                        activeCount -= leavingCount;
                    }
                }

                totalExpeditionRounds += round;

                // Si tout le monde est sorti avant une calamité, scanne le reste du deck (sans le modifier)
                // pour mesurer la manche théorique du 1er double danger sans sorties volontaires.
                if (!hitFatal) {
                    int theoMask = seenDangersMask;
                    for (int k = round; k < deckSize; k++) {
                        int remainingCard = deck[k];
                        if (remainingCard < 0 && remainingCard != REMOVED_CARD) {
                            int dangerBit = 1 << (-(remainingCard + 1));
                            if ((theoMask & dangerBit) != 0) {
                                totalTheoreticalDeathRounds += (k + 1);
                                totalTheoreticalFatalExpeditions++;
                                break;
                            }
                            theoMask |= dangerBit;
                        }
                    }
                }

                // Pioche vide : les survivants rentrent avec leur poche (règle Expedition#drawAndEnterNextRoom)
                if (activeCount > 0) {
                    for (int p = 0; p < playerCount; p++) {
                        if (active[p]) {
                            chest[p] += pocket[p];
                            pocket[p] = 0;
                        }
                    }
                }

                // Compactage du deck pour les expéditions suivantes si des cartes ont été définitivement retirées
                if (removedCount > 0) {
                    int writeIdx = 0;
                    for (int k = 0; k < deckSize; k++) {
                        if (deck[k] != REMOVED_CARD) {
                            deck[writeIdx++] = deck[k];
                        }
                    }
                    deckSize = writeIdx;
                }
            }

            int gameMaxChest = 0;
            long gameSecuredTotal = 0L;
            for (int p = 0; p < playerCount; p++) {
                int c = chest[p];
                gameSecuredTotal += c;
                if (c > gameMaxChest) {
                    gameMaxChest = c;
                }
                if (c >= scoreHistogram.length) {
                    int newLen = scoreHistogram.length;
                    while (newLen <= c) {
                        newLen <<= 1;
                    }
                    scoreHistogram = Arrays.copyOf(scoreHistogram, newLen);
                }
                scoreHistogram[c]++;
                if (c > maxObservedScore) {
                    maxObservedScore = c;
                }
            }

            totalWinnerScore += gameMaxChest;
            totalRevealedAllGames += gameRevealedDiamonds;
            totalSecuredAllGames += gameSecuredTotal;
            totalTreasureDiamondsAllGames += gameTreasureDiamonds;
        }

        long totalSamples = (long) iterations * playerCount;
        double expectedMean = totalSamples > 0 ? (double) totalSecuredAllGames / totalSamples : 0.0;

        double varianceSum = 0.0;
        for (int score = 0; score <= maxObservedScore; score++) {
            long freq = scoreHistogram[score];
            if (freq > 0) {
                double diff = score - expectedMean;
                varianceSum += freq * diff * diff;
            }
        }
        double expectedStd = totalSamples > 0 ? Math.sqrt(varianceSum / totalSamples) : 0.0;
        double standardError = iterations > 0 ? expectedStd / Math.sqrt(iterations) : 0.0;

        double p25 = computePercentile(scoreHistogram, maxObservedScore, totalSamples, 0.25);
        double median = computePercentile(scoreHistogram, maxObservedScore, totalSamples, 0.50);
        double p75 = computePercentile(scoreHistogram, maxObservedScore, totalSamples, 0.75);
        double p90 = computePercentile(scoreHistogram, maxObservedScore, totalSamples, 0.90);

        double winnerMean = iterations > 0 ? (double) totalWinnerScore / iterations : 0.0;
        double avgRevealedPerGame = iterations > 0 ? (double) totalRevealedAllGames / iterations : 0.0;
        double avgSecuredPerGame = iterations > 0 ? (double) totalSecuredAllGames / iterations : 0.0;

        long securedFromDiamonds = Math.max(0L, totalSecuredAllGames - totalTreasureDiamondsAllGames);
        double lossRate = totalRevealedAllGames > 0
                ? (double) (totalRevealedAllGames - securedFromDiamonds) / totalRevealedAllGames
                : 0.0;

        double avgDeathRound = totalFatalExpeditions > 0
                ? (double) totalDeathRounds / totalFatalExpeditions
                : 0.0;
        double avgExpeditionRounds = totalExpeditionsRun > 0
                ? (double) totalExpeditionRounds / totalExpeditionsRun
                : 0.0;
        double avgTheoreticalDoubleDangerRound = totalTheoreticalFatalExpeditions > 0
                ? (double) totalTheoreticalDeathRounds / totalTheoreticalFatalExpeditions
                : 0.0;
        double fatalExpeditionRate = totalExpeditionsRun > 0
                ? (double) totalFatalExpeditions / totalExpeditionsRun
                : 0.0;

        double[] avgDeathByExp = new double[expeditions];
        for (int exp = 0; exp < expeditions; exp++) {
            avgDeathByExp[exp] = deathCountByExp[exp] > 0
                    ? (double) deathRoundSumByExp[exp] / deathCountByExp[exp]
                    : 0.0;
        }

        long elapsedMs = System.currentTimeMillis() - startMs;
        String simulatedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();

        return new DiamantsSimulationResult(
                config,
                iterations,
                elapsedMs,
                simulatedAt,
                expectedMean,
                expectedStd,
                standardError,
                median,
                p25,
                p75,
                p90,
                winnerMean,
                lossRate,
                avgRevealedPerGame,
                avgSecuredPerGame,
                avgDeathRound,
                avgExpeditionRounds,
                avgTheoreticalDoubleDangerRound,
                fatalExpeditionRate,
                avgDeathByExp
        );
    }

    private static boolean shouldLeave(
            int profile,
            int dangersSeen,
            int pocket,
            int diamondsOnPath,
            int treasuresOnPath,
            int activeCount,
            int jitter
    ) {
        boolean hasValue = pocket > 0 || diamondsOnPath > 0 || treasuresOnPath > 0;
        if (!hasValue) {
            return false;
        }

        switch (profile) {
            case PROFILE_PRUDENT:
                if (dangersSeen >= 2) return true;
                if (dangersSeen >= 1 && (pocket >= 8 + jitter || diamondsOnPath >= 6 + jitter || (treasuresOnPath > 0 && activeCount <= 3))) {
                    return true;
                }
                return pocket >= 12 + jitter;

            case PROFILE_GREEDY:
                if (dangersSeen >= 4) return true;
                if (dangersSeen >= 3 && (pocket >= 14 + jitter || diamondsOnPath >= 7 + jitter)) {
                    return true;
                }
                if (dangersSeen >= 2 && (pocket >= 22 + jitter || (treasuresOnPath > 0 && activeCount == 1))) {
                    return true;
                }
                return pocket >= 30 + jitter;

            case PROFILE_STANDARD:
            default:
                if (dangersSeen >= 3) return true;
                if (dangersSeen >= 2 && (pocket >= 10 + jitter || diamondsOnPath >= 5 + jitter || (treasuresOnPath > 0 && activeCount <= 2))) {
                    return true;
                }
                if (dangersSeen >= 1 && (pocket >= 16 + jitter || diamondsOnPath >= 10 + jitter)) {
                    return true;
                }
                return pocket >= 20 + jitter;
        }
    }

    private static void shuffle(int[] array, int length, Random random) {
        for (int i = length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = array[i];
            array[i] = array[j];
            array[j] = tmp;
        }
    }

    private static double computePercentile(long[] histogram, int maxScore, long totalSamples, double quantile) {
        if (totalSamples <= 0) return 0.0;
        long targetRank = (long) Math.ceil(quantile * totalSamples);
        if (targetRank < 1L) targetRank = 1L;
        if (targetRank > totalSamples) targetRank = totalSamples;

        long cumulative = 0L;
        for (int score = 0; score <= maxScore; score++) {
            cumulative += histogram[score];
            if (cumulative >= targetRank) {
                return score;
            }
        }
        return maxObservedFallback(maxScore);
    }

    private static double maxObservedFallback(int maxScore) {
        return maxScore;
    }
}
