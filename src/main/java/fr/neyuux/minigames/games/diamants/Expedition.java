package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.ActionBarManager;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.listeners.GlobalListener;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import fr.neyuux.minigames.games.diamants.rooms.DChestManager;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DFatalTrap;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.Title;
import fr.neyuux.minigames.utils.Zone;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.Ladder;
import org.bukkit.material.MaterialData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

public class Expedition {

    public enum ExpeditionPhase {
        ENTRANCE,
        DISCOVERY,
        CHOICE,
        REVELATION,
        FATAL_TRAP,
        FINISHED
    }

    public static final String TIMER_BAR_KEY = "diamants_timer";
    public static final String CHOICE_BAR_KEY = "diamants_choice";
    public static final int CONTINUE_SLOT = 3;
    public static final int LEAVE_SLOT = 5;

    private static final double PVP_PUSH_WINDOW_SECONDS = 4.0;

    private final DiamantsGame game;
    @Getter private final int expeditionNumber;
    @Getter private List<DPlayer> players;
    @Getter private int currentRound = 0;

    @Getter private ExpeditionPhase phase = ExpeditionPhase.ENTRANCE;
    @Getter private DRoom currentRoom;

    @Getter private int diamondsOnPath = 0;
    @Getter private final List<TreasureCard> treasuresOnPath = new ArrayList<>();
    @Getter private final List<DangerCard> dangersThisExpedition = new ArrayList<>();
    private final List<Card> cardsDrawn = new ArrayList<>();

    private WaitTask currentTask;
    private final List<BukkitTask> revelationTasks = new ArrayList<>();
    private final Map<Location, BlockState> savedRevelationBlocks = new LinkedHashMap<>();
    private Runnable skipRevelationAction = null;
    private boolean cinematicFreeze = false;
    private final Set<UUID> cinematicUnfrozen = new HashSet<>();
    private final Set<UUID> horizontalOnlyFreeze = new HashSet<>();


    @Getter
    private final DChestManager chestManager = new DChestManager();

    public Expedition(DiamantsGame game, int expeditionNumber, List<DPlayer> players) {
        this.game = game;
        this.expeditionNumber = expeditionNumber;
        this.players = new ArrayList<>(players);
    }

    public void start() {
        currentRound = 0;
        diamondsOnPath = 0;
        treasuresOnPath.clear();
        dangersThisExpedition.clear();
        cardsDrawn.clear();

        this.phase = ExpeditionPhase.ENTRANCE;
        this.currentRoom = game.getRoomManager().getEntranceRoom();

        showAllPlayers();
        teleportEveryoneToRoom(this.currentRoom, false, false);

        broadcast("§7" + players.size() + " explorateur" + (players.size() > 1 ? "s" : "") + " entrent dans le temple...");

        this.currentTask = new WaitTask(4, this::startEntranceDrop)
                .actionBar(TIMER_BAR_KEY, t -> "§6Descente dans le temple dans §e§l" + t + "s")
                .sound(3, Sound.NOTE_STICKS, 1f, 1f)
                .sound(2, Sound.NOTE_STICKS, 1f, 1.2f)
                .sound(1, Sound.NOTE_STICKS, 1f, 1.5f)
                .start();
    }

    public void cancel() {
        if (this.currentTask != null) {
            this.currentTask.cancel();
            this.currentTask = null;
        }
        clearRevelationState();
        restoreRevelationBlocks();
        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        this.chestManager.clear();
        game.getTrapManager().cleanupCurrentTrap();
        clearChoiceItems();
        this.players.forEach(GamePlayer::clearDamagers);
        abm.removeGlobal(TIMER_BAR_KEY);
        Bukkit.getOnlinePlayers().forEach(p -> abm.removePlayer(p, CHOICE_BAR_KEY));
        showAllPlayers();
    }

    private void startEntranceDrop() {
        this.currentTask = null;
        this.players = this.players.stream()
                .filter(DPlayer::isOnline)
                .collect(Collectors.toList());

        if (this.players.isEmpty()) {
            endExpedition();
            return;
        }

        TrapdoorPoints tdPoints = computeTrapdoorPoints(this.currentRoom);
        if (tdPoints == null || tdPoints.trapdoorBlocks.isEmpty()) {
            drawAndEnterNextRoom();
            return;
        }

        this.cinematicFreeze = true;
        this.cinematicUnfrozen.clear();
        this.horizontalOnlyFreeze.clear();
        for (DPlayer dp : this.players) {
            this.cinematicUnfrozen.add(dp.getPlayerUuid());
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR) {
                if (p.getSpectatorTarget() != null) p.setSpectatorTarget(null);
                p.teleport(tdPoints.specLoc);
            }
        }
        for (DPlayer dp : this.players) {
            Player p = dp.getPlayer();
            if (p != null) {
                p.teleport(tdPoints.standLoc);
            }
        }

