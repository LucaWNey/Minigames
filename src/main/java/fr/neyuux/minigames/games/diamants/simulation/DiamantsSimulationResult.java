package fr.neyuux.minigames.games.diamants.simulation;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class DiamantsSimulationResult {

    private final DiamantsDeckConfigSnapshot config;
    private final int iterations;
    private final long elapsedMs;
    private final String simulatedAt;

    private final double expectedMean;
    private final double expectedStd;
    private final double standardError;
    private final double median;
    private final double p25;
    private final double p75;
    private final double p90;

    private final double winnerMean;
    private final double lossRate;
    private final double avgRevealedPerGame;
    private final double avgSecuredPerGame;
    private final double avgDeathRound;
    private final double avgExpeditionRounds;
    private final double avgTheoreticalDoubleDangerRound;
    private final double fatalExpeditionRate;
    private final double[] avgDeathRoundByExpedition;
}
