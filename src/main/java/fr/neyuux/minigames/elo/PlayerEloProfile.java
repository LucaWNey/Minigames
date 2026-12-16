package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.Games;
import lombok.Getter;
import lombok.Setter;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Getter
public class PlayerEloProfile {

    private final UUID playerUuid;
    @Setter
    private String lastName;
    private final Map<String, EloRating> ratings = new ConcurrentHashMap<>();

    public PlayerEloProfile(UUID playerUuid, String lastName) {
        this.playerUuid = playerUuid;
        this.lastName = lastName;
    }

    public EloRating getOrCreateRating(String gameId, EloConfig config) {
        return ratings.computeIfAbsent(gameId, id -> EloRating.createDefault(playerUuid, id, config));
    }

    public EloRating getOrCreateRating(Games game, EloConfig config) {
        return getOrCreateRating(game.name(), config);
    }

    public EloRating getGlobalRating(EloConfig config) {
        return getOrCreateRating(EloConfig.GLOBAL_GAME_ID, config);
    }

    public void putRating(EloRating rating) {
        ratings.put(rating.getGameId(), rating);
    }

    public Collection<EloRating> getAllRatings() {
        return ratings.values();
    }

    /**
     * Recalcule la ligne GLOBAL comme la moyenne des mini-jeux joués (gamesPlayed > 0).
     */
    public EloRating recalculateGlobal(EloConfig config) {
        int countedGames = 0;
        long sumPoints = 0;
        double sumMmr = 0.0;
        int totalGames = 0;
        int totalWins = 0;
        int totalPodiums = 0;

        for (EloRating rating : ratings.values()) {
            if (EloConfig.GLOBAL_GAME_ID.equals(rating.getGameId())) continue;
            if (rating.getGamesPlayed() <= 0 && rating.getRankPoints() <= 0) continue;

            countedGames++;
            sumPoints += rating.getRankPoints();
            sumMmr += rating.getHiddenMmr();
            totalGames += rating.getGamesPlayed();
            totalWins += rating.getWins();
            totalPodiums += rating.getPodiums();
        }

        EloRating global = getGlobalRating(config);
        if (countedGames == 0) {
            global.setRankPoints(config.getStartRankPoints());
            global.setHiddenMmr(config.getStartHiddenMmr());
            global.setGamesPlayed(0);
            global.setWins(0);
            global.setPodiums(0);
            return global;
        }

        int newGlobalPoints = (int) Math.round((double) sumPoints / countedGames);
        double newGlobalMmr = sumMmr / countedGames;

        global.setRankPoints(Math.max(0, newGlobalPoints));
        global.setPeakPoints(Math.max(global.getPeakPoints(), global.getRankPoints()));
        global.setHiddenMmr(newGlobalMmr);
        global.setGamesPlayed(totalGames);
        global.setWins(totalWins);
        global.setPodiums(totalPodiums);
        return global;
    }
}