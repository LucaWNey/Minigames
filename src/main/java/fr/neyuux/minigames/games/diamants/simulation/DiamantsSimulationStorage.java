package fr.neyuux.minigames.games.diamants.simulation;

import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Gère la persistance YAML des résultats de simulation simdeck dans le dossier
 * du mini-jeu Diamants ({@code plugins/Minigames/diamants/}) :
 * <ul>
 *     <li>{@code simdeck-cache.yml} : cache persistant indexé par clé/hash de configuration</li>
 *     <li>{@code simdeck-last.yml} : résultats complets de la dernière simulation (écrit si {@code write=true})</li>
 * </ul>
 */
public class DiamantsSimulationStorage {

    public static final String CACHE_FILE_NAME = "simdeck-cache.yml";
    public static final String LAST_SIM_FILE_NAME = "simdeck-last.yml";

    private final File dataFolder;
    private final File cacheFile;
    private final File lastSimulationFile;
    @Nullable
    private final Logger logger;

    private final Object ioLock = new Object();
    private final Map<String, CachedEntry> cache = new ConcurrentHashMap<>();

    public DiamantsSimulationStorage(File dataFolder, @Nullable Logger logger) {
        this.dataFolder = dataFolder;
        this.cacheFile = new File(dataFolder, CACHE_FILE_NAME);
        this.lastSimulationFile = new File(dataFolder, LAST_SIM_FILE_NAME);
        this.logger = logger;
        loadCache();
    }

    public void loadCache() {
        synchronized (ioLock) {
            cache.clear();
            if (!cacheFile.exists()) {
                return;
            }
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(cacheFile);
            ConfigurationSection entries = yaml.getConfigurationSection("entries");
            if (entries == null) {
                return;
            }
            for (String key : entries.getKeys(false)) {
                ConfigurationSection sec = entries.getConfigurationSection(key);
                if (sec == null) continue;
                CachedEntry entry = new CachedEntry(
                        key,
                        sec.getDouble("expected_mean", 0.0),
                        sec.getDouble("expected_std", 0.0),
                        sec.getDouble("median", 0.0),
                        sec.getDouble("p25", 0.0),
                        sec.getDouble("p75", 0.0),
                        sec.getDouble("p90", 0.0),
                        sec.getDouble("winner_mean", 0.0),
                        sec.getDouble("loss_rate", 0.0),
                        sec.getDouble("standard_error", 0.0),
                        sec.getDouble("avg_death_round", 0.0),
                        sec.getDouble("avg_expedition_rounds", 0.0),
                        sec.getDouble("avg_theoretical_double_danger_round", 0.0),
                        sec.getInt("iterations", 0),
                        sec.getString("simulated_at", "")
                );
                cache.put(key, entry);
            }
        }
    }

    @Nullable
    public CachedEntry get(String configKey) {
        if (configKey == null) return null;
        return cache.get(configKey);
    }

    public boolean saveToCache(DiamantsSimulationResult result) {
        DiamantsDeckConfigSnapshot cfg = result.getConfig();
        String key = cfg.getConfigKey();

        CachedEntry entry = new CachedEntry(
                key,
                round(result.getExpectedMean(), 2),
                round(result.getExpectedStd(), 2),
                round(result.getMedian(), 2),
                round(result.getP25(), 2),
                round(result.getP75(), 2),
                round(result.getP90(), 2),
                round(result.getWinnerMean(), 2),
                round(result.getLossRate(), 4),
                round(result.getStandardError(), 4),
                round(result.getAvgDeathRound(), 2),
                round(result.getAvgExpeditionRounds(), 2),
                round(result.getAvgTheoreticalDoubleDangerRound(), 2),
                result.getIterations(),
                result.getSimulatedAt()
        );
        cache.put(key, entry);

        synchronized (ioLock) {
            ensureFolderExists();
            YamlConfiguration yaml = cacheFile.exists()
                    ? YamlConfiguration.loadConfiguration(cacheFile)
                    : new YamlConfiguration();

            String base = "entries." + key + ".";
            yaml.set(base + "config_signature", cfg.getConfigSignature());
            yaml.set(base + "player_count", cfg.getPlayerCount());
            yaml.set(base + "expeditions", cfg.getExpeditions());
            yaml.set(base + "treasures", cfg.getTreasures());
            yaml.set(base + "trap_types", cfg.getTrapTypesCount());
            yaml.set(base + "diamond_cards", cfg.getDiamondCardsList());
            for (Map.Entry<DangerCard.DangerCardType, Integer> trap : cfg.getTrapCopies().entrySet()) {
                yaml.set(base + "copies_per_trap." + trap.getKey().name(), trap.getValue());
            }

            yaml.set(base + "expected_mean", entry.getExpectedMean());
            yaml.set(base + "expected_std", entry.getExpectedStd());
            yaml.set(base + "standard_error", entry.getStandardError());
            yaml.set(base + "median", entry.getMedian());
            yaml.set(base + "p25", entry.getP25());
            yaml.set(base + "p75", entry.getP75());
            yaml.set(base + "p90", entry.getP90());
            yaml.set(base + "winner_mean", entry.getWinnerMean());
            yaml.set(base + "loss_rate", entry.getLossRate());
            yaml.set(base + "avg_death_round", entry.getAvgDeathRound());
            yaml.set(base + "avg_expedition_rounds", entry.getAvgExpeditionRounds());
            yaml.set(base + "avg_theoretical_double_danger_round", entry.getAvgTheoreticalDoubleDangerRound());
            yaml.set(base + "iterations", entry.getIterations());
            yaml.set(base + "simulated_at", entry.getSimulatedAt());

            try {
                yaml.save(cacheFile);
                return true;
            } catch (IOException e) {
                logWarning("Impossible de sauvegarder le cache simdeck (" + cacheFile.getPath() + ")", e);
                return false;
            }
        }
    }

