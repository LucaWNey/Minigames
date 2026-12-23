package fr.neyuux.minigames.games.diamants.simulation;

import fr.neyuux.minigames.games.diamants.config.DiamantsConfiguration;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DiamantsDeckSimulatorTest {

    @Test
    void configKeyIsOrderIndependentAndSensitiveToAllConfigParameters() {
        List<Card> deckA = Arrays.asList(
                new DiamondsCard(5),
                new DiamondsCard(1),
                new DangerCard(DangerCard.DangerCardType.ARAIGNEE),
                new DangerCard(DangerCard.DangerCardType.ARAIGNEE),
                new TreasureCard()
        );
        List<Card> deckAReordered = Arrays.asList(
                new TreasureCard(),
                new DangerCard(DangerCard.DangerCardType.ARAIGNEE),
                new DiamondsCard(1),
                new DangerCard(DangerCard.DangerCardType.ARAIGNEE),
                new DiamondsCard(5)
        );

        DiamantsDeckConfigSnapshot snapA = DiamantsDeckConfigSnapshot.fromCards(deckA, 5, 5, 10, 5);
        DiamantsDeckConfigSnapshot snapAReordered = DiamantsDeckConfigSnapshot.fromCards(deckAReordered, 5, 5, 10, 5);
        assertEquals(snapA.getConfigKey(), snapAReordered.getConfigKey());
        assertEquals(snapA.getConfigSignature(), snapAReordered.getConfigSignature());

        DiamantsDeckConfigSnapshot diffPlayers = DiamantsDeckConfigSnapshot.fromCards(deckA, 5, 5, 10, 6);
        DiamantsDeckConfigSnapshot diffExpeditions = DiamantsDeckConfigSnapshot.fromCards(deckA, 4, 5, 10, 5);
        List<Card> deckExtraTrap = new ArrayList<>(deckA);
        deckExtraTrap.add(new DangerCard(DangerCard.DangerCardType.ARAIGNEE));
        DiamantsDeckConfigSnapshot diffTraps = DiamantsDeckConfigSnapshot.fromCards(deckExtraTrap, 5, 5, 10, 5);

        assertNotEquals(snapA.getConfigKey(), diffPlayers.getConfigKey());
        assertNotEquals(snapA.getConfigKey(), diffExpeditions.getConfigKey());
        assertNotEquals(snapA.getConfigKey(), diffTraps.getConfigKey());
    }

    @Test
    void defaultDeckFullGameSimulationProducesCoherentMetrics() {
        DiamantsConfiguration config = new DiamantsConfiguration();
        DiamantsDeckConfigSnapshot snapshot = DiamantsDeckConfigSnapshot.fromConfiguration(config, 5);

        DiamantsSimulationResult result = DiamantsDeckSimulator.simulate(snapshot, 5_000, new Random(42L));

        assertEquals(5_000, result.getIterations());
        assertTrue(result.getExpectedMean() > 0.0, "expectedMean doit être > 0");
        assertTrue(result.getExpectedStd() > 0.0, "expectedStd doit être > 0");
        assertEquals(result.getExpectedStd() / Math.sqrt(5_000), result.getStandardError(), 1e-9);

        assertTrue(result.getP25() <= result.getMedian());
        assertTrue(result.getMedian() <= result.getP75());
        assertTrue(result.getP75() <= result.getP90());
        assertTrue(result.getWinnerMean() >= result.getExpectedMean());

        assertTrue(result.getLossRate() >= 0.0 && result.getLossRate() <= 1.0);
        assertTrue(result.getAvgRevealedPerGame() > 0.0);
        assertTrue(result.getAvgSecuredPerGame() > 0.0);
        assertTrue(result.getAvgDeathRound() >= 2.0);
        assertTrue(result.getAvgExpeditionRounds() >= 2.0);
        assertTrue(result.getAvgTheoreticalDoubleDangerRound() >= result.getAvgDeathRound());
        assertEquals(5, result.getAvgDeathRoundByExpedition().length);
    }

    @Test
    void fatalTrapCopyIsPermanentlyRemovedBetweenExpeditions() {
        // 2 copies d'un seul piège, 2 expéditions, 1 joueur :
        // Expédition 1 : double calamité garantie (manche 2), 1 copie retirée.
        // Expédition 2 : il ne reste plus qu'1 copie du piège -> aucune double calamité possible !
        List<Card> deck = Arrays.asList(
                new DangerCard(DangerCard.DangerCardType.BACKROOM),
                new DangerCard(DangerCard.DangerCardType.BACKROOM)
        );
        DiamantsDeckConfigSnapshot snapshot = DiamantsDeckConfigSnapshot.fromCards(deck, 2, 5, 10, 1);

        DiamantsSimulationResult result = DiamantsDeckSimulator.simulate(snapshot, 200, new Random(123L));

        assertEquals(2.0, result.getAvgDeathRoundByExpedition()[0], 1e-9);
        assertEquals(0.0, result.getAvgDeathRoundByExpedition()[1], 1e-9);
        assertEquals(0.5, result.getFatalExpeditionRate(), 1e-9);
        assertEquals(1.5, result.getAvgExpeditionRounds(), 1e-9);
        assertEquals(2.0, result.getAvgTheoreticalDoubleDangerRound(), 1e-9);
    }

    @Test
    void storagePersistsCacheAndWritesLastSimulationOnlyWhenRequested(@TempDir Path tempDir) {
        DiamantsConfiguration config = new DiamantsConfiguration();
        DiamantsDeckConfigSnapshot snapshot = DiamantsDeckConfigSnapshot.fromConfiguration(config, 4);
        DiamantsSimulationResult result = DiamantsDeckSimulator.simulate(snapshot, 1_000, new Random(7L));

        DiamantsSimulationStorage storage = new DiamantsSimulationStorage(tempDir.toFile(), null);
        assertNull(storage.get(snapshot.getConfigKey()));

        assertTrue(storage.saveToCache(result));
        assertTrue(storage.getCacheFile().exists());
        assertFalse(storage.getLastSimulationFile().exists());

        // Rechargement depuis le disque dans une nouvelle instance
        DiamantsSimulationStorage reloaded = new DiamantsSimulationStorage(tempDir.toFile(), null);
        DiamantsSimulationStorage.CachedEntry cached = reloaded.get(snapshot.getConfigKey());
        assertNotNull(cached);
        assertEquals(DiamantsSimulationStorage.round(result.getExpectedMean(), 2), cached.getExpectedMean(), 1e-9);
        assertEquals(DiamantsSimulationStorage.round(result.getExpectedStd(), 2), cached.getExpectedStd(), 1e-9);
        assertEquals(DiamantsSimulationStorage.round(result.getAvgExpeditionRounds(), 2), cached.getAvgExpeditionRounds(), 1e-9);
        assertEquals(DiamantsSimulationStorage.round(result.getAvgTheoreticalDoubleDangerRound(), 2), cached.getAvgTheoreticalDoubleDangerRound(), 1e-9);
        assertEquals(1_000, cached.getIterations());
        assertFalse(cached.getSimulatedAt().isEmpty());

        // Écriture explicite (write=true) de simdeck-last.yml
        assertTrue(storage.saveLastSimulation(result));
        assertTrue(storage.getLastSimulationFile().exists());

        YamlConfiguration lastYaml = YamlConfiguration.loadConfiguration(storage.getLastSimulationFile());
        assertEquals(snapshot.getConfigKey(), lastYaml.getString("config_key"));
        assertEquals(4, lastYaml.getInt("player_count"));
        assertEquals(1_000, lastYaml.getInt("iterations"));
        assertEquals(cached.getExpectedMean(), lastYaml.getDouble("metrics.expected_mean"), 1e-9);
        assertEquals(cached.getAvgExpeditionRounds(), lastYaml.getDouble("metrics.avg_expedition_rounds"), 1e-9);
        assertEquals(cached.getAvgTheoreticalDoubleDangerRound(), lastYaml.getDouble("metrics.avg_theoretical_double_danger_round"), 1e-9);
    }
}