        openRoomTrapdoors(tdPoints.trapdoorBlocks);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.DOOR_OPEN, 1.2f, 0.8f);
        }

        this.skipRevelationAction = () -> {
            clearRevelationState();
            restoreRevelationBlocks();
            drawAndEnterNextRoom();
        };

        scheduleRevelationTask(18L, () -> {
            clearRevelationState();
            restoreRevelationBlocks();
            drawAndEnterNextRoom();
        });
    }

    private void drawAndEnterNextRoom() {
        this.players = this.players.stream()
                .filter(DPlayer::isOnline)
                .collect(Collectors.toList());

        if (this.players.isEmpty()) {
            endExpedition();
            return;
        }

        game.getTrapManager().cleanupCurrentTrap();
        this.players.forEach(GamePlayer::clearDamagers);

        Card drawnCard = game.getDeck().draw();
        if (drawnCard == null) {
            broadcast("§cLa pioche est vide ! Tous les explorateurs rentrent avec leur poche.");
            this.players.forEach(DPlayer::bankDiamonds);
            this.players.clear();
            endExpedition();
            return;
        }

        this.currentRound++;
        this.cardsDrawn.add(drawnCard);

        boolean isFatalDanger = false;
        if (drawnCard instanceof DangerCard) {
            DangerCard.DangerCardType dangerType = ((DangerCard) drawnCard).getCardType();
            isFatalDanger = dangersThisExpedition.stream().anyMatch(d -> d.getCardType() == dangerType);
        }

        this.currentRoom = game.getRoomManager().getRoomForCard(drawnCard, isFatalDanger);
        teleportEveryoneToRoom(this.currentRoom, true, isFatalDanger);
        updateAllScoreboards();

        if (isFatalDanger) {
            handleFatalRoom((DangerCard) drawnCard);
        } else {
            handleSafeRoom(drawnCard);
        }
    }

    private void handleSafeRoom(Card drawnCard) {
        this.phase = ExpeditionPhase.DISCOVERY;

        broadcast(getCardMessage(drawnCard));
        applySafeCardEffect(drawnCard);
        updateAllScoreboards();

        this.currentTask = new WaitTask(5, this::startChoicePhase)
                .actionBar(TIMER_BAR_KEY, t -> "§7Découverte de la salle... §e" + t + "s")
                .start();
    }

    private void handleFatalRoom(DangerCard danger) {
        this.phase = ExpeditionPhase.FATAL_TRAP;
        DangerCard.DangerCardType type = danger.getCardType();
        int trapDuration = Math.max(60, this.players.size() * 10);

        this.cardsDrawn.remove(danger);

        for (DPlayer dp : this.players) {
            int lost = dp.getPocketDiamonds();
            dp.losePocketDiamonds();
            dp.setChoice(DPlayer.Choice.LEAVE);
            dp.sendMessage(Plugin.getPrefix() + "§c§lDouble calamité (" + type.name() + ") ! Vous êtes piégés et perdez vos §e" + lost + " diamants §c§len poche !");
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            DPlayer dp = game.getDPlayer(online);
            if (dp == null || !this.players.contains(dp)) {
                online.sendMessage(Plugin.getPrefix() + "§c§lDouble calamité (" + type.name() + ") ! Les explorateurs en lice sont piégés et perdent leur poche !");
            }
        }
        updateAllScoreboards();

        game.getTrapManager().trigger(type, this, this.currentRoom, this.players, true);

        this.currentTask = new WaitTask(trapDuration, () -> {
                    game.getTrapManager().cleanupCurrentTrap();
                    for (DPlayer dp : new ArrayList<>(this.players)) {
                        setTempSpectator(dp);
                    }
                    this.players.clear();

                    this.currentTask = new WaitTask(3, this::endExpedition)
                            .actionBar(TIMER_BAR_KEY, t -> "§7Prochaine expédition dans §e" + t + "s")
                            .start();
                })
                .finishIf(() -> this.players.isEmpty())
                .actionBar(TIMER_BAR_KEY, t -> "§4§lCALAMITÉ ! §cSurvie impossible...")
                .start();
    }

    private void startChoicePhase() {
        this.players = this.players.stream()
                .filter(DPlayer::isOnline)
                .collect(Collectors.toList());

        if (this.players.isEmpty()) {
            endExpedition();
            return;
        }

        this.phase = ExpeditionPhase.CHOICE;
        hidePlayersFromEachOther();

        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        Title explorerTitle = Title.builder()
                .title("§e§lFaites votre choix !")
                .subtitle("§aContinuer §7(Vert) §8| §cRentrer §7(Rouge)")
                .fadeInTime(5)
                .showTime(25)
                .fadeOutTime(5)
                .build();
        Title spectatorTitle = Title.builder()
                .title("§e§lPhase de choix")
                .subtitle("§7Les explorateurs décident...")
                .fadeInTime(5)
                .showTime(25)
                .fadeOutTime(5)
                .build();

        for (DPlayer dp : this.players) {
            dp.setChoice(DPlayer.Choice.UNDECIDED);
            dp.setReady(false);
            giveChoiceItems(dp);

            Player p = dp.getPlayer();
            if (p != null) {
                p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 1.2f);
                explorerTitle.send(p);
                abm.setPlayer(p, CHOICE_BAR_KEY, "§7⚓ Choix : §lAUCUN §8(Continuer par défaut)");
            }
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            DPlayer dp = game.getDPlayer(online);
            if (dp == null || !this.players.contains(dp)) {
                online.playSound(online.getLocation(), Sound.NOTE_PLING, 1f, 1.2f);
                spectatorTitle.send(online);
            }
        }

        int choiceSeconds = Diamants.CONFIG.getChoiceTimeSeconds();
        this.currentTask = new WaitTask(choiceSeconds, this::startRevelationPhase)
                .actionBar(TIMER_BAR_KEY, t -> "§eTemps restant : §c§l" + t + "s")
                .titles((gp, t) -> (gp instanceof DPlayer && this.players.contains(gp))
                        ? Title.quick("§e§l" + t, "§7Choisissez vite !")
                        : Title.quick("§e§l" + t, "§7Révélation imminente..."), 3, 2, 1)
                .sound(3, Sound.NOTE_STICKS, 1f, 1f)
                .sound(2, Sound.NOTE_STICKS, 1f, 1.2f)
                .sound(1, Sound.NOTE_STICKS, 1f, 1.5f)
                .action(5, () -> this.chestManager.collectRemaining(this.players))
                .start();
    }

    private void startRevelationPhase() {
        this.currentTask = null;
        this.phase = ExpeditionPhase.REVELATION;

        game.getTrapManager().cleanupCurrentTrap();
        this.chestManager.collectRemaining(this.players);
        clearChoiceItems();
        showAllPlayers();

        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        Bukkit.getOnlinePlayers().forEach(p -> abm.removePlayer(p, CHOICE_BAR_KEY));
        abm.setGlobal(TIMER_BAR_KEY, "§6Révélation des choix...");

        List<DPlayer> staying = this.players.stream()
                .filter(DPlayer::isOnline)
                .filter(DPlayer::isAdvance)
                .collect(Collectors.toList());

        List<DPlayer> leaving = this.players.stream()
                .filter(DPlayer::isOnline)
                .filter(p -> !p.isAdvance())
                .collect(Collectors.toList());

        List<LeavingReward> rewards = prepareLeavingRewards(leaving);
        LadderPoints ladderPoints = computeLadderPoints(this.currentRoom, leaving.size());
        TrapdoorPoints trapdoorPoints = computeTrapdoorPoints(this.currentRoom);

        Title revealTitle = Title.builder()
                .title("§6§lRévélation !")
                .subtitle("§7Qui rentre au campement ?")
                .fadeInTime(3)
                .showTime(17)
                .fadeOutTime(4)
                .build();

        this.cinematicFreeze = true;
        this.cinematicUnfrozen.clear();
        this.horizontalOnlyFreeze.clear();

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                p.setSpectatorTarget(null);
            }
            p.setGameMode(GameMode.SPECTATOR);
            GameManager.applyBaseEffects(p);
            if (ladderPoints.specLoc != null) {
                p.teleport(ladderPoints.specLoc);
            }
            p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 2.0f);
            revealTitle.send(p);
        }

        this.skipRevelationAction = () -> {
            clearRevelationState();
            restoreRevelationBlocks();
            applyRemainingRewards(rewards);
            if (!leaving.isEmpty()) {
                broadcastLeavingMessage(leaving);
                for (DPlayer dp : leaving) {
                    setTempSpectator(dp);
                }
            }
            this.players = staying.stream().filter(DPlayer::isOnline).collect(Collectors.toList());
            updateAllScoreboards();
            abm.removeGlobal(TIMER_BAR_KEY);

            if (this.players.isEmpty()) {
                endExpedition();
            } else {
                drawAndEnterNextRoom();
            }
        };

        long afterLeavingDelay;

        if (!rewards.isEmpty()) {
            for (int i = 0; i < rewards.size(); i++) {
                final int index = i;
                final LeavingReward reward = rewards.get(i);
                scheduleRevelationTask(25L + (i * 15L), () -> {
                    applyLeavingReward(reward);

                    Player leaver = reward.player.getPlayer();
                    if (leaver != null && leaver.isOnline()) {
                        if (leaver.getGameMode() == GameMode.SPECTATOR && leaver.getSpectatorTarget() != null) {
                            leaver.setSpectatorTarget(null);
                        }
                        leaver.setGameMode(GameMode.ADVENTURE);
                        GameManager.applyBaseEffects(leaver);
                        this.cinematicUnfrozen.add(reward.player.getPlayerUuid());
                        Location stageLoc = ladderPoints.getStageLocation(index);
                        if (stageLoc != null) {
                            leaver.teleport(stageLoc);
                        }
                    }

                    String teamCol = reward.player.getTeamColor() != null ? reward.player.getTeamColor() : "§f";
                    String sub;
                    if (reward.banked <= 0) {
                        sub = "§7Aucun diamant récupéré §8(0 ◆)";
                    } else {
                        sub = "§a+" + reward.banked + " ◆"
                                + (reward.shareFromPath > 0 ? " §7(dont §b" + reward.shareFromPath + " §7chemin)" : "")
                                + (reward.treasureGain > 0 ? " §6(+" + reward.treasureGain + " trésor !)" : "");
                    }

                    Title leaverTitle = Title.builder()
                            .title(teamCol + "§l" + reward.player.getName() + " §erentre !")
                            .subtitle(sub)
                            .fadeInTime(2)
                            .showTime(11)
                            .fadeOutTime(2)
                            .build();

                    Sound sound = (reward.treasureGain > 0) ? Sound.LEVEL_UP : Sound.ORB_PICKUP;
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        leaverTitle.send(p);
                        p.playSound(p.getLocation(), sound, 1.0f, 1.25f);
                    }
                    updateAllScoreboards();
                });
            }

            afterLeavingDelay = 25L + (rewards.size() * 15L) + 8L;
            scheduleRevelationTask(afterLeavingDelay, () -> {
                broadcastLeavingMessage(leaving);
                for (DPlayer dp : leaving) {
                    setTempSpectator(dp);
                }
            });
        } else {
            scheduleRevelationTask(25L, () -> {
                Title noneTitle = Title.builder()
                        .title("§e§lPersonne ne rentre !")
                        .subtitle("§7Tous les explorateurs continuent !")
                        .fadeInTime(3)
                        .showTime(15)
                        .fadeOutTime(4)
                        .build();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    noneTitle.send(p);
                    p.playSound(p.getLocation(), Sound.NOTE_BASS, 1.0f, 1.0f);
                }
            });
            afterLeavingDelay = 45L;
        }

        scheduleRevelationTask(afterLeavingDelay, () -> {
            List<DPlayer> onlineStaying = staying.stream()
                    .filter(DPlayer::isOnline)
                    .collect(Collectors.toList());
            this.players = new ArrayList<>(onlineStaying);
            updateAllScoreboards();

            this.cinematicUnfrozen.clear();
            this.horizontalOnlyFreeze.clear();
            for (DPlayer dp : onlineStaying) {
                this.horizontalOnlyFreeze.add(dp.getPlayerUuid());
            }

            if (this.players.isEmpty()) {
                scheduleRevelationTask(10L, () -> {
                    clearRevelationState();
                    abm.removeGlobal(TIMER_BAR_KEY);
                    endExpedition();
                });
                return;
            }

            for (Player p : Bukkit.getOnlinePlayers()) {
                DPlayer dp = game.getDPlayer(p);
                boolean isStaying = dp != null && onlineStaying.contains(dp);
                if (!isStaying) {
                    if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                        p.setSpectatorTarget(null);
                    }
                    p.setGameMode(GameMode.SPECTATOR);
                    GameManager.applyBaseEffects(p);
                    if (trapdoorPoints != null && trapdoorPoints.specLoc != null) {
                        p.teleport(trapdoorPoints.specLoc);
                    }
                }
            }

            for (DPlayer dp : onlineStaying) {
                Player p = dp.getPlayer();
                if (p != null && p.isOnline()) {
                    if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                        p.setSpectatorTarget(null);
                    }
                    p.setGameMode(GameMode.ADVENTURE);
                    p.setHealth(p.getMaxHealth());
                    p.setFoodLevel(20);
                    GameManager.applyBaseEffects(p);
                    if (trapdoorPoints != null && trapdoorPoints.standLoc != null) {
                        p.teleport(trapdoorPoints.standLoc);
                    }
                }
            }

            Title continueTitle = Title.builder()
                    .title("§a§lDirection la suite !")
                    .subtitle("§e" + onlineStaying.size() + " explorateur" + (onlineStaying.size() > 1 ? "s continuent" : " continue"))
                    .fadeInTime(3)
                    .showTime(15)
                    .fadeOutTime(4)
                    .build();
            for (Player p : Bukkit.getOnlinePlayers()) {
                continueTitle.send(p);
                p.playSound(p.getLocation(), Sound.CLICK, 1.0f, 1.0f);
            }

            if (trapdoorPoints == null || trapdoorPoints.trapdoorBlocks.isEmpty()) {
                scheduleRevelationTask(20L, () -> {
                    clearRevelationState();
                    abm.removeGlobal(TIMER_BAR_KEY);
                    drawAndEnterNextRoom();
                });
                return;
            }

            scheduleRevelationTask(18L, () -> {
                this.cinematicUnfrozen.addAll(this.horizontalOnlyFreeze);
                this.horizontalOnlyFreeze.clear();
                openRoomTrapdoors(trapdoorPoints.trapdoorBlocks);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.playSound(p.getLocation(), Sound.DOOR_OPEN, 1.2f, 0.8f);
                }
            });

            scheduleRevelationTask(36L, () -> {
                clearRevelationState();
                restoreRevelationBlocks();
                abm.removeGlobal(TIMER_BAR_KEY);
                drawAndEnterNextRoom();
            });
        });
    }

    private List<LeavingReward> prepareLeavingRewards(List<DPlayer> leaving) {
        List<LeavingReward> list = new ArrayList<>();
        if (leaving.isEmpty()) return list;

        int shareFromPath = diamondsOnPath / leaving.size();
        diamondsOnPath = diamondsOnPath % leaving.size();

        int treasureGain = 0;
        if (leaving.size() == 1 && !treasuresOnPath.isEmpty()) {
            for (TreasureCard treasure : treasuresOnPath) {
                treasureGain += treasure.getValue();
                game.incrementTreasureCount();
                cardsDrawn.remove(treasure);
            }
            treasuresOnPath.clear();
        }

        for (DPlayer dp : leaving) {
            int banked = dp.getPocketDiamonds() + shareFromPath + treasureGain;
            list.add(new LeavingReward(dp, banked, shareFromPath, treasureGain));
        }
        return list;
    }

    private void applyLeavingReward(LeavingReward reward) {
        if (reward.applied) return;
        reward.applied = true;

        DPlayer dp = reward.player;
        dp.addPocketDiamonds(reward.shareFromPath + reward.treasureGain);
        int banked = dp.getPocketDiamonds();
        dp.bankDiamonds();

        String bonus = (reward.shareFromPath > 0 ? " §7(dont §b+" + reward.shareFromPath + " §7du chemin)" : "")
                + (reward.treasureGain > 0 ? " §6(dont +" + reward.treasureGain + " de trésor !)" : "");
        dp.sendMessage(Plugin.getPrefix() + "§aTu remontes l'échelle avec §e" + banked + " diamants" + bonus + " §a! §7(Coffre : §a" + dp.getChestDiamonds() + "§7)");
    }

    private void applyRemainingRewards(List<LeavingReward> rewards) {
        for (LeavingReward reward : rewards) {
            applyLeavingReward(reward);
        }
    }

    private void broadcastLeavingMessage(List<DPlayer> leaving) {
        String names = leaving.stream()
                .map(dp -> (dp.getTeamColor() != null ? dp.getTeamColor() : "§f") + dp.getName())
                .collect(Collectors.joining("§7, "));
        Bukkit.broadcastMessage(Plugin.getPrefix() + names + " §7" + (leaving.size() > 1 ? "rentrent" : "rentre") + " au campement !");
    }

    public void eliminatePlayer(DPlayer dp) {
        eliminatePlayer(dp, null);
    }

    public void eliminatePlayer(DPlayer dp, @Nullable Entity killer) {
        if (this.phase != ExpeditionPhase.FATAL_TRAP || !this.players.remove(dp)) return;

        Player p = dp.getPlayer();
        if (p != null) {
            p.playSound(p.getLocation(), Sound.HURT_FLESH, 1f, 0.8f);
            Title.quick("§c§lÉliminé !", "§7Tu perds ta poche...").send(p);
        }

        Player killerPlayer = killer == null ? null : GlobalListener.resolveAttackerPlayer(killer);
        DPlayer pusher = null;
        if (killer == null) {
            for (DPlayer candidate : dp.getRecentDamagers(PVP_PUSH_WINDOW_SECONDS, DPlayer.class)) {
                if (game.hasParticipant(candidate)) { pusher = candidate; break; }
            }
        }

        String victimColor = dp.getTeamColor() != null ? dp.getTeamColor() : "§f";
        String deathMsg;

        if (killerPlayer != null && !killerPlayer.getUniqueId().equals(dp.getPlayerUuid())) {
            DPlayer killerDp = game.getDPlayer(killerPlayer);
            String killerColor = (killerDp != null && killerDp.getTeamColor() != null) ? killerDp.getTeamColor() : "§c";
            deathMsg = victimColor + dp.getName() + " §ca été éliminé par " + killerColor + killerPlayer.getName() + " §c!";
        } else if (pusher != null) {
            String pusherName = (pusher != null)
                    ? (pusher.getTeamColor() != null ? pusher.getTeamColor() : "§c") + pusher.getName()
                    : "§cun explorateur";
            deathMsg = victimColor + dp.getName() + " §ca été poussé dans le vide par " + pusherName + " §c!";
        } else {
            DFatalTrap activeTrap = game.getTrapManager().getActiveTrap();
            deathMsg = (activeTrap != null)
                    ? activeTrap.getDeathMessage(dp, killer)
                    : victimColor + dp.getName() + " §ca succombé à la calamité !";
        }

        Bukkit.broadcastMessage(Plugin.getPrefix() + deathMsg);
        setTempSpectator(dp);
        updateAllScoreboards();

        if (this.players.isEmpty() && this.currentTask != null) {
            this.currentTask.finish();
        }
    }

    public void setTempSpectator(DPlayer dp) {
        dp.clearDamagers();
        dp.setTempSpectator(true);
        dp.setReady(false);

        Player p = dp.getPlayer();
        if (p != null) {
            p.getInventory().clear();
            p.updateInventory();
            p.removePotionEffect(PotionEffectType.POISON);
            p.removePotionEffect(PotionEffectType.BLINDNESS);
            GameManager.applyBaseEffects(p);
            p.setHealth(p.getMaxHealth());
            p.setGameMode(GameMode.SPECTATOR);
        }
    }

    public void removePlayer(DPlayer dp) {
        if (!this.players.remove(dp)) return;
        updateAllScoreboards();

        if (this.players.isEmpty() && this.currentTask != null
                && (this.phase == ExpeditionPhase.FATAL_TRAP || this.phase == ExpeditionPhase.CHOICE)) {
            this.currentTask.finish();
            return;
        }
        checkAllReady();
    }

    public boolean skipCurrentPhase() {
        if (this.currentTask != null) {
            this.currentTask.finish();
            return true;
        }
        if (this.skipRevelationAction != null) {
            this.skipRevelationAction.run();
            return true;
        }
        return false;
    }

    public boolean isCompletelyFrozen(UUID uuid) {
        return this.cinematicFreeze
                && !this.cinematicUnfrozen.contains(uuid)
                && !this.horizontalOnlyFreeze.contains(uuid);
    }

    public boolean isFrozenHorizontallyOnly(UUID uuid) {
        return this.cinematicFreeze && this.horizontalOnlyFreeze.contains(uuid);
    }

    private void applySafeCardEffect(Card card) {
        if (card instanceof DangerCard) {
            DangerCard danger = (DangerCard) card;
            dangersThisExpedition.add(danger);
            game.getTrapManager().trigger(danger.getCardType(), this, this.currentRoom, this.players, false);
            broadcast("§cPremier danger §4" + danger.getCardType().name() + " §crencontré ! Attention au prochain...");

        } else if (card instanceof TreasureCard) {
            TreasureCard treasure = (TreasureCard) card;
            treasuresOnPath.add(treasure);
            this.chestManager.setupTreasureChest();
            broadcast("§6Un trésor repose dans le coffre ! §7(Récupérable en rentrant seul)");

        } else if (card instanceof DiamondsCard) {
            DiamondsCard diamonds = (DiamondsCard) card;
            int totalValue = diamonds.getDiamonds();
            if (this.players.isEmpty()) return;

            int sharePerPlayer = totalValue / this.players.size();
            int remainder = totalValue % this.players.size();
            diamondsOnPath += remainder;

            this.chestManager.setupDiamondsChest(this.players, sharePerPlayer, remainder);

            if (sharePerPlayer > 0) {
                String diamondWord = (sharePerPlayer > 1) ? "diamants" : "diamant";
                broadcast("§bLe contenu du coffre est réparti entre les explorateurs :");

                for (DPlayer dp : this.players) {
                    String teamCol = dp.getTeamColor() != null ? dp.getTeamColor() : "§f";
                    Bukkit.broadcastMessage(" §8• " + teamCol + dp.getName() + " §7reçoit §b" + sharePerPlayer + " " + diamondWord);
                }

                if (remainder > 0) {
                    String remWord = (remainder > 1) ? "diamants restent" : "diamant reste";
                    Bukkit.broadcastMessage(" §8• §7" + remainder + " " + remWord + " sur le chemin.");
                }
            } else {
                String remWord = (remainder > 1) ? "diamants restent" : "diamant reste";
                broadcast("§7Pas assez de diamants pour tous : §b" + remainder + " " + remWord + " §7sur le chemin !");
            }
        }
    }

    private String getCardMessage(Card card) {
        if (card instanceof DangerCard) {
            return "§cCarte piochée : §lDANGER - " + ((DangerCard) card).getCardType().name();
        } else if (card instanceof TreasureCard) {
            return "§6Carte piochée : §lTRÉSOR";
        } else if (card instanceof DiamondsCard) {
            return "§bCarte piochée : §lDIAMANTS §f(" + ((DiamondsCard) card).getDiamonds() + ")";
        }
        return "§fCarte piochée : INCONNUE";
    }

    private void teleportEveryoneToRoom(DRoom room, boolean withBlindness, boolean isFatal) {
        if (room == null || room.getSpawn() == null) return;

        String titleText = room.getTitle() != null ? room.getTitle() : "";
        String subtitleText = room.getSubtitle() != null ? room.getSubtitle() : "";
        float pitch = room.getSoundPitch();

        if (isFatal) {
            titleText = titleText.replace("§c§lDanger", "§4§lCALAMITÉ");
            subtitleText = "§4Fuyez... si vous le pouvez !";
            pitch = 0.7f;
        }

        Title arriveTitle = Title.builder()
                .title(titleText)
                .subtitle(subtitleText)
                .fadeInTime(5)
                .showTime(35)
                .fadeOutTime(10)
                .build();

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                p.setSpectatorTarget(null);
            }
            if (withBlindness) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 15, 0, false, false));
            }
            p.teleport(room.getSpawn());
            arriveTitle.send(p);
            if (room.getArriveSound() != null) {
                p.playSound(room.getSpawn(), room.getArriveSound(), 1f, pitch);
            }
        }
    }

    private void hidePlayersFromEachOther() {
        for (DPlayer viewerDp : this.players) {
            Player viewer = viewerDp.getPlayer();
            if (viewer == null) continue;
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (!target.equals(viewer)) {
                    viewer.hidePlayer(target);
                    NMSUtils.addToTabList(viewer, target);
                }
            }
        }
    }

    private void showAllPlayers() {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (!target.equals(viewer)) {
                    viewer.showPlayer(target);
                }
            }
        }
    }

    private void updateAllScoreboards() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Plugin.getInstance().getScoreboardManager().updateBoard(p);
        }
    }

    private void endExpedition() {
        cancel();
        this.phase = ExpeditionPhase.FINISHED;

        game.getDeck().addCards(cardsDrawn);
        game.getDeck().shuffle();
        cardsDrawn.clear();

        Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§l=== EXPÉDITION #" + expeditionNumber + " TERMINÉE ===");
        game.onExpeditionFinished();
    }

    public void selectChoice(DPlayer dp, DPlayer.Choice newChoice) {
        if (this.phase != ExpeditionPhase.CHOICE || !this.players.contains(dp)) return;
        if (newChoice != DPlayer.Choice.CONTINUE && newChoice != DPlayer.Choice.LEAVE) return;

        boolean changed = !dp.isReady() || dp.getChoice() != newChoice;
        dp.setChoice(newChoice);
        dp.setReady(true);
        giveChoiceItems(dp);

        Player p = dp.getPlayer();
        if (p != null) {
            ActionBarManager abm = Plugin.getInstance().getActionBarManager();
            int pocket = dp.getPocketDiamonds() + this.chestManager.getPendingDiamonds(dp.getPlayerUuid());

            if (newChoice == DPlayer.Choice.CONTINUE) {
                abm.setPlayer(p, CHOICE_BAR_KEY, "§a✔ Prêt : §lCONTINUER");
                p.playSound(p.getLocation(), Sound.CLICK, 0.8f, 1.4f);
                Title.builder()
                        .title("§a§l✔ CONTINUER")
                        .subtitle("§7En poche : §b" + pocket + " ◆")
                        .fadeInTime(5)
                        .showTime(30)
                        .fadeOutTime(5)
                        .build()
                        .send(p);
            } else {
                abm.setPlayer(p, CHOICE_BAR_KEY, "§c✘ Prêt : §lRENTRER");
                p.playSound(p.getLocation(), Sound.CLICK, 0.8f, 0.9f);

                StringBuilder sub = new StringBuilder("§7Poche : §b").append(pocket).append(" ◆");
                if (this.diamondsOnPath > 0) {
                    sub.append(" §8| §7Chemin : §b").append(this.diamondsOnPath).append(" ◆");
                }
                int pathTreasures = this.treasuresOnPath.size();
                if (pathTreasures > 0) {
                    sub.append(" §8| §6").append(pathTreasures).append(" Trésor").append(pathTreasures > 1 ? "s" : "");
                }

                Title.builder()
                        .title("§c§l✘ RENTRER")
                        .subtitle(sub.toString())
                        .fadeInTime(5)
                        .showTime(30)
                        .fadeOutTime(5)
                        .build()
                        .send(p);
            }
        }

        if (changed) {
            checkAllReady();
        }
    }

    private void checkAllReady() {
        if (this.phase != ExpeditionPhase.CHOICE || this.currentTask == null) return;
        if (this.currentTask.getCurrentTimer() <= 5) return;

        boolean allReady = !this.players.isEmpty() && this.players.stream().allMatch(DPlayer::isReady);
        if (allReady) {
            this.currentTask.setCurrentTimer(5);
            broadcast("§aTous les explorateurs sont prêts ! §eTemps réduit à 5 secondes.");
            for (DPlayer dp : this.players) {
                Player p = dp.getPlayer();
                if (p != null) {
                    p.playSound(p.getLocation(), Sound.LEVEL_UP, 1f, 1.2f);
                }
            }
        }
    }

    private void giveChoiceItems(DPlayer dp) {
        Player p = dp.getPlayer();
        if (p == null) return;

        boolean continueSelected = dp.isReady() && dp.getChoice() == DPlayer.Choice.CONTINUE;
        boolean leaveSelected = dp.isReady() && dp.getChoice() == DPlayer.Choice.LEAVE;

        CustomItemStack continueItem = new CustomItemStack(Material.INK_SACK, 1, (byte) 10)
                .setDisplayName(continueSelected ? "§a§l✔ CONTINUER §7(Validé)" : "§a§lCONTINUER §7(Clic droit)")
                .setLore(
                        " §8§l| §7Descendre dans la prochaine salle.",
                        "",
                        continueSelected ? " §8» §aChoix validé !" : " §8» §eClic droit pour choisir"
                );
        if (continueSelected) {
            continueItem.addGlowEffect();
        }

        CustomItemStack leaveItem = new CustomItemStack(Material.INK_SACK, 1, (byte) 1)
                .setDisplayName(leaveSelected ? "§c§l✘ RENTRER §7(Validé)" : "§c§lRENTRER §7(Clic droit)")
                .setLore(
                        " §8§l| §7Remonter au campement et sécuriser le butin.",
                        "",
                        leaveSelected ? " §8» §cChoix validé !" : " §8» §eClic droit pour choisir"
                );
        if (leaveSelected) {
            leaveItem.addGlowEffect();
        }

        p.getInventory().setItem(CONTINUE_SLOT, continueItem.build());
        p.getInventory().setItem(LEAVE_SLOT, leaveItem.build());
        p.updateInventory();
    }

    private void clearChoiceItems() {
        for (DPlayer dp : game.getPlayers()) {
            dp.setReady(false);
            Player p = dp.getPlayer();
            if (p != null) {
                ItemStack s3 = p.getInventory().getItem(CONTINUE_SLOT);
                if (s3 != null && s3.getType() == Material.INK_SACK) {
                    p.getInventory().setItem(CONTINUE_SLOT, null);
                }
                ItemStack s5 = p.getInventory().getItem(LEAVE_SLOT);
                if (s5 != null && s5.getType() == Material.INK_SACK) {
                    p.getInventory().setItem(LEAVE_SLOT, null);
                }
                p.updateInventory();
            }
        }
    }

    private void broadcast(String message) {
        String formatted = (message.contains("===") || message.contains("---"))
                ? message
                : Plugin.getPrefix() + message;
        Bukkit.broadcastMessage(formatted);
    }

    // --- Helpers Cinématique Révélation & Trappe ---

    private void scheduleRevelationTask(long delayTicks, Runnable action) {
        this.revelationTasks.add(new BukkitRunnable() {
            @Override
            public void run() {
                action.run();
            }
        }.runTaskLater(Plugin.getInstance(), delayTicks));
    }

    private void clearRevelationState() {
        for (BukkitTask task : this.revelationTasks) {
            if (task != null) task.cancel();
        }
        this.revelationTasks.clear();
        this.skipRevelationAction = null;
        this.cinematicFreeze = false;
        this.cinematicUnfrozen.clear();
        this.horizontalOnlyFreeze.clear();
    }

    private void saveRevelationBlock(Block block) {
        if (block != null) {
            this.savedRevelationBlocks.putIfAbsent(block.getLocation(), block.getState());
        }
    }

    @SuppressWarnings("deprecation")
    private void openRoomTrapdoors(List<Block> trapdoors) {
        for (Block block : trapdoors) {
            if (block.getType() == Material.TRAP_DOOR || block.getType() == Material.IRON_TRAPDOOR) {
                saveRevelationBlock(block);
                block.setData((byte) (block.getData() | 0x4), false);
            }
        }
    }

    private void restoreRevelationBlocks() {
        for (BlockState state : this.savedRevelationBlocks.values()) {
            state.update(true, false);
        }
        this.savedRevelationBlocks.clear();
    }

    private LadderPoints computeLadderPoints(DRoom room, int leavingCount) {
        if (room == null) {
            return new LadderPoints(null, null, new Vector(0, 0, 1), leavingCount);
        }

        List<Block> ladders = new ArrayList<>();
        if (room.getLadderZone() != null) {
            room.getLadderZone().forEachBlock(block -> {
                if (block.getType() == Material.LADDER) {
                    ladders.add(block);
                }
            });
        }

        Location anchor;
        Vector outDir = null;

        if (!ladders.isEmpty()) {
            int minY = ladders.stream().mapToInt(Block::getY).min().getAsInt();
            List<Block> bottomLadders = ladders.stream()
                    .filter(b -> b.getY() == minY)
                    .collect(Collectors.toList());

            double avgX = bottomLadders.stream().mapToDouble(b -> b.getX() + 0.5).average().orElse(0.0);
            double avgZ = bottomLadders.stream().mapToDouble(b -> b.getZ() + 0.5).average().orElse(0.0);
            anchor = new Location(bottomLadders.get(0).getWorld(), avgX, minY, avgZ);

            MaterialData data = bottomLadders.get(0).getState().getData();
            if (data instanceof Ladder) {
                BlockFace facing = ((Ladder) data).getFacing();
                if (facing != null && (facing.getModX() != 0 || facing.getModZ() != 0)) {
                    outDir = new Vector(facing.getModX(), 0, facing.getModZ()).normalize();
                }
            }
        } else if (room.getLadderZone() != null && room.getLadderZone().getCenterLocation() != null) {
            anchor = room.getLadderZone().getCenterLocation();
        } else {
            anchor = room.getSpawn() != null ? room.getSpawn().clone() : null;
        }

        if (anchor == null) {
            return new LadderPoints(null, null, new Vector(0, 0, 1), leavingCount);
        }

        if (outDir == null) {
            Location ref = (room.getTrapdoorZone() != null && room.getTrapdoorZone().getCenterLocation() != null)
                    ? room.getTrapdoorZone().getCenterLocation()
                    : room.getSpawn();
            if (ref != null) {
                Vector toRef = ref.toVector().subtract(anchor.toVector()).setY(0);
                outDir = (toRef.lengthSquared() > 0.0001) ? toRef.normalize() : new Vector(0, 0, 1);
            } else {
                outDir = new Vector(0, 0, 1);
            }
        }

        Location stageBase = anchor.clone().add(outDir.clone().multiply(1.2));
        stageBase = adjustStandingY(stageBase);
        stageBase.setDirection(outDir.clone());

        Location specLoc = computeClearCameraSpot(anchor.clone().add(0, 1.0, 0), outDir, 3.6, 2.0);
        Vector lookAtLadder = anchor.clone().add(0, 1.1, 0).toVector().subtract(specLoc.toVector());
        if (lookAtLadder.lengthSquared() > 0.0001) {
            specLoc.setDirection(lookAtLadder);
        }

        return new LadderPoints(specLoc, stageBase, outDir, leavingCount);
    }

    private TrapdoorPoints computeTrapdoorPoints(DRoom room) {
        if (room == null) return null;

        Zone zone = room.getTrapdoorZone();
        if (zone == null || zone.getCenterLocation() == null) {
            return null;
        }

        Location zoneCenter = zone.getCenterLocation();
        List<Block> trapdoors = new ArrayList<>();
        zone.forEachBlock(block -> {
            if (block.getType() == Material.TRAP_DOOR || block.getType() == Material.IRON_TRAPDOOR) {
                trapdoors.add(block);
            }
        });

        Location standLoc;
        if (!trapdoors.isEmpty()) {
            double avgX = trapdoors.stream().mapToDouble(b -> b.getX() + 0.5).average().orElse(zoneCenter.getX());
            double avgZ = trapdoors.stream().mapToDouble(b -> b.getZ() + 0.5).average().orElse(zoneCenter.getZ());
            int maxY = trapdoors.stream().mapToInt(Block::getY).max().getAsInt();

            Location barycenter = new Location(zoneCenter.getWorld(), avgX, maxY + 1.0, avgZ);
            Block underBary = zoneCenter.getWorld().getBlockAt(
                    (int) Math.floor(avgX), maxY, (int) Math.floor(avgZ));
            if (underBary.getType() == Material.TRAP_DOOR || underBary.getType() == Material.IRON_TRAPDOOR) {
                standLoc = barycenter;
            } else {
                Block nearest = trapdoors.stream()
                        .min(Comparator.comparingDouble(b -> b.getLocation().add(0.5, 0.5, 0.5).distanceSquared(zoneCenter)))
                        .get();
                standLoc = new Location(zoneCenter.getWorld(), nearest.getX() + 0.5, nearest.getY() + 1.0, nearest.getZ() + 0.5);
            }
        } else {
            standLoc = zoneCenter.clone().add(0, 1.0, 0);
        }

        if (room.getSpawn() != null) {
            standLoc.setYaw(room.getSpawn().getYaw());
        }
        standLoc.setPitch(30.0f);

        Location ref = (room.getLadderZone() != null && room.getLadderZone().getCenterLocation() != null)
                ? room.getLadderZone().getCenterLocation()
                : room.getSpawn();
        Vector backDir = new Vector(0, 0, -1);
        if (ref != null) {
            Vector toRef = ref.toVector().subtract(standLoc.toVector()).setY(0);
            if (toRef.lengthSquared() > 0.0001) {
                backDir = toRef.normalize();
            }
        }

        Location specLoc = computeClearCameraSpot(standLoc.clone(), backDir, 3.0, 2.2);
        Vector lookAtTrapdoor = standLoc.toVector().subtract(specLoc.toVector());
        if (lookAtTrapdoor.lengthSquared() > 0.0001) {
            specLoc.setDirection(lookAtTrapdoor);
        }

        return new TrapdoorPoints(standLoc, specLoc, trapdoors);
    }

    private Location adjustStandingY(Location loc) {
        if (loc == null || loc.getWorld() == null) return loc;
        int bx = loc.getBlockX();
        int bz = loc.getBlockZ();
        int baseY = loc.getBlockY();

        for (int dy = 1; dy >= -2; dy--) {
            int y = baseY + dy;
            Block below = loc.getWorld().getBlockAt(bx, y - 1, bz);
            Block feet = loc.getWorld().getBlockAt(bx, y, bz);
            Block head = loc.getWorld().getBlockAt(bx, y + 1, bz);
            if (below.getType().isSolid() && !feet.getType().isSolid() && !head.getType().isSolid()) {
                Location adjusted = loc.clone();
                adjusted.setY(y);
                return adjusted;
            }
        }
        return loc;
    }

    private Location computeClearCameraSpot(Location origin, Vector horizDir, double maxHoriz, double maxUp) {
        Location current = origin.clone();
        if (current.getWorld() == null) return current;

        Vector step = horizDir.clone().setY(0);
        if (step.lengthSquared() > 0.0001) {
            step.normalize().multiply(0.4);
            int maxSteps = (int) Math.round(maxHoriz / 0.4);
            for (int i = 0; i < maxSteps; i++) {
                Location next = current.clone().add(step);
                if (next.getBlock().getType().isSolid() || next.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                    break;
                }
                current = next;
            }
        }

        int upSteps = (int) Math.round(maxUp / 0.4);
        for (int i = 0; i < upSteps; i++) {
            Location next = current.clone().add(0, 0.4, 0);
            if (next.getBlock().getType().isSolid() || next.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                break;
            }
            current = next;
        }
        return current;
    }

    private static class LeavingReward {
        private final DPlayer player;
        private final int banked;
        private final int shareFromPath;
        private final int treasureGain;
        private boolean applied = false;

        private LeavingReward(DPlayer player, int banked, int shareFromPath, int treasureGain) {
            this.player = player;
            this.banked = banked;
            this.shareFromPath = shareFromPath;
            this.treasureGain = treasureGain;
        }
    }

    private static class LadderPoints {
        private final Location specLoc;
        private final Location stageBase;
        private final Vector outDir;
        private final int leavingCount;

        private LadderPoints(Location specLoc, Location stageBase, Vector outDir, int leavingCount) {
            this.specLoc = specLoc;
            this.stageBase = stageBase;
            this.outDir = outDir;
            this.leavingCount = leavingCount;
        }

        private Location getStageLocation(int index) {
            if (stageBase == null) return null;
            if (leavingCount <= 1) return stageBase.clone();

            Vector perp = new Vector(-outDir.getZ(), 0, outDir.getX());
            double offset = (index - (leavingCount - 1) / 2.0) * 0.75;
            Location candidate = stageBase.clone().add(perp.multiply(offset));
            if (!candidate.getBlock().getType().isSolid()
                    && !candidate.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                candidate.setYaw(stageBase.getYaw());
                candidate.setPitch(stageBase.getPitch());
                return candidate;
            }
            return stageBase.clone();
        }
    }

    private static class TrapdoorPoints {
        private final Location standLoc;
        private final Location specLoc;
        private final List<Block> trapdoorBlocks;

        private TrapdoorPoints(Location standLoc, Location specLoc, List<Block> trapdoorBlocks) {
            this.standLoc = standLoc;
            this.specLoc = specLoc;
            this.trapdoorBlocks = trapdoorBlocks;
        }
    }
}