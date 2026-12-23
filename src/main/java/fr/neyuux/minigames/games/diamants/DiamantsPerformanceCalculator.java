package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.EloRating;
import fr.neyuux.minigames.elo.MatchRecord;
import fr.neyuux.minigames.elo.performance_calculator.FfaPerformanceCalculator;
import fr.neyuux.minigames.elo.performance_calculator.PerformanceCalculator;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsSimulationStorage;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DiamantsPerformanceCalculator implements PerformanceCalculator {

    private static final double DEFAULT_STD_EXPECTED = 14.87; //D'après une simulation MonteCarlo de 900 000 parties avec un deck de base et un nombre de joueurs de référence
    private static final String CONFIG_FILE_NAME = "config.yml";


    private final PerformanceCalculator base = FfaPerformanceCalculator.INSTANCE;
    private final DiamantsSimulationStorage simStorage;

    private final double diamondsBonusWeight;

    public DiamantsPerformanceCalculator(DiamantsSimulationStorage simStorage) {
        this.simStorage = simStorage;

        File configFile = new File(Plugin.getInstance().getGameDataFolder(Games.DIAMANTS), CONFIG_FILE_NAME);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(configFile);

        if (!yaml.contains("weight_diamants_bonus_perf")) {
            yaml.set("weight_diamants_bonus_perf", 0.055);
            try {
                yaml.save(configFile);
            } catch (IOException e) {
                Plugin.getInstance().getLogger().log(Level.WARNING, "[DIAMANTS PERF CALCULATOR] Impossible de sauvegarder le fichier config.", e);
            }
        }

        this.diamondsBonusWeight = yaml.getDouble("weight_diamants_bonus_perf", 0.055);
    }


    @Override
    public Map<UUID, Double> calculate(MatchRecord record, Map<UUID, EloRating> currentRatings, EloConfig config) {
        Map<UUID, Double> perfs = base.calculate(record, currentRatings, config);
        Map<UUID, Integer> diamondsPerPlayer = new HashMap<>();
        double stdExpected = this.computeStdExpected(record);

        for (Map.Entry<UUID, Map<String, Object>> entry : record.getPlayerStats().entrySet()) {
            Object obj  = entry.getValue().get("chest_diamonds");

            if (obj instanceof Number)
                diamondsPerPlayer.put(entry.getKey(), ((Number)obj).intValue());
        }

        Map<UUID, Double> bonusPerPlayer = this.calculateDiamantsBonuses(diamondsPerPlayer, stdExpected);

        perfs.replaceAll((uuid, perf) -> clamp(perf + this.diamondsBonusWeight * bonusPerPlayer.get(uuid), -1.0, 1.0));
        return perfs;
    }

    private Map<UUID, Double> calculateDiamantsBonuses(Map<UUID, Integer> diamondsPerPlayer, double stdExpected) {
        Map<UUID, Double> bonusPerPlayer = new HashMap<>();

        double meanDiamonds = diamondsPerPlayer.values().stream().mapToInt(Integer::intValue).average().getAsDouble();

        for (UUID uuid : diamondsPerPlayer.keySet()) {

            double bonus = clamp((diamondsPerPlayer.get(uuid) - meanDiamonds) / stdExpected, -2.0, 2.0);

            bonusPerPlayer.put(uuid, bonus);
        }

        double meanBonuses = bonusPerPlayer.values().stream().mapToDouble(Double::doubleValue).average().getAsDouble();

        bonusPerPlayer.replaceAll((uuid, bonus) -> bonus - meanBonuses);

        return bonusPerPlayer;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private double computeStdExpected(MatchRecord record) {
        Logger logger = Plugin.getInstance().getLogger();

        if (this.simStorage == null) {
            logger.log(Level.WARNING, "[DIAMANTS PERF CALCULATOR] Impossible de récupérer les simulations.");
            return DEFAULT_STD_EXPECTED;
        }

        String deckConfigKey = (String) record.getMetadata().get("deck_config_key");
        DiamantsSimulationStorage.CachedEntry cachedConfigEntry = simStorage.get(deckConfigKey);

        if (cachedConfigEntry == null) {
            logger.log(Level.WARNING, "[DIAMANTS PERF CALCULATOR] Impossible de récupérer la simulation avec la config : " + deckConfigKey);
            return DEFAULT_STD_EXPECTED;
        }

        double std = cachedConfigEntry.getExpectedStd();
        return (std > 0.0 && Double.isFinite(std)) ? std : DEFAULT_STD_EXPECTED;
    }
}