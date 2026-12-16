package fr.neyuux.minigames.elo;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;

@Getter
@AllArgsConstructor
public class LeaderboardEntry {

    private final int position;
    private final UUID playerUuid;
    private final String lastName;
    private final int rankPoints;
    private final int peakPoints;
    private final double hiddenMmr;
    private final int gamesPlayed;
    private final int wins;
    private final int podiums;
    private final RankDisplay rankDisplay;

    public double getWinRate() {
        return gamesPlayed == 0 ? 0.0 : (wins * 100.0) / gamesPlayed;
    }
}