    public boolean saveLastSimulation(DiamantsSimulationResult result) {
        DiamantsDeckConfigSnapshot cfg = result.getConfig();

        synchronized (ioLock) {
            ensureFolderExists();
            YamlConfiguration yaml = new YamlConfiguration();

            yaml.set("config_key", cfg.getConfigKey());
            yaml.set("config_signature", cfg.getConfigSignature());
            yaml.set("deck_size", cfg.getDeckSize());
            yaml.set("player_count", cfg.getPlayerCount());
            yaml.set("expeditions", cfg.getExpeditions());
            yaml.set("treasures", cfg.getTreasures());
            yaml.set("trap_types", cfg.getTrapTypesCount());
            yaml.set("diamond_cards", cfg.getDiamondCardsList());
            for (Map.Entry<DangerCard.DangerCardType, Integer> trap : cfg.getTrapCopies().entrySet()) {
                yaml.set("copies_per_trap." + trap.getKey().name(), trap.getValue());
            }

            yaml.set("iterations", result.getIterations());
            yaml.set("elapsed_ms", result.getElapsedMs());
            yaml.set("simulated_at", result.getSimulatedAt());

            yaml.set("metrics.expected_mean", round(result.getExpectedMean(), 2));
            yaml.set("metrics.expected_std", round(result.getExpectedStd(), 2));
            yaml.set("metrics.standard_error", round(result.getStandardError(), 4));
            yaml.set("metrics.median", round(result.getMedian(), 2));
            yaml.set("metrics.p25", round(result.getP25(), 2));
            yaml.set("metrics.p75", round(result.getP75(), 2));
            yaml.set("metrics.p90", round(result.getP90(), 2));
            yaml.set("metrics.winner_mean", round(result.getWinnerMean(), 2));
            yaml.set("metrics.loss_rate", round(result.getLossRate(), 4));
            yaml.set("metrics.avg_revealed_per_game", round(result.getAvgRevealedPerGame(), 2));
            yaml.set("metrics.avg_secured_per_game", round(result.getAvgSecuredPerGame(), 2));
            yaml.set("metrics.avg_death_round", round(result.getAvgDeathRound(), 2));
            yaml.set("metrics.avg_expedition_rounds", round(result.getAvgExpeditionRounds(), 2));
            yaml.set("metrics.avg_theoretical_double_danger_round", round(result.getAvgTheoreticalDoubleDangerRound(), 2));
            yaml.set("metrics.fatal_expedition_rate", round(result.getFatalExpeditionRate(), 4));

            double[] byExp = result.getAvgDeathRoundByExpedition();
            for (int i = 0; i < byExp.length; i++) {
                yaml.set("metrics.avg_death_round_by_expedition.expedition_" + (i + 1), round(byExp[i], 2));
            }

            try {
                yaml.save(lastSimulationFile);
                return true;
            } catch (IOException e) {
                logWarning("Impossible de sauvegarder la dernière simulation (" + lastSimulationFile.getPath() + ")", e);
                return false;
            }
        }
    }

    public File getCacheFile() {
        return cacheFile;
    }

    public File getLastSimulationFile() {
        return lastSimulationFile;
    }

    private void ensureFolderExists() {
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
    }

    private void logWarning(String message, Exception e) {
        if (logger != null) {
            logger.log(Level.WARNING, "[Diamants][SimDeck] " + message, e);
        }
    }

    public static double round(double value, int decimals) {
        if (!Double.isFinite(value)) return 0.0;
        double scale = Math.pow(10.0, decimals);
        return Math.round(value * scale) / scale;
    }

    @Getter
    @AllArgsConstructor
    public static class CachedEntry {
        private final String configKey;
        private final double expectedMean;
        private final double expectedStd;
        private final double median;
        private final double p25;
        private final double p75;
        private final double p90;
        private final double winnerMean;
        private final double lossRate;
        private final double standardError;
        private final double avgDeathRound;
        private final double avgExpeditionRounds;
        private final double avgTheoreticalDoubleDangerRound;
        private final int iterations;
        private final String simulatedAt;
    }
}
