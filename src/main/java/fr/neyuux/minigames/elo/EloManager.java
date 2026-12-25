package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.database.DatabaseManager;
import fr.neyuux.minigames.database.repositories.MatchRepository;
import fr.neyuux.minigames.database.repositories.PlayerRepository;
import fr.neyuux.minigames.database.repositories.RatingRepository;
import fr.neyuux.minigames.elo.performance_calculator.TeamPerformanceCalculator;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EloManager {

    private final Plugin plugin;
    private final DatabaseManager db;
    @Getter
    private final EloConfig config;
    @Getter
    private final EloCalculator calculator;

    private final PlayerRepository playerRepository;
    private final RatingRepository ratingRepository;
    private final MatchRepository matchRepository;

    private final Map<UUID, PlayerEloProfile> profileCache = new ConcurrentHashMap<>();
    private final Map<String, Map<UUID, RankTier>> dynamicTierCache = new ConcurrentHashMap<>();

    public EloManager(Plugin plugin, DatabaseManager db, EloConfig config) {
        this.plugin = plugin;
        this.db = db;
        this.config = config;
        this.calculator = new EloCalculator(config);

        this.playerRepository = new PlayerRepository(db);
        this.ratingRepository = new RatingRepository(db);
        this.matchRepository = new MatchRepository(db);
    }

    /**
     * Recalcule les rangs GLOBAL obsolètes puis charge le cache initial des rangs dynamiques (The One / Paragon).
     */
    public void init() {
        if (!db.isConnected()) {
            this.scheduleDisplayRefresh();
            return;
        }

        db.runWriteAsync(() -> {
            recalculateAllGlobalRatingsSync();
            refreshDynamicTiersSync(EloConfig.GLOBAL_GAME_ID);
            for (Games game : Games.values()) {
                if (game != Games.NONE) {
                    refreshDynamicTiersSync(game.name());
                }
            }
            this.scheduleDisplayRefresh();
        });
    }

    private void recalculateAllGlobalRatingsSync() {
        try {
            Map<UUID, Map<String, RatingRepository.RatingRow>> allByPlayer = ratingRepository.findAllGroupedByPlayer();
            List<RatingRepository.RatingRow> toUpdate = new ArrayList<>();

            for (Map.Entry<UUID, Map<String, RatingRepository.RatingRow>> entry : allByPlayer.entrySet()) {
                UUID uuid = entry.getKey();
                if (profileCache.containsKey(uuid)) continue;

                PlayerEloProfile temp = new PlayerEloProfile(uuid, "Inconnu");
                for (RatingRepository.RatingRow row : entry.getValue().values()) {
                    temp.putRating(EloRating.fromRow(row));
                }
                RatingRepository.RatingRow previous = entry.getValue().get(EloConfig.GLOBAL_GAME_ID);
                EloRating updated = temp.recalculateGlobal(config);
                if (ratingsDiffer(previous, updated)) {
                    toUpdate.add(updated.toRow());
                }
            }

            if (!toUpdate.isEmpty()) {
                ratingRepository.upsertBatch(toUpdate);
                getLogger().info("[Elo] " + toUpdate.size() + " classement(s) GLOBAL recalculé(s) sur l'ensemble des mini-jeux.");
            }
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "[Elo] Impossible de recalculer les classements GLOBAL au démarrage", e);
        }
    }

    private boolean ratingsDiffer(@Nullable RatingRepository.RatingRow prev, EloRating next) {
        if (prev == null) return true;
        return prev.getRankPoints() != next.getRankPoints()
                || prev.getPeakPoints() != next.getPeakPoints()
                || Math.abs(prev.getHiddenMmr() - next.getHiddenMmr()) > 1e-6
                || prev.getGamesPlayed() != next.getGamesPlayed()
                || prev.getWins() != next.getWins()
                || prev.getPodiums() != next.getPodiums();
    }

    public boolean isDatabaseConnected() {
        return db.isConnected();
    }

    /**
     * Appelé depuis AsyncPlayerPreLoginEvent (déjà hors thread principal).
     */
    public void preloadPlayer(UUID uuid, String name) {
        PlayerEloProfile existing = profileCache.get(uuid);
        if (existing != null && existing.isPersistenceSafe()) {
            existing.setLastName(name);
            if (db.isConnected() && name != null && !"Inconnu".equals(name)) {
                db.runWriteAsync(() -> {
                    try {
                        playerRepository.upsertPlayer(uuid, name);
                    } catch (SQLException e) {
                        getLogger().log(Level.WARNING, "[Elo] Impossible de mettre à jour le pseudo de " + name + " (" + uuid + ")", e);
                    }
                });
            }
            return;
        }

        PlayerEloProfile profile = new PlayerEloProfile(uuid, name);

        if (db.isConnected()) {
            try {
                if (name != null && !"Inconnu".equals(name)) {
                    playerRepository.upsertPlayer(uuid, name);
                }
                Map<String, RatingRepository.RatingRow> rows = ratingRepository.findAllByPlayer(uuid);
                for (RatingRepository.RatingRow row : rows.values()) {
                    profile.putRating(EloRating.fromRow(row));
                }
                profile.setPersistenceSafe(true);
            } catch (SQLException e) {
                getLogger().log(Level.WARNING, "[Elo] Impossible de charger le profil de " + name + " (" + uuid + ")", e);
                profile.setPersistenceSafe(false);
            }
        }

        profileCache.put(uuid, profile);
    }

    /**
     * Préchargement asynchrone pour un joueur déjà en ligne (ex: après un /reload).
     */
    public void preloadOnlinePlayerAsync(Player player) {
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        if (!db.isConnected()) {
            profileCache.putIfAbsent(uuid, new PlayerEloProfile(uuid, name));
            this.scheduleDisplayRefresh();
            return;
        }
        db.runAsync(() -> {
            preloadPlayer(uuid, name);
            this.scheduleDisplayRefresh();
            if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (player.isOnline() && plugin.getScoreboardManager() != null) {
                        plugin.getScoreboardManager().updateBoard(player);
                    }
                });
            }
        });
    }

    public void unloadPlayer(UUID uuid) {
        profileCache.remove(uuid);
    }

    public void purgeOfflineProfiles() {
        profileCache.keySet().removeIf(uuid -> Bukkit.getPlayer(uuid) == null);
    }

    /**
     * Lecture synchrone instantanée depuis le cache mémoire (jamais de SQL).
     */
    public PlayerEloProfile getProfile(UUID uuid) {
        return profileCache.computeIfAbsent(uuid, id -> {
            OfflinePlayer op = Bukkit.getOfflinePlayer(id);
            String name = (op != null && op.getName() != null) ? op.getName() : "Inconnu";
            PlayerEloProfile fallback = new PlayerEloProfile(id, name);
            fallback.setPersistenceSafe(!db.isConnected());
            return fallback;
        });
    }

    public EloRating getRating(UUID uuid, String gameId) {
        return getProfile(uuid).getOrCreateRating(gameId, config);
    }

    public EloRating getRating(UUID uuid, Games game) {
        return getRating(uuid, game.name());
    }

    public EloRating getGlobalRating(UUID uuid) {
        return getProfile(uuid).getGlobalRating(config);
    }

    public RankDisplay resolveRank(UUID uuid, String gameId, int rankPoints) {
        Map<UUID, RankTier> overrides = dynamicTierCache.get(gameId);
        RankTier override = (overrides != null) ? overrides.get(uuid) : null;
        return RankDisplay.resolve(rankPoints, config, override);
    }

    public RankDisplay getRankDisplay(UUID uuid, String gameId) {
        EloRating rating = getRating(uuid, gameId);
        return resolveRank(uuid, gameId, rating.getRankPoints());
    }

    public RankDisplay getGlobalRankDisplay(UUID uuid) {
        return getRankDisplay(uuid, EloConfig.GLOBAL_GAME_ID);
    }

    /**
     * Enregistre le résultat d'une partie :
     * - Ignore les parties à moins de 2 joueurs (tests / solo) sans rien sauvegarder en base.
     * - Calcule les deltas immédiatement en mémoire (0 ms de blocage sur le main thread).
     * - Persiste les ratings + l'historique du match en asynchrone dans MySQL.
     */
    public Map<UUID, EloDelta> recordMatch(MatchRecord record) {
        if (record == null || record.getGame() == Games.NONE || record.getTotalPlayers() < 2) {
            return Collections.emptyMap();
        }

        String gameId = record.getGame().name();
        Map<UUID, EloRating> currentRatings = new LinkedHashMap<>();
        Map<UUID, String> playerNames = new LinkedHashMap<>();

        for (List<UUID> group : record.getRanking()) {
            if (group == null) continue;
            for (UUID uuid : group) {
                if (uuid == null || currentRatings.containsKey(uuid)) continue;
                PlayerEloProfile profile = getProfile(uuid);
                currentRatings.put(uuid, profile.getOrCreateRating(gameId, config).copy());
                playerNames.put(uuid, profile.getLastName());
            }
        }

        if (currentRatings.size() < 2) {
            return Collections.emptyMap();
        }

        Map<UUID, EloDelta> deltas = new LinkedHashMap<>();
        List<RatingRepository.RatingRow> ratingsToSave = new ArrayList<>();
        List<MatchRepository.MatchPlayerInsert> matchPlayersToSave = new ArrayList<>();

        boolean hasEnoughOpponents = record.isTeamBased()
                ? countDistinctTeams(record, currentRatings.keySet()) >= 2
                : currentRatings.size() >= 2;
        boolean applyElo = record.isRanked() && hasEnoughOpponents;

        if (applyElo) {
            Map<UUID, EloCalculator.CalculationResult> calcResults = calculator.calculate(record, currentRatings);

            for (EloCalculator.CalculationResult res : calcResults.values()) {
                UUID uuid = res.getPlayerUuid();
                PlayerEloProfile profile = getProfile(uuid);

                RankDisplay rankBefore = resolveRank(uuid, gameId, res.getBefore().getRankPoints());

                // Mise à jour du cache mémoire (mini-jeu + GLOBAL)
                EloRating updatedGlobal;
                boolean canPersist;
                synchronized (profile) {
                    profile.putRating(res.getAfter());
                    updatedGlobal = profile.recalculateGlobal(config).copy();
                    canPersist = profile.isPersistenceSafe();
                }

                RankDisplay rankAfter = resolveRank(uuid, gameId, res.getAfter().getRankPoints());

                deltas.put(uuid, new EloDelta(
                        uuid,
                        res.getPlacement(),
                        res.getBefore().getRankPoints(),
                        res.getAfter().getRankPoints(),
                        res.getPointsDelta(),
                        res.getBefore().getHiddenMmr(),
                        res.getAfter().getHiddenMmr(),
                        rankBefore,
                        rankAfter
                ));

                if (canPersist) {
                    ratingsToSave.add(res.getAfter().toRow());
                    ratingsToSave.add(updatedGlobal.toRow());
                } else {
                    getLogger().warning("[Elo] Sauvegarde des ratings ignorée pour " + profile.getLastName()
                            + " (" + uuid + ") : profil non préchargé depuis la BDD.");
                }

                matchPlayersToSave.add(new MatchRepository.MatchPlayerInsert(
                        uuid,
                        res.getPlacement(),
                        record.getTeamId(uuid),
                        res.getBefore().getRankPoints(),
                        res.getAfter().getRankPoints(),
                        res.getPointsDelta(),
                        res.getBefore().getHiddenMmr(),
                        res.getAfter().getHiddenMmr(),
                        record.getPlayerStatsJson(uuid)
                ));
            }

        } else {
            // Partie non classée ou sans assez d'équipes adverses : on enregistre uniquement l'historique sans toucher à l'Elo
            Map<UUID, Integer> placements = EloCalculator.computePlacements(
                    record.getRanking(),
                    record.getTeamIds(),
                    record.isTeamBased()
            );
            for (Map.Entry<UUID, Integer> entry : placements.entrySet()) {
                UUID uuid = entry.getKey();
                EloRating current = currentRatings.get(uuid);
                if (current == null) continue;
                matchPlayersToSave.add(new MatchRepository.MatchPlayerInsert(
                        uuid,
                        entry.getValue(),
                        record.getTeamId(uuid),
                        current.getRankPoints(),
                        current.getRankPoints(),
                        0,
                        current.getHiddenMmr(),
                        current.getHiddenMmr(),
                        record.getPlayerStatsJson(uuid)
                ));
            }
        }

        MatchRepository.MatchInsert matchInsert = new MatchRepository.MatchInsert(
                gameId,
                applyElo,
                currentRatings.size(),
                record.getDurationSeconds(),
                record.getStartedAtMs(),
                record.getEndedAtMs(),
                record.getMetadataJson()
        );

        if (db.isConnected()) {
            db.runWriteAsync(() -> {
                try {
                    for (Map.Entry<UUID, String> entry : playerNames.entrySet()) {
                        String playerName = entry.getValue();
                        if (playerName != null && !"Inconnu".equals(playerName)) {
                            playerRepository.upsertPlayer(entry.getKey(), playerName);
                        }
                    }
                    if (!ratingsToSave.isEmpty()) {
                        ratingRepository.upsertBatch(ratingsToSave);
                    }
                    matchRepository.insertMatch(matchInsert, matchPlayersToSave);

                    if (applyElo) {
                        refreshDynamicTiersSync(gameId);
                        refreshDynamicTiersSync(EloConfig.GLOBAL_GAME_ID);
                        this.scheduleDisplayRefresh();
                    }
                } catch (SQLException e) {
                    getLogger().log(Level.SEVERE, "[Elo] Erreur lors de la sauvegarde du match " + gameId, e);
                }
            });
        } else if (applyElo) {
            this.scheduleDisplayRefresh();
        }

        return deltas;
    }

    /**
     * Recherche un profil par pseudo (cache si en ligne, sinon requête MySQL asynchrone).
     */
    public CompletableFuture<Optional<PlayerEloProfile>> fetchProfileByNameAsync(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null && profileCache.containsKey(online.getUniqueId())) {
            return CompletableFuture.completedFuture(Optional.of(profileCache.get(online.getUniqueId())));
        }

        if (!db.isConnected()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        return db.supplyAsync(() -> {
            try {
                Optional<PlayerRepository.PlayerIdentity> optIdentity = playerRepository.findByName(name);
                if (!optIdentity.isPresent()) {
                    return Optional.empty();
                }
                PlayerRepository.PlayerIdentity identity = optIdentity.get();
                PlayerEloProfile profile = new PlayerEloProfile(identity.getUuid(), identity.getLastName());
                Map<String, RatingRepository.RatingRow> rows = ratingRepository.findAllByPlayer(identity.getUuid());
                for (RatingRepository.RatingRow row : rows.values()) {
                    profile.putRating(EloRating.fromRow(row));
                }
                return Optional.of(profile);
            } catch (SQLException e) {
                getLogger().log(Level.WARNING, "[Elo] Erreur lors de la recherche du joueur " + name, e);
                return Optional.empty();
            }
        });
    }

    /**
     * Récupère le classement top pour un jeu donné (ou GLOBAL) en asynchrone.
     */
    public CompletableFuture<List<LeaderboardEntry>> fetchTopAsync(String gameId, int limit, long offset) {
        if (!db.isConnected()) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        return db.supplyAsync(() -> {
            try {
                List<RatingRepository.LeaderboardRow> rows = ratingRepository.findTop(gameId, limit, offset);
                List<LeaderboardEntry> entries = new ArrayList<>(rows.size());
                for (RatingRepository.LeaderboardRow row : rows) {
                    RankDisplay display = resolveRank(row.getPlayerUuid(), gameId, row.getRankPoints());
                    entries.add(new LeaderboardEntry(
                            row.getPosition(),
                            row.getPlayerUuid(),
                            row.getLastName(),
                            row.getRankPoints(),
                            row.getPeakPoints(),
                            row.getHiddenMmr(),
                            row.getGamesPlayed(),
                            row.getWins(),
                            row.getPodiums(),
                            display
                    ));
                }
                return entries;
            } catch (SQLException e) {
                getLogger().log(Level.WARNING, "[Elo] Erreur lors de la récupération du top " + gameId, e);
                return Collections.emptyList();
            }
        });
    }

    public CompletableFuture<List<MatchRepository.DetailedMatchHistoryRow>> fetchMatchHistoryAsync(
            UUID playerUuid, @Nullable String gameId, int limit, int offset
    ) {
        if (!db.isConnected()) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        String filter = (gameId == null || EloConfig.GLOBAL_GAME_ID.equalsIgnoreCase(gameId)) ? null : gameId;
        return db.supplyAsync(() -> {
            try {
                return matchRepository.findDetailedMatchesByPlayer(playerUuid, filter, limit, offset);
            } catch (SQLException e) {
                getLogger().log(Level.WARNING, "[Elo] Erreur lors de la récupération de l'historique de " + playerUuid, e);
                return Collections.emptyList();
            }
        });
    }

    public CompletableFuture<List<MatchRepository.MatchPlayerDetailRow>> fetchMatchPlayersAsync(long matchId) {
        if (!db.isConnected()) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        return db.supplyAsync(() -> {
            try {
                return matchRepository.findMatchPlayers(matchId);
            } catch (SQLException e) {
                getLogger().log(Level.WARNING, "[Elo] Erreur lors de la récupération des joueurs du match #" + matchId, e);
                return Collections.emptyList();
            }
        });
    }

    /**
     * Modifie l'Elo (rankPoints) d'un joueur pour un mini-jeu.
     * Si syncMmr == true, ajuste automatiquement le MMR caché au MMR de référence de ce rang.
     */
    public CompletableFuture<Optional<EloRating>> setPlayerEloAsync(String targetName, Games game, int newPoints, boolean syncMmr) {
        if (game == Games.NONE) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        int safePoints = Math.max(0, newPoints);

        return fetchProfileByNameAsync(targetName).thenCompose(optProfile -> {
            if (!optProfile.isPresent()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }

            PlayerEloProfile fetched = optProfile.get();
            PlayerEloProfile profile = profileCache.getOrDefault(fetched.getPlayerUuid(), fetched);
            if (db.isConnected() && !profile.isPersistenceSafe()) {
                getLogger().warning("[Elo] Modification d'Elo refusée pour " + targetName + " : profil non préchargé depuis la BDD.");
                return CompletableFuture.completedFuture(Optional.empty());
            }

            EloRating previousRating;
            EloRating previousGlobal;
            EloRating snapshot;
            EloRating globalSnapshot;
            synchronized (profile) {
                previousRating = profile.getOrCreateRating(game, config).copy();
                previousGlobal = profile.getGlobalRating(config).copy();

                EloRating updated = previousRating.copy();
                updated.setRankPoints(safePoints);
                updated.setPeakPoints(Math.max(updated.getPeakPoints(), safePoints));

                if (syncMmr) {
                    double refMmr = Math.max(config.getMinHiddenMmr(), calculator.computeReferenceMmr(safePoints));
                    updated.setHiddenMmr(refMmr);
                }

                profile.putRating(updated);
                globalSnapshot = profile.recalculateGlobal(config).copy();
                snapshot = updated.copy();
            }

            if (!db.isConnected()) {
                this.scheduleDisplayRefresh();
                return CompletableFuture.completedFuture(Optional.of(snapshot));
            }

            return db.supplyWriteAsync(() -> {
                try {
                    ratingRepository.upsertBatch(Arrays.asList(snapshot.toRow(), globalSnapshot.toRow()));
                    refreshDynamicTiersSync(game.name());
                    refreshDynamicTiersSync(EloConfig.GLOBAL_GAME_ID);
                    this.scheduleDisplayRefresh();
                    return Optional.of(snapshot);
                } catch (SQLException e) {
                    synchronized (profile) {
                        profile.putRating(previousRating);
                        profile.putRating(previousGlobal);
                    }
                    getLogger().log(Level.SEVERE, "[Elo] Erreur lors de la modification d'Elo pour " + targetName, e);
                    return Optional.empty();
                }
            });
        });
    }

    /**
     * Modifie directement le MMR caché d'un joueur pour un mini-jeu.
     */
    public CompletableFuture<Optional<EloRating>> setPlayerMmrAsync(String targetName, Games game, double newMmr) {
        if (game == Games.NONE || !Double.isFinite(newMmr)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        double safeMmr = Math.max(config.getMinHiddenMmr(), newMmr);

        return fetchProfileByNameAsync(targetName).thenCompose(optProfile -> {
            if (!optProfile.isPresent()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }

            PlayerEloProfile fetched = optProfile.get();
            PlayerEloProfile profile = profileCache.getOrDefault(fetched.getPlayerUuid(), fetched);
            if (db.isConnected() && !profile.isPersistenceSafe()) {
                getLogger().warning("[Elo] Modification de MMR refusée pour " + targetName + " : profil non préchargé depuis la BDD.");
                return CompletableFuture.completedFuture(Optional.empty());
            }

            EloRating previousRating;
            EloRating previousGlobal;
            EloRating snapshot;
            EloRating globalSnapshot;
            synchronized (profile) {
                previousRating = profile.getOrCreateRating(game, config).copy();
                previousGlobal = profile.getGlobalRating(config).copy();

                EloRating updated = previousRating.copy();
                updated.setHiddenMmr(safeMmr);

                profile.putRating(updated);
                globalSnapshot = profile.recalculateGlobal(config).copy();
                snapshot = updated.copy();
            }

            if (!db.isConnected()) {
                return CompletableFuture.completedFuture(Optional.of(snapshot));
            }

            return db.supplyWriteAsync(() -> {
                try {
                    ratingRepository.upsertBatch(Arrays.asList(snapshot.toRow(), globalSnapshot.toRow()));
                    return Optional.of(snapshot);
                } catch (SQLException e) {
                    synchronized (profile) {
                        profile.putRating(previousRating);
                        profile.putRating(previousGlobal);
                    }
                    getLogger().log(Level.SEVERE, "[Elo] Erreur lors de la modification de MMR pour " + targetName, e);
                    return Optional.empty();
                }
            });
        });
    }

    private void refreshDynamicTiersSync(String gameId) {
        try {
            List<RatingRepository.HighRankCandidate> candidates =
                    ratingRepository.findHighRankCandidates(gameId, config.getHighRankMinPoints());
            Map<UUID, RankTier> resolved = calculator.resolveDynamicTiers(candidates);
            dynamicTierCache.put(gameId, resolved);
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "[Elo] Impossible de rafraîchir les rangs Paragon/The One pour " + gameId, e);
        }
    }

    private void scheduleDisplayRefresh() {
        if (!plugin.isEnabled()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!plugin.isEnabled()) return;
            if (plugin.getEloDisplayManager() != null) {
                plugin.getEloDisplayManager().refreshAll();
                if (plugin.getEloDisplayManager().shouldDisplay() && plugin.getScoreboardManager() != null) {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        plugin.getScoreboardManager().updateBoard(player);
                    }
                }
            }
        });
    }

    private int countDistinctTeams(MatchRecord record, Set<UUID> participants) {
        Set<String> teams = new HashSet<>();
        for (UUID uuid : participants) {
            teams.add(TeamPerformanceCalculator.resolveTeamKey(uuid, record.getTeamIds()));
        }
        return teams.size();
    }

    private Logger getLogger() {
        return plugin.getLogger();
    }
}