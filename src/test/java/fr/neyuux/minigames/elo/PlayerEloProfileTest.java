package fr.neyuux.minigames.elo;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerEloProfileTest {

    private final EloConfig config = new EloConfig();

    @Test
    void emptyProfileResetsGlobalToDefaults() {
        UUID uuid = UUID.randomUUID();
        PlayerEloProfile profile = new PlayerEloProfile(uuid, "Neyuux");

        EloRating global = profile.recalculateGlobal(config);
        assertEquals(config.getStartRankPoints(), global.getRankPoints());
        assertEquals(config.getStartHiddenMmr(), global.getHiddenMmr(), 1e-6);
        assertEquals(0, global.getGamesPlayed());
        assertEquals(0, global.getWins());
        assertEquals(0, global.getPodiums());
    }

    @Test
    void singlePlayedGameMirrorsIntoGlobal() {
        UUID uuid = UUID.randomUUID();
        PlayerEloProfile profile = new PlayerEloProfile(uuid, "Neyuux");
        profile.putRating(new EloRating(uuid, "DIAMANTS", 750, 800, 1350.0, 10, 4, 6));

        EloRating global = profile.recalculateGlobal(config);
        assertEquals(750, global.getRankPoints());
        assertEquals(750, global.getPeakPoints());
        assertEquals(1350.0, global.getHiddenMmr(), 1e-6);
        assertEquals(10, global.getGamesPlayed());
        assertEquals(4, global.getWins());
        assertEquals(6, global.getPodiums());
    }

    @Test
    void multipleGamesAveragePointsAndMmrAndPreservePeak() {
        UUID uuid = UUID.randomUUID();
        PlayerEloProfile profile = new PlayerEloProfile(uuid, "Neyuux");
        profile.putRating(new EloRating(uuid, "DIAMANTS", 1001, 1200, 1400.0, 10, 3, 5));
        profile.putRating(new EloRating(uuid, "OTHER", 500, 500, 1100.0, 5, 1, 2));

        EloRating firstGlobal = profile.recalculateGlobal(config);
        assertEquals(751, firstGlobal.getRankPoints()); // Math.round(1501 / 2.0)
        assertEquals(751, firstGlobal.getPeakPoints());
        assertEquals(1250.0, firstGlobal.getHiddenMmr(), 1e-6);
        assertEquals(15, firstGlobal.getGamesPlayed());
        assertEquals(4, firstGlobal.getWins());
        assertEquals(7, firstGlobal.getPodiums());

        // Baisse des points : le peak global reste à 751
        profile.putRating(new EloRating(uuid, "DIAMANTS", 600, 1200, 1200.0, 11, 3, 5));
        EloRating secondGlobal = profile.recalculateGlobal(config);
        assertEquals(550, secondGlobal.getRankPoints());
        assertEquals(751, secondGlobal.getPeakPoints());
    }

    @Test
    void unplayedZeroPointGameIsIgnoredWhileManuallySetPointsCount() {
        UUID uuid = UUID.randomUUID();
        PlayerEloProfile profile = new PlayerEloProfile(uuid, "Neyuux");
        profile.putRating(new EloRating(uuid, "DIAMANTS", 800, 800, 1300.0, 5, 2, 3));
        // Jeu jamais joué (0 partie, 0 point) : doit être ignoré
        profile.getOrCreateRating("UNPLAYED", config);

        EloRating global = profile.recalculateGlobal(config);
        assertEquals(800, global.getRankPoints());

        // Jeu modifié manuellement (/mg elo set) : 0 partie mais rankPoints > 0 -> pris en compte
        profile.putRating(new EloRating(uuid, "MANUAL", 400, 400, 1100.0, 0, 0, 0));
        global = profile.recalculateGlobal(config);
        assertEquals(600, global.getRankPoints());
    }
}
