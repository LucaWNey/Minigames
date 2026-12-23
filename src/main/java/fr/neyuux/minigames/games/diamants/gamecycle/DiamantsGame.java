package fr.neyuux.minigames.games.diamants.gamecycle;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.elo.EloDelta;
import fr.neyuux.minigames.elo.MatchRecord;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.DiamantsPerformanceCalculator;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.config.Deck;
import fr.neyuux.minigames.games.diamants.rooms.DRoomManager;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsDeckConfigSnapshot;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsSimulationStorage;
import fr.neyuux.minigames.games.diamants.traps.DTrapManager;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.TeamManager;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import org.bukkit.*;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

@Getter
public class DiamantsGame {

    private final Diamants diamants;
    @lombok.Getter(lombok.AccessLevel.NONE)
    private final Map<UUID, DPlayer> playersByUuid = new LinkedHashMap<>();
    private final Deck deck;
    private final DRoomManager roomManager;
    private final DTrapManager trapManager;

    private int currentExpeditionNumber = 0;
    private Expedition currentExpedition;
    private int treasureCount = 0;
    private final List<String> fatalTrapsTriggered = new ArrayList<>();
    private int totalRounds = 0;
    private int totalDiamondsLost = 0;
    private boolean podiumRevealed = false;
    private final List<List<DPlayer>> finalRanking = new ArrayList<>();
    private long matchStartedAtMs = 0L;
    private Map<UUID, EloDelta> lastMatchDeltas = Collections.emptyMap();
    private final List<BukkitTask> endGameTasks = new ArrayList<>();
    private WaitTask endGameWaitTask;

    public DiamantsGame(Diamants diamants) {
        this.diamants = diamants;
        Plugin.getInstance().getGameManager().getPlayingPlayers().stream()
                .filter(GamePlayer::isOnline)
                .map(gamePlayer -> (DPlayer) gamePlayer)
                .forEach(dp -> this.playersByUuid.put(dp.getPlayerUuid(), dp));
        this.deck = new Deck();
        this.roomManager = new DRoomManager();
        this.trapManager = new DTrapManager();
    }

    public void start() {
        deck.fillDefault();
        deck.shuffle();
        treasureCount = 0;
        fatalTrapsTriggered.clear();
        totalRounds = 0;
        totalDiamondsLost = 0;
        currentExpeditionNumber = 0;

        TeamManager teamManager = Plugin.getInstance().getGameManager().getTeamManager();
        for (DPlayer player : playersByUuid.values()) {
            player.resetForNewGame();
            if (player.getTeam() == null) {
                GameTeam team = teamManager.createTeam();
                if (team != null) {
                    team.join(player);
                }
            }
        }

        Location entranceSpawn = roomManager.getEntranceRoom() != null ? roomManager.getEntranceRoom().getSpawn() : null;
        if (entranceSpawn != null && entranceSpawn.getWorld() != null) {
            entranceSpawn.getWorld().setTime(18000L);
        }
        this.podiumRevealed = false;
        this.matchStartedAtMs = System.currentTimeMillis();
        this.lastMatchDeltas = Collections.emptyMap();
        startNextExpedition();
    }

    public void removeParticipant(DPlayer dp) {
        if (dp == null) return;
        this.playersByUuid.remove(dp.getPlayerUuid());
        dp.setTempSpectator(false);
        if (dp.getTeam() != null) {
            GameTeam team = dp.getTeam();
            team.leave(dp);
            if (team.getPlayers().isEmpty()) {
                Plugin.getInstance().getGameManager().getTeamManager().removeTeam(team);
            }
        }
        if (currentExpedition != null) {
            currentExpedition.removePlayer(dp);
        }
    }

