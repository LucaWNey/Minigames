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
    private volatile String lastName;
    @Setter
    private volatile boolean persistenceSafe = true;
    private final Map<String, EloRating> ratings = new ConcurrentHashMap<>();

    public PlayerEloProfile(UUID playerUuid, String lastName) {
        this.playerUuid = playerUuid;
        this.lastName = lastName;
    }

    public synchronized EloRating getOrCreateRating(String gameId, EloConfig config) {
        return ratings.computeIfAbsent(gameId, id -> EloRating.createDefault(playerUuid, id, config));
    }

    public EloRating getOrCreateRating(Games game, EloConfig config) {
        return getOrCreateRating(game.name(), config);
    }

    public EloRating getGlobalRating(EloConfig config) {
        return getOrCreateRating(EloConfig.GLOBAL_GAME_ID, config);
    }

    public synchronized void putRating(EloRating rating) {
        if (rating != null) {
            ratings.put(rating.getGameId(), rating.copy());
        }
    }

    public Collection<EloRating> getAllRatings() {
        return ratings.values();
    }

    /**
     * Recalcule la ligne GLOBAL comme la moyenne de tous les mini-jeux définis dans {@link Games}
     * (y compris ceux non joués, comptés aux valeurs de départ : ex. Fer IV 0 LP).
     */
    public synchronized EloRating recalculateGlobal(EloConfig config) {
        int countedGames = 0;
        long sumPoints = 0;
        double sumMmr = 0.0;
        int totalGames = 0;
        int totalWins = 0;
        int totalPodiums = 0;

        for (Games game : Games.values()) {
            if (game == Games.NONE) continue;

            EloRating rating = ratings.get(game.name());
            countedGames++;
            if (rating != null) {
                sumPoints += rating.getRankPoints();
                sumMmr += rating.getHiddenMmr();
                totalGames += rating.getGamesPlayed();
                totalWins += rating.getWins();
                totalPodiums += rating.getPodiums();
            } else {
                sumPoints += config.getStartRankPoints();
                sumMmr += config.getStartHiddenMmr();
            }
        }

        EloRating currentGlobal = ratings.get(EloConfig.GLOBAL_GAME_ID);
        EloRating updatedGlobal = (currentGlobal != null)
                ? currentGlobal.copy()
                : EloRating.createDefault(playerUuid, EloConfig.GLOBAL_GAME_ID, config);

        if (countedGames == 0) {
            updatedGlobal.setRankPoints(config.getStartRankPoints());
            updatedGlobal.setHiddenMmr(config.getStartHiddenMmr());
            updatedGlobal.setGamesPlayed(0);
            updatedGlobal.setWins(0);
            updatedGlobal.setPodiums(0);
            ratings.put(EloConfig.GLOBAL_GAME_ID, updatedGlobal);
            return updatedGlobal;
        }

        int newGlobalPoints = Math.max(0, (int) Math.round((double) sumPoints / countedGames));
        double newGlobalMmr = sumMmr / countedGames;

        updatedGlobal.setRankPoints(newGlobalPoints);
        updatedGlobal.setPeakPoints(Math.max(updatedGlobal.getPeakPoints(), newGlobalPoints));
        updatedGlobal.setHiddenMmr(newGlobalMmr);
        updatedGlobal.setGamesPlayed(totalGames);
        updatedGlobal.setWins(totalWins);
        updatedGlobal.setPodiums(totalPodiums);
        ratings.put(EloConfig.GLOBAL_GAME_ID, updatedGlobal);
        return updatedGlobal;
    }
}