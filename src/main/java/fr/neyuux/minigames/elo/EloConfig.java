package fr.neyuux.minigames.elo;

import lombok.Getter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Map;

@Getter
public class EloConfig {

    public static final String GLOBAL_GAME_ID = "GLOBAL";

    private final int startRankPoints;
    private final double startHiddenMmr;
    private final int lpPerDivision;
    private final int divisionsPerTier;
    private final int prodigyThreshold;
    private final int highRankMinProdigyPts;
    private final int theOneSlots;
    private final int paragonMaxSlots;

    private final double eloScale;
    private final int placementGames;
    private final double kPlacement;
    private final double kStandard;
    private final double kHighMmr;
    private final double highMmrThreshold;
    private final double minHiddenMmr;

    private final double mmrRefBase;
    private final double mmrRefPerLp;
    private final double lpBaseGain;
    private final double lpBaseLoss;
    private final double mmrDiffFactor;
    private final double mmrDiffClamp;
    private final int minWinLp;
    private final int maxWinLp;
    private final int minLossLp;
    private final int maxLossLp;

    private final int defaultReferencePlayers;
    private final double playerCountFactor;
    private final double playerCountMaxDelta;
    private final double teamSizeMmrHandicap;
    private final Map<String, GameEloSettings> gameSettings = new HashMap<>();

    /**
     * Constructeur avec valeurs par défaut (pratique pour les tests unitaires).
     */
    public EloConfig() {
        this.startRankPoints = 0;
        this.startHiddenMmr = 1100.0;
        this.lpPerDivision = 100;
        this.divisionsPerTier = 4;
        this.prodigyThreshold = 2800;
        this.highRankMinProdigyPts = 100;
        this.theOneSlots = 1;
        this.paragonMaxSlots = 5;

        this.eloScale = 400.0;
        this.placementGames = 10;
        this.kPlacement = 48.0;
        this.kStandard = 32.0;
        this.kHighMmr = 24.0;
        this.highMmrThreshold = 1900.0;
        this.minHiddenMmr = 100.0;

        this.mmrRefBase = 600.0;
        this.mmrRefPerLp = 0.5;
        this.lpBaseGain = 70;
        this.lpBaseLoss = 70.0;
        this.mmrDiffFactor = 0.0016;
        this.mmrDiffClamp = 700.0;
        this.minWinLp = 1;
        this.maxWinLp = 120;
        this.minLossLp = 1;
        this.maxLossLp = 75;

        this.defaultReferencePlayers = 6;
        this.playerCountFactor = 0.4;
        this.playerCountMaxDelta = 0.20;
        this.teamSizeMmrHandicap = 200.0;
    }

    public EloConfig(FileConfiguration config) {
        this.startRankPoints = config.getInt("elo.start-rank-points", 0);
        this.startHiddenMmr = config.getDouble("elo.start-hidden-mmr", 1100.0);
        this.lpPerDivision = Math.max(1, config.getInt("elo.lp-per-division", 100));
        this.divisionsPerTier = Math.max(1, config.getInt("elo.divisions-per-tier", 4));
        this.prodigyThreshold = config.getInt("elo.prodigy-threshold", 2800);
        this.highRankMinProdigyPts = config.getInt("elo.high-rank-min-prodigy-pts", 100);
        this.theOneSlots = Math.max(1, config.getInt("elo.the-one-slots", 1));
        this.paragonMaxSlots = Math.max(0, config.getInt("elo.paragon-max-slots", 5));

        this.eloScale = config.getDouble("elo.elo-scale", 400.0);
        this.placementGames = config.getInt("elo.placement-games", 10);
        this.kPlacement = config.getDouble("elo.k-placement", 48.0);
        this.kStandard = config.getDouble("elo.k-standard", 32.0);
        this.kHighMmr = config.getDouble("elo.k-high-mmr", 24.0);
        this.highMmrThreshold = config.getDouble("elo.high-mmr-threshold", 1900.0);
        this.minHiddenMmr = config.getDouble("elo.min-hidden-mmr", 100.0);

        this.mmrRefBase = config.getDouble("elo.mmr-ref-base", 600.0);
        this.mmrRefPerLp = config.getDouble("elo.mmr-ref-per-lp", 0.5);
        this.lpBaseGain = config.getDouble("elo.lp-base-gain", 70.0);
        this.lpBaseLoss = config.getDouble("elo.lp-base-loss", 70.0);
        this.mmrDiffFactor = config.getDouble("elo.mmr-diff-factor", 0.0016);
        this.mmrDiffClamp = config.getDouble("elo.mmr-diff-clamp", 700.0);
        this.minWinLp = config.getInt("elo.min-win-lp", 1);
        this.maxWinLp = config.getInt("elo.max-win-lp", 120);
        this.minLossLp = config.getInt("elo.min-loss-lp", 1);
        this.maxLossLp = config.getInt("elo.max-loss-lp", 75);

        this.defaultReferencePlayers = config.getInt("elo.default-reference-players", 6);
        this.playerCountFactor = config.getDouble("elo.player-count-factor", 0.4);
        this.playerCountMaxDelta = config.getDouble("elo.player-count-max-delta", 0.20);
        this.teamSizeMmrHandicap = config.getDouble("elo.team-size-mmr-handicap", 200.0);

        ConfigurationSection gamesSection = config.getConfigurationSection("elo.games");
        if (gamesSection != null) {
            for (String key : gamesSection.getKeys(false)) {
                ConfigurationSection sec = gamesSection.getConfigurationSection(key);
                if (sec == null) continue;
                double gain = sec.getDouble("lp-base-gain", this.lpBaseGain);
                double loss = sec.getDouble("lp-base-loss", this.lpBaseLoss);
                int refPlayers = Math.max(2, sec.getInt("reference-players", this.defaultReferencePlayers));
                this.gameSettings.put(key.toUpperCase(), new GameEloSettings(gain, loss, refPlayers));
            }
        }
    }

    public int getHighRankMinPoints() {
        return prodigyThreshold + highRankMinProdigyPts;
    }

    public int getPointsPerTier() {
        return lpPerDivision * divisionsPerTier;
    }

    public GameEloSettings getGameSettings(String gameId) {
        if (gameId != null) {
            GameEloSettings custom = gameSettings.get(gameId.toUpperCase());
            if (custom != null) return custom;
        }
        return new GameEloSettings(lpBaseGain, lpBaseLoss, defaultReferencePlayers);
    }

    @Getter
    public static class GameEloSettings {
        private final double lpBaseGain;
        private final double lpBaseLoss;
        private final int referencePlayers;

        public GameEloSettings(double lpBaseGain, double lpBaseLoss, int referencePlayers) {
            this.lpBaseGain = lpBaseGain;
            this.lpBaseLoss = lpBaseLoss;
            this.referencePlayers = referencePlayers;
        }
    }
}