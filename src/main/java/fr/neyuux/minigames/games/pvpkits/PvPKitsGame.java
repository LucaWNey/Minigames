package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.elo.EloDelta;
import fr.neyuux.minigames.elo.MatchRecord;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.games.pvpkits.enums.GamePhase;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.AllahuAkbarKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.LoupGarouKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.MacronKit;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Zombie;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import javax.annotation.Nullable;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

@Getter
public class PvPKitsGame {

    public static final int PREPARATION_SECONDS = 5;
    private static final int END_GAME_DELAY_SECONDS = 15;

    private final PvPKits pvpkits;
    private final PvPKitsArenaManager arenaManager;

    private final Map<UUID, PKPlayer> participants = new LinkedHashMap<>();
    private final List<PKTeam> participatingTeams = new ArrayList<>();
    private final Map<UUID, PKTeam> initialTeamByPlayer = new LinkedHashMap<>();
    private final List<PKTeam> eliminationOrder = new ArrayList<>();

    private GamePhase phase = GamePhase.PREPARATION;
    private int elapsedCombatSeconds = 0;
    private long startedAtMs = 0L;
    private BukkitTask mainTickTask;
    private WaitTask preparationTask;
    private WaitTask endGameWaitTask;
    private Map<UUID, EloDelta> lastMatchDeltas = Collections.emptyMap();

    public PvPKitsGame(PvPKits pvpkits) {
        this.pvpkits = pvpkits;
        this.arenaManager = new PvPKitsArenaManager();
    }

    public boolean isRunning() {
        return this.phase == GamePhase.PREPARATION || this.phase == GamePhase.COMBAT;
    }

    public boolean isCombatPhase() {
        return this.phase == GamePhase.COMBAT;
    }

    public void start() {
        GameManager gm = Plugin.getInstance().getGameManager();
        this.startedAtMs = System.currentTimeMillis();
        this.phase = GamePhase.PREPARATION;
        this.elapsedCombatSeconds = 0;
        this.eliminationOrder.clear();
        this.participatingTeams.clear();
        this.initialTeamByPlayer.clear();
        this.participants.clear();
        this.lastMatchDeltas = Collections.emptyMap();

        PvPKits.CONFIG.applyHealthInTab(PvPKits.CONFIG.isHealthInTab());

        for (PKTeam team : pvpkits.getFixedTeams()) {
            if (!team.getPlayers().isEmpty()) {
                this.participatingTeams.add(team);
            }
        }

        for (PKPlayer pkp : pvpkits.getPlayingPKPlayers()) {
            if (!pkp.isOnline() || pkp.getPKTeam() == null || pkp.getSelectedKit() == null) {
                continue;
            }
            this.participants.put(pkp.getPlayerUuid(), pkp);
            this.initialTeamByPlayer.put(pkp.getPlayerUuid(), pkp.getPKTeam());

            Player player = pkp.getPlayer();
            if (player == null) continue;

            pkp.setAliveInGame(true);
            pkp.setKills(0);
            pkp.setDeaths(0);
            pkp.setDamageDealt(0.0);
            pkp.setCsUses(0);
            pkp.clearDamagers();

            // Reset joueur avant équipement
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            player.setMaxHealth(20.0);
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.setSaturation(20f);
            player.setLevel(0);
            player.setExp(0f);
            player.setFireTicks(0);
            player.setFallDistance(0f);
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, Integer.MAX_VALUE, 0, true, false), true);
            player.setGameMode(GameMode.SURVIVAL);

            // Spawn aléatoire sécurisé sur l'île de l'équipe
            Location spawn = this.arenaManager.findRandomSafeIslandSpawn(pkp.getPKTeam().getPreset());
            player.teleport(spawn);
            NMSUtils.refreshViewerAfterTeleport(player);

