package fr.neyuux.minigames.games.diamants.gamecycle;

import fr.neyuux.minigames.ActionBarManager;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import fr.neyuux.minigames.games.diamants.rooms.DChestManager;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DFatalTrap;
import fr.neyuux.minigames.listeners.GlobalListener;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.utils.HeldItemHider;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
    public static final String CHOICE_BAR_KEY = DChoicePhase.CHOICE_BAR_KEY;
    public static final int CONTINUE_SLOT = DChoicePhase.CONTINUE_SLOT;
    public static final int LEAVE_SLOT = DChoicePhase.LEAVE_SLOT;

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

    private final DChoicePhase choicePhase;
    private final DRevelationCinematic revelationCinematic;
    private WaitTask currentTask;

    @Getter
    private final DChestManager chestManager = new DChestManager();

    public Expedition(DiamantsGame game, int expeditionNumber, List<DPlayer> players) {
        this.game = game;
        this.expeditionNumber = expeditionNumber;
        this.players = new ArrayList<>(players);
        this.choicePhase = new DChoicePhase(this, game);
        this.revelationCinematic = new DRevelationCinematic(this, game);
    }

    public void start() {
        currentRound = 0;
        diamondsOnPath = 0;
        treasuresOnPath.clear();
        dangersThisExpedition.clear();
        cardsDrawn.clear();

        this.phase = ExpeditionPhase.ENTRANCE;
        this.currentRoom = game.getRoomManager().getEntranceRoom();

        choicePhase.showAllPlayers();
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
        revelationCinematic.cancel();
        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        this.chestManager.clear();
        game.getTrapManager().cleanupCurrentTrap();
        choicePhase.cleanup();
        this.players.forEach(GamePlayer::clearDamagers);
        abm.removeGlobal(TIMER_BAR_KEY);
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

        revelationCinematic.playEntranceDrop(this.currentRoom, this.players, this::drawAndEnterNextRoom);
    }

    void drawAndEnterNextRoom() {
        this.players = this.players.stream()
                .filter(DPlayer::isOnline)
                .collect(Collectors.toList());

        if (this.players.isEmpty()) {
            endExpedition();
            return;
        }

        game.getTrapManager().cleanupCurrentTrap();
        this.players.forEach(GamePlayer::clearDamagers);

        for (DPlayer dp : this.players) {
            Player p = dp.getPlayer();
            if (p != null && p.getGameMode() == GameMode.SPECTATOR) {
                if (p.getSpectatorTarget() != null) {
                    p.setSpectatorTarget(null);
                }
                p.setGameMode(GameMode.ADVENTURE);
                GameManager.applyBaseEffects(p);
            }
        }

        Card drawnCard = game.getDeck().draw();
        if (drawnCard == null) {
            broadcast("§cLa pioche est vide ! Tous les explorateurs rentrent avec leur poche.");
            boolean solo = this.players.size() == 1;
            for (DPlayer dp : this.players) {
                int banked = dp.getPocketDiamonds();
                dp.bankDiamonds();
                dp.recordReturn(banked, solo, 0);
            }
            this.players.clear();
            endExpedition();
            return;
        }

        this.currentRound++;
        game.incrementTotalRounds();
        this.cardsDrawn.add(drawnCard);

        boolean isFatalDanger = false;
        if (drawnCard instanceof DangerCard) {
            DangerCard.DangerCardType dangerType = ((DangerCard) drawnCard).getCardType();
            isFatalDanger = dangersThisExpedition.stream().anyMatch(d -> d.getCardType() == dangerType);
        }

        if (!isFatalDanger) {
            for (DPlayer dp : this.players) {
                dp.incrementRoundsSurvived();
            }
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
        game.recordFatalTrap(type);
        int trapDuration = Math.max(60, this.players.size() * 10);

        this.cardsDrawn.remove(danger);

        for (DPlayer dp : this.players) {
            int lost = dp.losePocketDiamonds();
            game.addDiamondsLost(lost);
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
        this.currentTask = choicePhase.start(this::startRevelationPhase);
    }

    private void startRevelationPhase() {
        this.currentTask = null;
        this.phase = ExpeditionPhase.REVELATION;

        game.getTrapManager().cleanupCurrentTrap();
        this.chestManager.collectRemaining(this.players);
        choicePhase.cleanup();

        List<DPlayer> staying = this.players.stream()
                .filter(DPlayer::isOnline)
                .filter(DPlayer::isAdvance)
                .collect(Collectors.toList());

        List<DPlayer> leaving = this.players.stream()
                .filter(DPlayer::isOnline)
                .filter(p -> !p.isAdvance())
                .collect(Collectors.toList());

        List<LeavingReward> rewards = prepareLeavingRewards(leaving);
        revelationCinematic.playRevelation(this.currentRoom, staying, leaving, rewards);
    }

    private List<LeavingReward> prepareLeavingRewards(List<DPlayer> leaving) {
        List<LeavingReward> list = new ArrayList<>();
        if (leaving.isEmpty()) return list;

        int shareFromPath = diamondsOnPath / leaving.size();
        diamondsOnPath = diamondsOnPath % leaving.size();

        int treasureGain = 0;
        int treasuresTaken = 0;
        if (leaving.size() == 1 && !treasuresOnPath.isEmpty()) {
            treasuresTaken = treasuresOnPath.size();
            for (TreasureCard treasure : treasuresOnPath) {
                treasureGain += treasure.getValue();
                game.incrementTreasureCount();
                cardsDrawn.remove(treasure);
            }
            treasuresOnPath.clear();
        }

        boolean solo = leaving.size() == 1;
        for (DPlayer dp : leaving) {
            int banked = dp.getPocketDiamonds() + shareFromPath + treasureGain;
            list.add(new LeavingReward(dp, banked, shareFromPath, treasureGain, solo, treasuresTaken));
        }
        return list;
    }

    void applyLeavingReward(LeavingReward reward) {
        if (reward.applied) return;
        reward.applied = true;

        DPlayer dp = reward.player;
        dp.addPocketDiamonds(reward.shareFromPath + reward.treasureGain);
        int banked = dp.getPocketDiamonds();
        dp.bankDiamonds();
        dp.recordReturn(banked, reward.solo, reward.treasuresCount);

        String bonus = (reward.shareFromPath > 0 ? " §7(dont §b+" + reward.shareFromPath + " §7du chemin)" : "")
                + (reward.treasureGain > 0 ? " §6(dont +" + reward.treasureGain + " de trésor !)" : "");
        dp.sendMessage(Plugin.getPrefix() + "§aTu remontes l'échelle avec §e" + banked + " diamants" + bonus + " §a! §7(Coffre : §a" + dp.getChestDiamonds() + "§7)");
    }

    void applyRemainingRewards(List<LeavingReward> rewards) {
        for (LeavingReward reward : rewards) {
            applyLeavingReward(reward);
        }
    }

    void broadcastLeavingMessage(List<DPlayer> leaving) {
        String names = leaving.stream()
                .map(dp -> (dp.getTeamColor() != null ? dp.getTeamColor() : "§f") + dp.getName())
                .collect(Collectors.joining("§7, "));
        Bukkit.broadcastMessage(Plugin.getPrefix() + names + " §7" + (leaving.size() > 1 ? "rentrent" : "rentre") + " au campement !");
    }

    public void eliminatePlayer(DPlayer dp) {
        eliminatePlayer(dp, null, false);
    }

    public void eliminatePlayer(DPlayer dp, @Nullable Entity killer) {
        eliminatePlayer(dp, killer, false);
    }

    public void eliminatePlayer(DPlayer dp, @Nullable Entity killer, boolean voidDeath) {
        if (this.phase != ExpeditionPhase.FATAL_TRAP || !this.players.remove(dp)) return;

        dp.incrementTrapDeaths();

        Player p = dp.getPlayer();
        if (p != null) {
            p.playSound(p.getLocation(), Sound.HURT_FLESH, 1f, 0.8f);
            Title.quick("§c§lÉliminé !", "§7Tu perds ta poche...").send(p);
        }

        Player killerPlayer = killer == null ? null : GlobalListener.resolveAttackerPlayer(killer);
        DPlayer pusher = null;
        if (killer == null && voidDeath) {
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
            String pusherName = (pusher.getTeamColor() != null ? pusher.getTeamColor() : "§c") + pusher.getName();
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
            HeldItemHider.show(p);
            HeldItemHider.setSpectatorViewer(p, true);
            if (revelationCinematic.isActive()) {
                revelationCinematic.syncSpectatorVisibility();
            } else {
                choicePhase.showAllToViewer(p);
            }
            NMSUtils.refreshViewerAfterTeleport(p);
        }
    }

    public void removePlayer(DPlayer dp) {
        if (!this.players.remove(dp)) return;
        if (dp.getPlayer() != null) {
            HeldItemHider.show(dp.getPlayer());
            if (!revelationCinematic.isActive()) {
                choicePhase.showAllToViewer(dp.getPlayer());
            }
        }
        updateAllScoreboards();

        if (this.players.isEmpty() && this.currentTask != null
                && (this.phase == ExpeditionPhase.FATAL_TRAP || this.phase == ExpeditionPhase.CHOICE)) {
            this.currentTask.finish();
            return;
        }
        choicePhase.checkAllReady();
    }

    public Location getSpectatorJoinLocation() {
        if (revelationCinematic.isActive() && revelationCinematic.getActiveSpecLocation() != null) {
            return revelationCinematic.getActiveSpecLocation();
        }
        for (DPlayer active : this.players) {
            Player p = active.getPlayer();
            if (p != null && p.isOnline() && p.getGameMode() != GameMode.SPECTATOR) {
                return p.getLocation();
            }
        }
        return this.currentRoom != null ? this.currentRoom.getSpawn() : null;
    }

    public void syncSpectatorVisibility(Player spectator) {
        if (spectator == null) return;
        if (revelationCinematic.isActive()) {
            revelationCinematic.syncSpectatorVisibility();
        } else {
            choicePhase.showAllToViewer(spectator);
        }
        NMSUtils.refreshViewerAfterTeleport(spectator);
    }

    public boolean skipCurrentPhase() {
        if (this.currentTask != null) {
            this.currentTask.finish();
            return true;
        }
        return revelationCinematic.skip();
    }

    public boolean isCompletelyFrozen(UUID uuid) {
        return revelationCinematic.isCompletelyFrozen(uuid);
    }

    public boolean isFrozenHorizontallyOnly(UUID uuid) {
        return revelationCinematic.isFrozenHorizontallyOnly(uuid);
    }

    public void selectChoice(DPlayer dp, DPlayer.Choice newChoice) {
        choicePhase.selectChoice(dp, newChoice);
    }

    WaitTask getCurrentTask() {
        return this.currentTask;
    }

    void setActivePlayers(List<DPlayer> activePlayers) {
        this.players = new ArrayList<>(activePlayers);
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
        NMSUtils.refreshAllViewersAfterTeleport();
    }

    void updateAllScoreboards() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Plugin.getInstance().getScoreboardManager().updateBoard(p);
        }
    }

    void endExpedition() {
        cancel();
        this.phase = ExpeditionPhase.FINISHED;

        game.getDeck().addCards(cardsDrawn);
        game.getDeck().shuffle();
        cardsDrawn.clear();

        Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§l=== EXPÉDITION #" + expeditionNumber + " TERMINÉE ===");
        game.onExpeditionFinished();
    }

    void broadcast(String message) {
        String formatted = (message.contains("===") || message.contains("---"))
                ? message
                : Plugin.getPrefix() + message;
        Bukkit.broadcastMessage(formatted);
    }

    @Getter
    static class LeavingReward {
        private final DPlayer player;
        private final int banked;
        private final int shareFromPath;
        private final int treasureGain;
        private final boolean solo;
        private final int treasuresCount;
        private boolean applied = false;

        LeavingReward(DPlayer player, int banked, int shareFromPath, int treasureGain, boolean solo, int treasuresCount) {
            this.player = player;
            this.banked = banked;
            this.shareFromPath = shareFromPath;
            this.treasureGain = treasureGain;
            this.solo = solo;
            this.treasuresCount = treasuresCount;
        }
    }
}