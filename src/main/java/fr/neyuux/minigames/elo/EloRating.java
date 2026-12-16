package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.database.repositories.RatingRepository;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
public class EloRating {

    private final UUID playerUuid;
    private final String gameId;
    private int rankPoints;
    private int peakPoints;
    private double hiddenMmr;
    private int gamesPlayed;
    private int wins;
    private int podiums;

    public static EloRating createDefault(UUID playerUuid, String gameId, EloConfig config) {
        return new EloRating(
                playerUuid,
                gameId,
                config.getStartRankPoints(),
                config.getStartRankPoints(),
                config.getStartHiddenMmr(),
                0,
                0,
                0
        );
    }

    public static EloRating fromRow(RatingRepository.RatingRow row) {
        return new EloRating(
                row.getPlayerUuid(),
                row.getGameId(),
                row.getRankPoints(),
                row.getPeakPoints(),
                row.getHiddenMmr(),
                row.getGamesPlayed(),
                row.getWins(),
                row.getPodiums()
        );
    }

    public RatingRepository.RatingRow toRow() {
        return new RatingRepository.RatingRow(
                playerUuid,
                gameId,
                rankPoints,
                peakPoints,
                hiddenMmr,
                gamesPlayed,
                wins,
                podiums
        );
    }

    public EloRating copy() {
        return new EloRating(playerUuid, gameId, rankPoints, peakPoints, hiddenMmr, gamesPlayed, wins, podiums);
    }

    public double getWinRate() {
        return gamesPlayed == 0 ? 0.0 : (wins * 100.0) / gamesPlayed;
    }
}