            // Création et équipement du kit
            Kit kit = pkp.getSelectedKit().createKit(this, pkp);
            pkp.setActiveKit(kit);
            kit.equip(player);
            pkp.giveSpecialAbilityItem(kit.getInitialCSState());
            pkp.refreshDisplayName();
        }

        // Fenêtre d'attente libre de 5 secondes (déplacement autorisé, zéro dégât/PvP, pas d'auto-attribution CS)
        this.preparationTask = new WaitTask(PREPARATION_SECONDS, this::beginCombat)
                .actionBar("pvpkits_prep", t -> "§eDébut des combats dans §c§l" + t + "s §7(choisissez votre CS)")
                .title(5, Title.quick("§e§l5", "§7Préparez-vous sur votre île !"))
                .title(3, Title.quick("§6§l3", "§7Choisissez votre CS !"))
                .title(2, Title.quick("§c§l2", "§7À vos marques..."))
                .title(1, Title.quick("§a§l1", "§7Prêts ?"))
                .sound(5, Sound.NOTE_PLING, 1.0f, 1.0f)
                .sound(3, Sound.NOTE_PLING, 1.0f, 1.2f)
                .sound(2, Sound.NOTE_PLING, 1.0f, 1.4f)
                .sound(1, Sound.NOTE_PLING, 1.0f, 1.6f)
                .cancelIf(() -> gm.getCurrentState() != GameState.PLAYING || this.phase != GamePhase.PREPARATION)
                .start();

        startMainTickLoop();
    }

    private void beginCombat() {
        this.preparationTask = null;
        if (this.phase != GamePhase.PREPARATION) return;

        this.phase = GamePhase.COMBAT;
        Title goTitle = Title.quick("§b§lGO !", "§eQue le meilleur gagne !");
        for (Player player : Bukkit.getOnlinePlayers()) {
            goTitle.send(player);
            player.playSound(player.getLocation(), Sound.ENDERDRAGON_GROWL, 0.8f, 1.0f);
        }
        Bukkit.broadcastMessage(Plugin.getPrefix() + "§e§lDébut des combats !");

        for (PKPlayer pkp : getAlivePlayers()) {
            Player player = pkp.getPlayer();
            if (player != null && pkp.getActiveKit() != null) {
                pkp.getActiveKit().onPreparationComplete(player);
            }
        }
    }

    private void startMainTickLoop() {
        if (this.mainTickTask != null) {
            this.mainTickTask.cancel();
        }
        this.mainTickTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!isRunning()) {
                    cancel();
                    return;
                }
                if (phase == GamePhase.COMBAT) {
                    elapsedCombatSeconds++;
                }
                for (PKPlayer pkp : getAlivePlayers()) {
                    Player player = pkp.getPlayer();
                    if (player != null && player.isOnline() && pkp.getActiveKit() != null) {
                        pkp.getActiveKit().onSecondTick(player);
                    }
                }
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, 20L);
    }

    public void handleSpecialAbilityInteract(PKPlayer pkp) {
        if (!isRunning() || !pkp.isAliveInGame()) return;
        Player player = pkp.getPlayer();
        Kit kit = pkp.getActiveKit();
        if (player == null || kit == null) return;

        // Permet au LG de rouvrir son menu Chien / Loup s'il l'a fermé
        if (kit instanceof LoupGarouKit && ((LoupGarouKit) kit).getStuffChoice() == null) {
            ((LoupGarouKit) kit).openStuffSelector(player);
            return;
        }

        CSState state = pkp.getCsState();
        if (state == CSState.WAITING) {
            kit.openCSChoiceMenu(player);
            return;
        }

        if (state == CSState.USED) {
            player.sendMessage(Plugin.getPrefix() + "§cVotre Capacité Spéciale a déjà été utilisée !");
            player.playSound(player.getLocation(), Sound.ITEM_BREAK, 1.0f, 1.0f);
            return;
        }

        if (this.phase == GamePhase.PREPARATION) {
            NMSUtils.sendActionBar(player, Plugin.getPrefix() + "§cAttendez la fin des 5s pour activer votre CS !");
            player.playSound(player.getLocation(), Sound.ITEM_BREAK, 0.8f, 1.0f);
            return;
        }

        if (state == CSState.READY) {
            String abilityName = kit.getActiveAbilityName();
            if (kit.activateCS(player)) {
                player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                if (kit.shouldConsumeCSOnActivate()) {
                    player.sendMessage(Plugin.getPrefix() + "§dCapacité Spéciale §5\"" + abilityName + "§5\" §d: §c§lUTILISÉE");
                    pkp.setCSState(CSState.USED);
                    pkp.addCsUse();
                }
            }
        }
    }

    public static boolean isLastSurvivingEnemy(int aliveTeamsCount, int victimTeamAliveCount) {
        return victimTeamAliveCount <= 1 && aliveTeamsCount <= 2;
    }

    public boolean infectPlayer(PKPlayer lgPlayer, PKPlayer victim, LoupGarouKit lgKit) {
        PKTeam lgTeam = lgPlayer.getPKTeam();
        PKTeam oldTeam = victim.getPKTeam();
        Player victimPlayer = victim.getPlayer();
        Player attackerPlayer = lgPlayer.getPlayer();
        if (lgTeam == null || oldTeam == null || victimPlayer == null || attackerPlayer == null) {
            return false;
        }

        int victimTeamAlive = oldTeam.getAlivePlayers().size();
        // Si la victime est le dernier adversaire en vie, on la laisse mourir normalement pour préserver le ranked
        if (isLastSurvivingEnemy(getAliveTeams().size(), victimTeamAlive)) {
            return false;
        }

        boolean oldTeamEmptied = victimTeamAlive <= 1;
        oldTeam.leave(victim);
        lgTeam.join(victim);
        lgKit.consumeInfect();

        if (oldTeamEmptied) {
            recordTeamEliminated(oldTeam);
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§eLa team " + oldTeam.getAdjectiveFormattedName() + " §ea été éliminée...");
        }

        victimPlayer.teleport(lgTeam.getIslandSpawn());
        victimPlayer.setFallDistance(0f);
        victimPlayer.setHealth(victimPlayer.getMaxHealth());
        victim.refreshDisplayName();

        Bukkit.broadcastMessage(Plugin.getPrefix() + attackerPlayer.getDisplayName()
                + " §c§la infecté " + victimPlayer.getDisplayName() + " §c§l!");
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.ENDERMAN_SCREAM, 1.0f, 1.0f);
        }

        checkWin();
        return true;
    }

    public void eliminate(PKPlayer victim, @Nullable PKPlayer killer, String deathMessage) {
        if (!victim.isAliveInGame() || this.phase == GamePhase.FINISHED) return;

        victim.setAliveInGame(false);
        victim.addDeath();
        victim.setSpectator(true);
        if (victim.getActiveKit() != null) {
            victim.getActiveKit().cleanup();
        }

        PKTeam victimTeam = victim.getPKTeam();
        if (killer != null && !killer.equals(victim)) {
            killer.addKill();
        }

        Bukkit.broadcastMessage("§c================================================");
        Bukkit.broadcastMessage(deathMessage);
        Bukkit.broadcastMessage("§c================================================");

        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.WITHER_DEATH, 0.7f, 1.0f);
        }

        Player victimPlayer = victim.getPlayer();
        if (victimPlayer != null && victimPlayer.isOnline()) {
            victimPlayer.sendMessage(Plugin.getPrefix() + "§cVous êtes MORT. §7Vous êtes désormais spectateur.");
            int remainingAllies = (victimTeam != null) ? victimTeam.getAlivePlayers().size() : 0;
            victimPlayer.sendMessage(Plugin.getPrefix() + "§7Coéquipiers restants : §5§l" + remainingAllies);
            victimPlayer.setGameMode(GameMode.SPECTATOR);
            victimPlayer.getInventory().clear();
            victimPlayer.getInventory().setArmorContents(null);
            victimPlayer.setMaxHealth(20.0);
            victimPlayer.setHealth(20.0);
            victimPlayer.setFireTicks(0);
            for (PotionEffect effect : victimPlayer.getActivePotionEffects()) {
                if (!effect.getType().equals(PotionEffectType.SATURATION)) {
                    victimPlayer.removePotionEffect(effect.getType());
                }
            }
            victim.refreshDisplayName();
        }

        if (victimTeam != null && victimTeam.getAlivePlayers().isEmpty()) {
            recordTeamEliminated(victimTeam);
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§eLa team " + victimTeam.getAdjectiveFormattedName() + " §ea été éliminée...");
        }

        checkWin();
    }

    public boolean revivePlayer(PKPlayer healer, PKPlayer target) {
        PKTeam team = healer.getPKTeam();
        Player targetPlayer = target.getPlayer();
        Player healerPlayer = healer.getPlayer();
        if (team == null || targetPlayer == null || !targetPlayer.isOnline() || target.isAliveInGame()) {
            return false;
        }

        target.setSpectator(false);
        target.setAliveInGame(true);
        targetPlayer.teleport(team.getIslandSpawn());
        targetPlayer.setFallDistance(0f);
        targetPlayer.setGameMode(GameMode.SURVIVAL);
        targetPlayer.getInventory().clear();
        targetPlayer.getInventory().setArmorContents(null);
        targetPlayer.setMaxHealth(20.0);
        targetPlayer.setHealth(20.0);
        targetPlayer.setFoodLevel(20);
        for (PotionEffect effect : targetPlayer.getActivePotionEffects()) {
            targetPlayer.removePotionEffect(effect.getType());
        }
        targetPlayer.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, Integer.MAX_VALUE, 0, true, false), true);

        if (target.getSelectedKit() != null) {
            Kit kit = target.getSelectedKit().createKit(this, target);
            target.setActiveKit(kit);
            kit.equip(targetPlayer);
            target.giveSpecialAbilityItem(CSState.USED);
        }
        target.refreshDisplayName();

        String healerName = (healerPlayer != null) ? healerPlayer.getDisplayName() : healer.getName();
        Bukkit.broadcastMessage(Plugin.getPrefix() + healerName + " §ea §c§lR§6§léssucité " + targetPlayer.getDisplayName() + " §e!");
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.equals(targetPlayer)) {
                online.playSound(online.getLocation(), Sound.ZOMBIE_REMEDY, 1.0f, 1.0f);
            } else if (online.equals(healerPlayer)) {
                online.playSound(online.getLocation(), Sound.ARROW_HIT, 0.9f, 1.0f);
            } else {
                online.playSound(online.getLocation(), Sound.ANVIL_LAND, 0.7f, 1.0f);
            }
        }
        return true;
    }

    public void recordTeamEliminated(PKTeam team) {
        if (team != null && !this.eliminationOrder.contains(team)) {
            this.eliminationOrder.add(team);
        }
    }

    private void checkWin() {
        List<PKTeam> aliveTeams = getAliveTeams();
        if (aliveTeams.size() <= 1) {
            finishGame(aliveTeams.isEmpty() ? null : aliveTeams.get(0));
        }
    }

    private void finishGame(@Nullable PKTeam winningTeam) {
        if (this.phase == GamePhase.FINISHED) return;
        this.phase = GamePhase.FINISHED;
        if (this.mainTickTask != null) {
            this.mainTickTask.cancel();
            this.mainTickTask = null;
        }
        if (this.preparationTask != null) {
            this.preparationTask.cancel();
            this.preparationTask = null;
        }

        Plugin.getInstance().getGameManager().setCurrentState(GameState.FINISHED);

        List<PKTeam> orderedTeams = buildTeamRanking(this.participatingTeams, this.eliminationOrder, winningTeam);
        MatchRecord record = buildMatchRecord(orderedTeams, winningTeam);
        this.lastMatchDeltas = this.pvpkits.recordMatch(record);

        broadcastEndSummary(orderedTeams, winningTeam);

        this.endGameWaitTask = new WaitTask(END_GAME_DELAY_SECONDS, () -> {
            this.endGameWaitTask = null;
            Plugin.getInstance().getGameManager().stopGame();
        })
                .actionBar("pvpkits_end", t -> "§7Retour au lobby PvPKits dans §e" + t + "s")
                .start();
    }

    /**
     * Construit l'ordre final des équipes : équipe gagnante (#1) puis ordre inverse d'élimination (#2..#N).
     */
    public static List<PKTeam> buildTeamRanking(
            List<PKTeam> participatingTeams,
            List<PKTeam> eliminationOrder,
            @Nullable PKTeam winningTeam
    ) {
        List<PKTeam> ordered = new ArrayList<>();
        if (winningTeam != null) {
            ordered.add(winningTeam);
        }
        List<PKTeam> reversed = new ArrayList<>(eliminationOrder);
        Collections.reverse(reversed);
        for (PKTeam team : reversed) {
            if (!ordered.contains(team)) {
                ordered.add(team);
            }
        }
        for (PKTeam team : participatingTeams) {
            if (!ordered.contains(team)) {
                ordered.add(team);
            }
        }
        return ordered;
    }

    private MatchRecord buildMatchRecord(List<PKTeam> orderedTeams, @Nullable PKTeam winningTeam) {
        Map<PKTeam, List<UUID>> membersByTeam = new LinkedHashMap<>();
        for (Map.Entry<UUID, PKTeam> entry : this.initialTeamByPlayer.entrySet()) {
            PKPlayer pkp = this.participants.get(entry.getKey());
            PKTeam currentTeam = (pkp != null && pkp.getPKTeam() != null) ? pkp.getPKTeam() : entry.getValue();
            membersByTeam.computeIfAbsent(currentTeam, k -> new ArrayList<>()).add(entry.getKey());
        }

        List<List<UUID>> ranking = new ArrayList<>();
        for (PKTeam team : orderedTeams) {
            List<UUID> uuids = membersByTeam.get(team);
            if (uuids != null && !uuids.isEmpty()) {
                ranking.add(uuids);
            }
        }

        int totalKills = this.participants.values().stream().mapToInt(PKPlayer::getKills).sum();

        MatchRecord.Builder builder = MatchRecord.builder(Games.PVPKITS, ranking)
                .startedAt(this.startedAtMs)
                .endedAt(System.currentTimeMillis())
                .ranked(PvPKits.CONFIG.isRanked())
                .teamBased(true)
                .meta("winning_team", winningTeam != null ? winningTeam.getPreset().name() : "DRAW")
                .meta("strength_pct", PvPKits.CONFIG.getStrengthPercentage())
                .meta("hide_kits", PvPKits.CONFIG.isHideKits())
                .meta("total_kills", totalKills);

        for (Map.Entry<PKTeam, List<UUID>> entry : membersByTeam.entrySet()) {
            String teamId = entry.getKey().getPreset().name();
            for (UUID uuid : entry.getValue()) {
                builder.teamId(uuid, teamId);
                PKPlayer pkp = this.participants.get(uuid);
                if (pkp != null) {
                    builder.playerStat(uuid, "kit", pkp.getSelectedKit() != null ? pkp.getSelectedKit().name() : "NONE");
                    builder.playerStat(uuid, "kills", pkp.getKills());
                    builder.playerStat(uuid, "deaths", pkp.getDeaths());
                    builder.playerStat(uuid, "damage_dealt", Math.round(pkp.getDamageDealt() * 10.0) / 10.0);
                    builder.playerStat(uuid, "cs_uses", pkp.getCsUses());
                    builder.playerStat(uuid, "survived", pkp.isAliveInGame());
                }
            }
        }
        return builder.build();
    }

    private void broadcastEndSummary(List<PKTeam> orderedTeams, @Nullable PKTeam winningTeam) {
        if (winningTeam != null) {
            int survivors = winningTeam.getAlivePlayers().size();
            Title title = Title.builder()
                    .title("§e§lVictoire " + winningTeam.getAdjectiveFormattedName())
                    .subtitle("§6Survivants : §f" + survivors)
                    .fadeInTime(10).showTime(100).fadeOutTime(20).build();
            for (Player p : Bukkit.getOnlinePlayers()) {
                title.send(p);
                p.playSound(p.getLocation(), Sound.ZOMBIE_REMEDY, 0.9f, 1.0f);
            }
        } else {
            Title title = Title.quick("§c§lÉgalité", "§7Aucun survivant.");
            for (Player p : Bukkit.getOnlinePlayers()) {
                title.send(p);
                p.playSound(p.getLocation(), Sound.ZOMBIE_REMEDY, 0.8f, 1.0f);
            }
        }

        Bukkit.broadcastMessage("§8§m----------------------------------------");
        Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§lCLASSEMENT FINAL PVPKITS");
        for (int i = 0; i < orderedTeams.size(); i++) {
            PKTeam team = orderedTeams.get(i);
            String rankTag = (i == 0) ? "§6§l#1" : (i == 1 ? "§7§l#2" : (i == 2 ? "§c§l#3" : "§8#" + (i + 1)));
            List<PKPlayer> teamPlayers = this.participants.values().stream()
                    .filter(pkp -> pkp.getPKTeam() == team)
                    .collect(Collectors.toList());
            for (PKPlayer pkp : teamPlayers) {
                EloDelta delta = this.lastMatchDeltas.get(pkp.getPlayerUuid());
                String eloSuffix = (delta != null)
                        ? " §8| " + delta.getRankAfter().formatShort() + " " + delta.formatDelta()
                        : "";
                Bukkit.broadcastMessage(" " + rankTag + " " + team.getPreset().getPrimaryColor() + pkp.getName()
                        + " §8- §c" + pkp.getKills() + " kills" + eloSuffix);
            }
        }
        Bukkit.broadcastMessage("§8§m----------------------------------------");

        for (PKPlayer pkp : this.participants.values()) {
            EloDelta delta = this.lastMatchDeltas.get(pkp.getPlayerUuid());
            if (delta == null) continue;
            pkp.sendMessage(Plugin.getPrefix() + "§fTon Elo " + Games.PVPKITS.getPrefix() + " §8: "
                    + delta.getRankAfter().formatFull() + " §8(" + delta.formatDelta() + "§8)");
            if (delta.isPromoted()) {
                pkp.sendMessage(Plugin.getPrefix() + "§a§l▲ PROMOTION ! §fTu passes " + delta.getRankAfter().formatShort() + " §f!");
            } else if (delta.isDemoted()) {
                pkp.sendMessage(Plugin.getPrefix() + "§c§l▼ RÉTROGRADATION §8: §fTu passes " + delta.getRankAfter().formatShort() + "§f.");
            }
        }
    }

    public void forceStop() {
        this.phase = GamePhase.FINISHED;
        if (this.mainTickTask != null) {
            this.mainTickTask.cancel();
            this.mainTickTask = null;
        }
        if (this.preparationTask != null) {
            this.preparationTask.cancel();
            this.preparationTask = null;
        }
        if (this.endGameWaitTask != null) {
            this.endGameWaitTask.cancel();
            this.endGameWaitTask = null;
        }
        for (PKPlayer pkp : this.participants.values()) {
            if (pkp.getActiveKit() != null) {
                pkp.getActiveKit().cleanup();
                pkp.setActiveKit(null);
            }
            pkp.setAliveInGame(false);
        }
        this.arenaManager.restoreArena();
    }

    public List<PKPlayer> getAlivePlayers() {
        return this.participants.values().stream()
                .filter(PKPlayer::isAliveInGame)
                .collect(Collectors.toList());
    }

    public List<PKTeam> getAliveTeams() {
        return this.participatingTeams.stream()
                .filter(team -> !team.getAlivePlayers().isEmpty())
                .collect(Collectors.toList());
    }

    public List<PKPlayer> getTopKillers(int limit) {
        return this.participants.values().stream()
                .sorted(Comparator.comparingInt(PKPlayer::getKills).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    public int getTeamKills(@Nullable PKTeam team) {
        if (team == null) return 0;
        return this.participants.values().stream()
                .filter(pkp -> pkp.getPKTeam() == team)
                .mapToInt(PKPlayer::getKills)
                .sum();
    }

    public int getKillRank(@Nullable PKPlayer target) {
        if (target == null || !this.participants.containsKey(target.getPlayerUuid())) {
            return -1;
        }
        int targetKills = target.getKills();
        long strictlyHigher = this.participants.values().stream()
                .filter(pkp -> pkp.getKills() > targetKills)
                .count();
        return (int) strictlyHigher + 1;
    }

    @Nullable
    public PKPlayer getPKPlayer(UUID uuid) {
        return this.participants.get(uuid);
    }

    @Nullable
    public PKPlayer findZombieOwner(Zombie zombie) {
        for (PKPlayer pkp : this.participants.values()) {
            if (pkp.getActiveKit() instanceof MacronKit && ((MacronKit) pkp.getActiveKit()).ownsZombie(zombie)) {
                return pkp;
            }
        }
        return null;
    }

    @Nullable
    public PKPlayer findTntOwner(TNTPrimed tnt) {
        for (PKPlayer pkp : this.participants.values()) {
            if (pkp.getActiveKit() instanceof AllahuAkbarKit && ((AllahuAkbarKit) pkp.getActiveKit()).ownsTnt(tnt)) {
                return pkp;
            }
        }
        return null;
    }

    public String getFormattedTimer() {
        SimpleDateFormat fmt = new SimpleDateFormat("mm:ss");
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(new Date(this.elapsedCombatSeconds * 1000L));
    }
}