    public void startNextExpedition() {
        if (currentExpeditionNumber >= Diamants.CONFIG.getExpeditionsCount()) {
            endGame();
            return;
        }

        List<DPlayer> activePlayers = playersByUuid.values().stream()
                .filter(p -> !p.isSpectator() && p.getPlayer() != null && p.getPlayer().isOnline())
                .collect(Collectors.toList());

        if (activePlayers.isEmpty()) {
            endGame();
            return;
        }

        for (DPlayer dp : activePlayers) {
            dp.resetForNewExpedition();
            Player p = dp.getPlayer();
            if (p != null) {
                p.getInventory().clear();
                p.updateInventory();
                if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                    p.setSpectatorTarget(null);
                }
                p.removePotionEffect(PotionEffectType.BLINDNESS);
                p.removePotionEffect(PotionEffectType.POISON);
                p.setGameMode(GameMode.ADVENTURE);
                p.setHealth(p.getMaxHealth());
                p.setFoodLevel(20);
                GameManager.applyBaseEffects(p);
            }
        }

        currentExpeditionNumber++;

        Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§l=== EXPÉDITION #" + currentExpeditionNumber + " DÉMARRÉE ===");

        currentExpedition = new Expedition(this, currentExpeditionNumber, activePlayers);
        currentExpedition.start();
    }

    public void handleParticipantReconnect(DPlayer dp) {
        Player p = dp.getPlayer();
        if (p == null) return;

        if (Plugin.getInstance().getGameManager().getCurrentState() == GameState.FINISHED) {
            dp.setTempSpectator(false);
            p.getInventory().clear();
            p.updateInventory();
            if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                p.setSpectatorTarget(null);
            }
            p.removePotionEffect(PotionEffectType.BLINDNESS);
            p.removePotionEffect(PotionEffectType.POISON);
            p.setGameMode(GameMode.ADVENTURE);
            p.setHealth(p.getMaxHealth());
            p.setFoodLevel(20);
            GameManager.applyBaseEffects(p);
            if (roomManager.getPodiumSpawn() != null) {
                p.teleport(roomManager.getPodiumSpawn());
            }
            NMSUtils.refreshViewerAfterTeleport(p);
            NMSUtils.refreshTargetForAllViewers(p);
            Plugin.getInstance().getScoreboardManager().updateBoard(p);
            return;
        }

        if (currentExpedition != null) {
            currentExpedition.setTempSpectator(dp);
            Location specTarget = currentExpedition.getSpectatorJoinLocation();
            if (specTarget != null) {
                p.teleport(specTarget);
            }
            currentExpedition.syncSpectatorVisibility(p);
            trapManager.showActiveTrapTo(p);
            p.sendMessage(Plugin.getPrefix() + "§eTu es spectateur temporaire jusqu'à la fin de cette expédition, tu reprendras à la suivante !");
            Plugin.getInstance().getScoreboardManager().updateBoard(p);
        }
    }

    public void onExpeditionFinished() {
        currentExpedition = null;
        startNextExpedition();
    }

    public void incrementTreasureCount() {
        this.treasureCount++;
    }

    public void recordFatalTrap(DangerCard.DangerCardType type) {
        if (type != null) {
            this.fatalTrapsTriggered.add(type.name());
        }
    }

    public void incrementTotalRounds() {
        this.totalRounds++;
    }

    public void addDiamondsLost(int amount) {
        if (amount > 0) {
            this.totalDiamondsLost += amount;
        }
    }

    public void forceStop() {
        if (currentExpedition != null) {
            currentExpedition.cancel();
            currentExpedition = null;
        }
        trapManager.cleanupCurrentTrap();
        if (endGameWaitTask != null) {
            endGameWaitTask.cancel();
            endGameWaitTask = null;
        }
        for (BukkitTask task : endGameTasks) {
            if (task != null) task.cancel();
        }
        endGameTasks.clear();
    }

    public void endGame() {
        if (Plugin.getInstance().getGameManager().getCurrentState() == GameState.FINISHED) {
            return;
        }
        forceStop();
        Plugin.getInstance().getGameManager().setCurrentState(GameState.FINISHED);
        this.podiumRevealed = false;

        // Calcul du classement groupé par score décroissant (inclut les participants déconnectés sur leur coffre)
        this.finalRanking.clear();
        TreeMap<Integer, List<DPlayer>> grouped = new TreeMap<>(Collections.reverseOrder());
        for (DPlayer dp : playersByUuid.values()) {
            grouped.computeIfAbsent(dp.getChestDiamonds(), k -> new ArrayList<>()).add(dp);
        }
        this.finalRanking.addAll(grouped.values());

        // Conversion du classement DPlayer -> UUID + stats individuelles pour l'historique
        List<List<UUID>> uuidRanking = new ArrayList<>();

        for (List<DPlayer> group : this.finalRanking) {
            List<UUID> uuidGroup = new ArrayList<>(group.size());
            for (DPlayer dp : group) {
                uuidGroup.add(dp.getPlayerUuid());
            }
            uuidRanking.add(uuidGroup);
        }

        @Nullable
        DiamantsSimulationStorage simStorage = diamants.getDiamantsSimulationStorage();
        MatchRecord.Builder recordBuilder = MatchRecord.builder(Games.DIAMANTS, uuidRanking)
                .ranked(true)
                .performanceCalculator(new DiamantsPerformanceCalculator(simStorage))
                .startedAt(this.matchStartedAtMs)
                .endedAt(System.currentTimeMillis())
                .meta("expeditions_played", this.currentExpeditionNumber)
                .meta("expeditions_configured", Diamants.CONFIG.getExpeditionsCount())
                .meta("treasures_claimed", this.treasureCount)
                .meta("fatal_traps_triggered", new ArrayList<>(this.fatalTrapsTriggered))
                .meta("total_rounds", this.totalRounds)
                .meta("total_diamonds_lost", this.totalDiamondsLost);

        String deckConfigKey = DiamantsDeckConfigSnapshot.fromConfiguration(
                Diamants.CONFIG,
                this.playersByUuid.size()
        ).getConfigKey();
        recordBuilder.meta("deck_config_key", deckConfigKey);

        if (simStorage != null) {
            DiamantsSimulationStorage.CachedEntry expected = simStorage.get(deckConfigKey);
            if (expected != null) {
                recordBuilder.meta("expected_diamonds_mean", expected.getExpectedMean());
                recordBuilder.meta("expected_diamonds_std", expected.getExpectedStd());
            }
        }

        for (List<DPlayer> group : this.finalRanking) {
            for (DPlayer dp : group) {
                recordBuilder.playerStat(dp.getPlayerUuid(), "chest_diamonds", dp.getChestDiamonds());
                recordBuilder.playerStat(dp.getPlayerUuid(), "diamonds_lost_in_pocket", dp.getDiamondsLostInPocket());
                recordBuilder.playerStat(dp.getPlayerUuid(), "trap_deaths", dp.getTrapDeaths());
                recordBuilder.playerStat(dp.getPlayerUuid(), "total_returns", dp.getTotalReturns());
                recordBuilder.playerStat(dp.getPlayerUuid(), "solo_returns", dp.getSoloReturns());
                recordBuilder.playerStat(dp.getPlayerUuid(), "treasures_claimed", dp.getTreasuresClaimed());
                recordBuilder.playerStat(dp.getPlayerUuid(), "max_pocket_banked", dp.getMaxPocketBanked());
                recordBuilder.playerStat(dp.getPlayerUuid(), "rounds_survived", dp.getRoundsSurvived());
            }
        }

        this.lastMatchDeltas = this.diamants.recordMatch(recordBuilder.build());

        Location podiumSpawn = roomManager.getPodiumSpawn();
        Title endTitle = Title.builder()
                .title("§6§lFIN DE LA PARTIE")
                .subtitle("§7Révélation du podium...")
                .fadeInTime(10)
                .showTime(40)
                .fadeOutTime(10)
                .build();

        if (podiumSpawn != null)
            podiumSpawn.getWorld().setTime(0);

        for (Player p : Bukkit.getOnlinePlayers()) {
            Optional<GamePlayer> optGp = Plugin.getInstance().getGameManager().getPlayer(p);
            boolean isGameSpec = optGp.map(GamePlayer::isSpectator).orElse(true)
                    || !optGp.filter(gp -> this.playersByUuid.containsKey(gp.getPlayerUuid())).isPresent();

            if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                p.setSpectatorTarget(null);
            }

            if (isGameSpec) {
                p.getInventory().clear();
                p.updateInventory();
                p.setGameMode(GameMode.SPECTATOR);
                GameManager.applyBaseEffects(p);
            } else {
                ((DPlayer) optGp.get()).setTempSpectator(false);
                p.getInventory().clear();
                p.updateInventory();
                p.setGameMode(GameMode.ADVENTURE);
                p.setHealth(p.getMaxHealth());
                p.setFoodLevel(20);
                GameManager.applyBaseEffects(p);
            }

            if (podiumSpawn != null) {
                p.teleport(podiumSpawn);
            }
            endTitle.send(p);
            p.playSound(p.getLocation(), Sound.CHICKEN_EGG_POP, 1.2f, 1.0f);
            Plugin.getInstance().getScoreboardManager().updateBoard(p);
        }
        NMSUtils.refreshAllViewersAfterTeleport();

        // révélation progressive du podium
        long delay = 50L; // suspense initial

        if (finalRanking.size() >= 3) {
            scheduleEndTask(delay, () -> revealPodiumStep(3, finalRanking.get(2), roomManager.getPodiumThird(), "§6#3", 0.9f));
            delay += 40L;
        }

        if (finalRanking.size() >= 2) {
            scheduleEndTask(delay, () -> revealPodiumStep(2, finalRanking.get(1), roomManager.getPodiumSecond(), "§7#2", 1.1f));
            delay += 40L;
        }

        if (!finalRanking.isEmpty()) {
            scheduleEndTask(delay, () -> revealWinner(finalRanking.get(0)));
        }

        // task de end
        scheduleEndTask(delay + 20L, () -> {
            this.endGameWaitTask = new WaitTask(12, () -> {
                this.endGameWaitTask = null;
                Plugin.getInstance().getGameManager().stopGame();
            })
                    .actionBar("diamants_end", t -> "§7Retour au jeu dans §e" + t + "s")
                    .start();
        });
    }

    private void revealPodiumStep(int rank, List<DPlayer> group, Location stepLoc, String rankPrefix, float pitch) {
        teleportGroupToStep(group, stepLoc);

        String names = formatGroupNames(group);
        int score = group.get(0).getChestDiamonds();

        Bukkit.broadcastMessage(Plugin.getPrefix() + rankPrefix + " " + names + " §8- §b" + score + " diamants");
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.LEVEL_UP, 1.0f, pitch);
        }
    }

    private void revealWinner(List<DPlayer> winners) {
        Location firstStep = roomManager.getPodiumFirst();
        teleportGroupToStep(winners, firstStep);

        String winnerNames = formatGroupNames(winners);
        int score = winners.get(0).getChestDiamonds();
        boolean tie = winners.size() > 1;

        Title winTitle = Title.builder()
                .title(tie ? "§6§lVAINQUEURS !" : "§6§lVAINQUEUR !")
                .subtitle(winnerNames + " §8(§b" + score + " ◆§8)")
                .fadeInTime(10)
                .showTime(70)
                .fadeOutTime(20)
                .build();

        this.podiumRevealed = true;

        for (Player p : Bukkit.getOnlinePlayers()) {
            winTitle.send(p);
            p.playSound(p.getLocation(), Sound.WITHER_DEATH, 1.0f, 1.0f);
            Plugin.getInstance().getScoreboardManager().updateBoard(p);
        }

        broadcastFinalRanking();
        launchCelebrationFireworks(firstStep);
    }

    private void broadcastFinalRanking() {
        Bukkit.broadcastMessage("§8§m----------------------------------------");
        Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§lCLASSEMENT FINAL");
        Bukkit.broadcastMessage("");

        String[] rankColors = {"§6§l#1", "§7§l#2", "§c§l#3"};
        for (int i = 0; i < finalRanking.size(); i++) {
            List<DPlayer> group = finalRanking.get(i);
            String prefix = (i < rankColors.length) ? rankColors[i] : "§8#" + (i + 1);
            int score = group.get(0).getChestDiamonds();

            for (DPlayer dp : group) {
                String col = dp.getTeamColor() != null ? dp.getTeamColor() : "§f";
                EloDelta delta = lastMatchDeltas.get(dp.getPlayerUuid());
                String eloSuffix = (delta != null)
                        ? " §8| " + delta.getRankAfter().formatShort() + " " + delta.formatDelta()
                        : "";
                Bukkit.broadcastMessage(" " + prefix + " " + col + dp.getName() + " §8» §b" + score + " diamants" + eloSuffix);
            }
        }
        Bukkit.broadcastMessage("§8§m----------------------------------------");

        // Récapitulatif personnel détaillé pour chaque participant
        for (DPlayer dp : playersByUuid.values()) {
            EloDelta delta = lastMatchDeltas.get(dp.getPlayerUuid());
            if (delta == null) continue;

            dp.sendMessage(Plugin.getPrefix() + "§fTon Elo §aDiamants §8: "
                    + delta.getRankAfter().formatFull() + " §8(" + delta.formatDelta() + "§8)");

            if (delta.isPromoted()) {
                dp.sendMessage(Plugin.getPrefix() + "§a§l▲ PROMOTION ! §fTu passes " + delta.getRankAfter().formatShort() + " §f!");
            } else if (delta.isDemoted()) {
                dp.sendMessage(Plugin.getPrefix() + "§c§l▼ RÉTROGRADATION §8: §fTu passes " + delta.getRankAfter().formatShort() + "§f.");
            }
        }
    }

    private void teleportGroupToStep(List<DPlayer> group, Location stepLoc) {
        if (stepLoc == null) return;
        for (DPlayer dp : group) {
            Player p = dp.getPlayer();
            if (p != null && p.isOnline()) {
                p.teleport(stepLoc);
            }
        }
    }

    private String formatGroupNames(List<DPlayer> group) {
        return group.stream()
                .map(dp -> (dp.getTeamColor() != null ? dp.getTeamColor() : "§f") + dp.getName())
                .collect(Collectors.joining("§7, "));
    }

    private void launchCelebrationFireworks(Location origin) {
        if (origin == null || origin.getWorld() == null) return;

        Color[] colors = {Color.AQUA, Color.YELLOW, Color.LIME, Color.ORANGE, Color.FUCHSIA};
        for (int i = 0; i < 6; i++) {
            scheduleEndTask(i * 15L, () -> {
                Location loc = origin.clone().add(
                        (Plugin.RANDOM.nextDouble() - 0.5) * 4.0,
                        1.0,
                        (Plugin.RANDOM.nextDouble() - 0.5) * 4.0
                );
                Firework fw = loc.getWorld().spawn(loc, Firework.class);
                FireworkMeta meta = fw.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder()
                        .with(FireworkEffect.Type.BALL_LARGE)
                        .withColor(colors[Plugin.RANDOM.nextInt(colors.length)])
                        .withFade(Color.WHITE)
                        .flicker(true)
                        .trail(true)
                        .build());
                meta.setPower(1);
                fw.setFireworkMeta(meta);
            });
        }
    }

    private void scheduleEndTask(long delayTicks, Runnable action) {
        endGameTasks.add(new BukkitRunnable() {
            @Override
            public void run() {
                action.run();
            }
        }.runTaskLater(Plugin.getInstance(), delayTicks));
    }

    public int getFinalRank(DPlayer target) {
        for (int i = 0; i < finalRanking.size(); i++) {
            if (finalRanking.get(i).contains(target)) {
                return i + 1;
            }
        }
        return -1;
    }

    public DPlayer getDPlayer(Player player) {
        return this.playersByUuid.get(player.getUniqueId());
    }

    public DPlayer getDPlayer(UUID uuid) {
        return this.playersByUuid.get(uuid);
    }

    public boolean hasParticipant(@Nullable GamePlayer gp) {
        return gp != null && this.playersByUuid.containsKey(gp.getPlayerUuid());
    }

    public Collection<DPlayer> getPlayers() {
        return Collections.unmodifiableCollection(this.playersByUuid.values());
    }
}