package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.Games;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerEloProfileTest {

    private final EloConfig config = new EloConfig();
    private final int gameCount = (int) Arrays.stream(Games.values())
            .filter(g -> g != Games.NONE)
            .count();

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
    void singlePlayedGameIncludesUnplayedGamesAtDefaults() {
        UUID uuid = UUID.randomUUID();
        PlayerEloProfile profile = new PlayerEloProfile(uuid, "Neyuux");
        profile.putRating(new EloRating(uuid, Games.DIAMANTS.name(), 750, 800, 1350.0, 10, 4, 6));

        int expectedPoints = (int) Math.round(
                (750.0 + (gameCount - 1) * config.getStartRankPoints()) / gameCount
        );
        double expectedMmr = (1350.0 + (gameCount - 1) * config.getStartHiddenMmr()) / gameCount;

        EloRating global = profile.recalculateGlobal(config);
        assertEquals(expectedPoints, global.getRankPoints());
        assertEquals(expectedPoints, global.getPeakPoints());
        assertEquals(expectedMmr, global.getHiddenMmr(), 1e-6);
        assertEquals(10, global.getGamesPlayed());
        assertEquals(4, global.getWins());
        assertEquals(6, global.getPodiums());
    }

    @Test
    void multipleGamesAveragePointsAndMmrAndPreservePeak() {
        UUID uuid = UUID.randomUUID();
        PlayerEloProfile profile = new PlayerEloProfile(uuid, "Neyuux");
        profile.putRating(new EloRating(uuid, Games.DIAMANTS.name(), 1001, 1200, 1400.0, 10, 3, 5));
        profile.putRating(new EloRating(uuid, Games.PVPKITS.name(), 500, 500, 1100.0, 5, 1, 2));

        int unplayed = gameCount - 2;
        int expectedFirstPoints = (int) Math.round(
                (1501.0 + unplayed * config.getStartRankPoints()) / gameCount
        );
        double expectedFirstMmr = (2500.0 + unplayed * config.getStartHiddenMmr()) / gameCount;

        EloRating firstGlobal = profile.recalculateGlobal(config);
        assertEquals(expectedFirstPoints, firstGlobal.getRankPoints());
        assertEquals(expectedFirstPoints, firstGlobal.getPeakPoints());
        assertEquals(expectedFirstMmr, firstGlobal.getHiddenMmr(), 1e-6);
        assertEquals(15, firstGlobal.getGamesPlayed());
        assertEquals(4, firstGlobal.getWins());
        assertEquals(7, firstGlobal.getPodiums());

        // Baisse des points : le peak global reste inchangé
        profile.putRating(new EloRating(uuid, Games.DIAMANTS.name(), 600, 1200, 1200.0, 11, 3, 5));
        int expectedSecondPoints = (int) Math.round(
                (1100.0 + unplayed * config.getStartRankPoints()) / gameCount
        );
        EloRating secondGlobal = profile.recalculateGlobal(config);
        assertEquals(expectedSecondPoints, secondGlobal.getRankPoints());
        assertEquals(expectedFirstPoints, secondGlobal.getPeakPoints());
    }

    @Test
    void unknownGameIsIgnoredWhileManuallySetGamePointsCount() {
        UUID uuid = UUID.randomUUID();
        PlayerEloProfile profile = new PlayerEloProfile(uuid, "Neyuux");
        profile.putRating(new EloRating(uuid, Games.DIAMANTS.name(), 800, 800, 1300.0, 5, 2, 3));
        profile.putRating(new EloRating(uuid, "UNKNOWN_GAME", 2000, 2000, 2000.0, 50, 20, 30));

        int expectedBefore = (int) Math.round(
                (800.0 + (gameCount - 1) * config.getStartRankPoints()) / gameCount
        );
        EloRating global = profile.recalculateGlobal(config);
        assertEquals(expectedBefore, global.getRankPoints());
        assertEquals(5, global.getGamesPlayed());

        // Jeu modifié manuellement (/mg elo set) : 0 partie mais rankPoints > 0 -> pris en compte
        profile.putRating(new EloRating(uuid, Games.PVPKITS.name(), 400, 400, 1100.0, 0, 0, 0));
        int expectedAfter = (int) Math.round(
                (1200.0 + (gameCount - 2) * config.getStartRankPoints()) / gameCount
        );
        global = profile.recalculateGlobal(config);
        assertEquals(expectedAfter, global.getRankPoints());
    }
}
