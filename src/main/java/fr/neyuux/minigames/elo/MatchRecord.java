package fr.neyuux.minigames.elo;

import com.google.gson.Gson;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.elo.performance_calculator.FfaPerformanceCalculator;
import fr.neyuux.minigames.elo.performance_calculator.PerformanceCalculator;
import fr.neyuux.minigames.elo.performance_calculator.TeamPerformanceCalculator;
import lombok.Getter;

import javax.annotation.Nullable;
import java.util.*;

@Getter
public class MatchRecord {

    private static final Gson GSON = new Gson();

    private final Games game;
    private final List<List<UUID>> ranking;
    private final boolean ranked;
    private final boolean teamBased;
    private final long startedAtMs;
    private final long endedAtMs;
    private final Map<UUID, String> teamIds;
    private final Map<String, Object> metadata;
    private final Map<UUID, Map<String, Object>> playerStats;
    @Nullable
    private final PerformanceCalculator performanceCalculator;

    private MatchRecord(Builder builder) {
        this.game = builder.game;
        this.ranking = builder.ranking;
        this.ranked = builder.ranked;
        this.teamBased = builder.teamBased;
        this.startedAtMs = builder.startedAtMs;
        this.endedAtMs = builder.endedAtMs > 0 ? builder.endedAtMs : System.currentTimeMillis();
        this.teamIds = builder.teamIds;
        this.metadata = builder.metadata;
        this.playerStats = builder.playerStats;
        this.performanceCalculator = builder.performanceCalculator;
    }

    public static Builder builder(Games game, List<List<UUID>> ranking) {
        return new Builder(game, ranking);
    }

    public PerformanceCalculator resolvePerformanceCalculator() {
        if (this.performanceCalculator != null) {
            return this.performanceCalculator;
        }
        return this.teamBased ? TeamPerformanceCalculator.INSTANCE : FfaPerformanceCalculator.INSTANCE;
    }

    public int getDurationSeconds() {
        if (startedAtMs <= 0 || endedAtMs <= startedAtMs) return 0;
        return (int) ((endedAtMs - startedAtMs) / 1000L);
    }

    public int getTotalPlayers() {
        Set<UUID> unique = new HashSet<>();
        for (List<UUID> group : ranking) {
            if (group == null) continue;
            for (UUID uuid : group) {
                if (uuid != null) {
                    unique.add(uuid);
                }
            }
        }
        return unique.size();
    }

    @Nullable
    public String getMetadataJson() {
        return metadata.isEmpty() ? null : GSON.toJson(metadata);
    }

    @Nullable
    public String getPlayerStatsJson(UUID uuid) {
        Map<String, Object> stats = playerStats.get(uuid);
        return (stats == null || stats.isEmpty()) ? null : GSON.toJson(stats);
    }

    @Nullable
    public String getTeamId(UUID uuid) {
        return teamIds.get(uuid);
    }

    public static class Builder {
        private final Games game;
        private final List<List<UUID>> ranking;
        private boolean ranked = true;
        private boolean teamBased = false;
        private long startedAtMs = 0L;
        private long endedAtMs = 0L;
        private final Map<UUID, String> teamIds = new HashMap<>();
        private final Map<String, Object> metadata = new LinkedHashMap<>();
        private final Map<UUID, Map<String, Object>> playerStats = new HashMap<>();
        @Nullable
        private PerformanceCalculator performanceCalculator;

        private Builder(Games game, List<List<UUID>> ranking) {
            this.game = Objects.requireNonNull(game, "game");
            this.ranking = Objects.requireNonNull(ranking, "ranking");
        }

        public Builder ranked(boolean ranked) {
            this.ranked = ranked;
            return this;
        }

        public Builder teamBased(boolean teamBased) {
            this.teamBased = teamBased;
            return this;
        }

        public Builder performanceCalculator(@Nullable PerformanceCalculator performanceCalculator) {
            this.performanceCalculator = performanceCalculator;
            return this;
        }

        public Builder startedAt(long startedAtMs) {
            this.startedAtMs = startedAtMs;
            return this;
        }

        public Builder endedAt(long endedAtMs) {
            this.endedAtMs = endedAtMs;
            return this;
        }

        public Builder teamId(UUID playerUuid, String teamId) {
            if (playerUuid != null && teamId != null) {
                this.teamIds.put(playerUuid, teamId);
            }
            return this;
        }

        public Builder meta(String key, Object value) {
            if (key != null && value != null) {
                this.metadata.put(key, normalizeValue(value));
            }
            return this;
        }

        public Builder playerStat(UUID playerUuid, String key, Object value) {
            if (playerUuid != null && key != null && value != null) {
                this.playerStats.computeIfAbsent(playerUuid, k -> new LinkedHashMap<>()).put(key, normalizeValue(value));
            }
            return this;
        }

        private static Object normalizeValue(Object value) {
            // Avoid Gson 2.2.4 reflection errors on JDK internal collections (e.g. Collections$EmptyList) on Java 17+
            if (value instanceof List) {
                return new ArrayList<>((List<?>) value);
            }
            if (value instanceof Set) {
                return new LinkedHashSet<>((Set<?>) value);
            }
            return value;
        }

        public MatchRecord build() {
            return new MatchRecord(this);
        }
    }
}