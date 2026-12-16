package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.ActionBarManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import fr.neyuux.minigames.games.diamants.rooms.DChestManager;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DFatalTrap;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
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

        this.currentTask = new WaitTask(4, this::drawAndEnterNextRoom)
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
        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        this.chestManager.clear();
        game.getTrapManager().cleanupCurrentTrap();
        clearReadyItems();
        abm.removeGlobal(TIMER_BAR_KEY);
        Bukkit.getOnlinePlayers().forEach(p -> abm.removePlayer(p, CHOICE_BAR_KEY));
        showAllPlayers();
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
        for (DPlayer dp : this.players) {
            Player p = dp.getPlayer();
            if (p == null) {
                dp.setChoice(DPlayer.Choice.UNDECIDED);
                continue;
            }

            dp.setReady(false);
            giveReadyItem(dp);

            DPlayer.Choice initialChoice = DPlayer.Choice.UNDECIDED;
            if (this.currentRoom != null) {
                if (this.currentRoom.isInTrapdoorZone(p.getLocation())) {
                    initialChoice = DPlayer.Choice.CONTINUE;
                } else if (this.currentRoom.isInLadderZone(p.getLocation())) {
                    initialChoice = DPlayer.Choice.LEAVE;
                }
            }
            dp.setChoice(initialChoice);

            p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 1.2f);
            Title.builder()
                .title("§e§lFaites votre choix !")
                .subtitle("§aTrappe : Continuer §8| §cÉchelle : Rentrer")
                .fadeInTime(5)
                .showTime(20)
                .fadeOutTime(5)
                .build()
                .send(p);
            String barText = (initialChoice == DPlayer.Choice.CONTINUE) ? "§a✔ Choix : §lCONTINUER"
                    : (initialChoice == DPlayer.Choice.LEAVE) ? "§c✘ Choix : §lRENTRER"
                    : "§7⚓ Choix : §lAUCUN §8(Continuer par défaut)";
            abm.setPlayer(p, CHOICE_BAR_KEY, barText);
        }

        int choiceSeconds = Diamants.CONFIG.getChoiceTimeSeconds();
        this.currentTask = new WaitTask(choiceSeconds, this::startRevelationPhase)
                .actionBar(TIMER_BAR_KEY, t -> "§eTemps restant : §c§l" + t + "s")
                .titles(t -> Title.quick("§e§l" + t, "§7Placez-vous vite !"), 3, 2, 1)
                .sound(3, Sound.NOTE_STICKS, 1f, 1f)
                .sound(2, Sound.NOTE_STICKS, 1f, 1.2f)
                .sound(1, Sound.NOTE_STICKS, 1f, 1.5f)
                .action(5, () -> this.chestManager.collectRemaining(this.players))
                .start();
    }

    private void startRevelationPhase() {
        this.phase = ExpeditionPhase.REVELATION;
        showAllPlayers();
        this.chestManager.collectRemaining(this.players);

        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        for (DPlayer dp : this.players) {
            Player p = dp.getPlayer();
            if (p != null) {
                clearReadyItems();
                abm.removePlayer(p, CHOICE_BAR_KEY);
                p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 2.0f);
                Title.quick("§6§lRévélation !", "§7Les choix sont figés !").send(p);
            }
        }

        this.currentTask = new WaitTask(3, this::resolveChoices)
                .actionBar(TIMER_BAR_KEY, t -> "§6Révélation des choix... §e" + t + "s")
                .start();
    }

    private void resolveChoices() {
        List<DPlayer> staying = this.players.stream()
                .filter(DPlayer::isOnline)
                .filter(DPlayer::isAdvance)
                .collect(Collectors.toList());

        List<DPlayer> leaving = this.players.stream()
                .filter(DPlayer::isOnline)
                .filter(p -> !p.isAdvance())
                .collect(Collectors.toList());

        if (!leaving.isEmpty()) {
            handleLeavingPlayers(leaving);
        }

        this.players = new ArrayList<>(staying);
        updateAllScoreboards();

        if (this.players.isEmpty()) {
            endExpedition();
        } else {
            drawAndEnterNextRoom();
        }
    }

    private void handleLeavingPlayers(List<DPlayer> leaving) {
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
            dp.addPocketDiamonds(shareFromPath + treasureGain);
            int banked = dp.getPocketDiamonds();
            dp.bankDiamonds();

            String bonus = (shareFromPath > 0 ? " §7(dont §b+" + shareFromPath + " §7du chemin)" : "")
                    + (treasureGain > 0 ? " §6(dont +" + treasureGain + " de trésor !)" : "");
            dp.sendMessage(Plugin.getPrefix() + "§aTu remontes l'échelle avec §e" + banked + " diamants" + bonus + " §a! §7(Coffre : §a" + dp.getChestDiamonds() + "§7)");

            setTempSpectator(dp);
        }

        String names = leaving.stream()
                .map(dp -> dp.getTeamColor() + dp.getName())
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

        DFatalTrap activeTrap = game.getTrapManager().getActiveTrap();
        String deathMsg = (activeTrap != null)
                ? activeTrap.getDeathMessage(dp, killer)
                : dp.getTeamColor() + dp.getName() + " §ca succombé à la calamité !";

        Bukkit.broadcastMessage(Plugin.getPrefix() + deathMsg);
        setTempSpectator(dp);

        if (this.players.isEmpty() && this.currentTask != null) {
            this.currentTask.finish();
        }
    }

    public void setTempSpectator(DPlayer dp) {
        Player p = dp.getPlayer();
        if (p != null) {
            p.removePotionEffect(PotionEffectType.POISON);
            p.removePotionEffect(PotionEffectType.BLINDNESS);
            p.setHealth(p.getMaxHealth());
            p.setGameMode(GameMode.SPECTATOR);
        }
    }

    public void removePlayer(DPlayer dp) {
        if (!this.players.remove(dp)) return;

        if (this.phase == ExpeditionPhase.FATAL_TRAP && this.players.isEmpty() && this.currentTask != null) {
            this.currentTask.finish();
        }
        checkAllReady();
    }

    public boolean skipCurrentPhase() {
        if (this.currentTask == null) return false;
        this.currentTask.finish();
        return true;
    }

    private void applySafeCardEffect(Card card) {
        if (card instanceof DangerCard) {
            DangerCard danger = (DangerCard) card;
            dangersThisExpedition.add(danger);
            game.getTrapManager().trigger(danger.getCardType(), this, this.currentRoom, this.players, false);
            for (DPlayer dp : this.players) {
                dp.sendMessage(Plugin.getPrefix() + "§cPremier danger §4" + danger.getCardType().name() + " §crencontré ! Attention au prochain...");
            }

        } else if (card instanceof TreasureCard) {
            TreasureCard treasure = (TreasureCard) card;
            treasuresOnPath.add(treasure);
            this.chestManager.setupTreasureChest();
            for (DPlayer dp : this.players) {
                dp.sendMessage(Plugin.getPrefix() + "§6Un trésor repose dans le coffre ! §7(Récupérable en rentrant seul)");
            }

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
                String header = Plugin.getPrefix() + "§bLe contenu du coffre est réparti entre les explorateurs :";
                this.players.forEach(p -> p.sendMessage(header));

                for (DPlayer dp : this.players) {
                    String line = " §8• " + dp.getTeamColor() + dp.getName() + " §7reçoit §b" + sharePerPlayer + " " + diamondWord;
                    this.players.forEach(p -> p.sendMessage(line));
                }

                if (remainder > 0) {
                    String remWord = (remainder > 1) ? "diamants restent" : "diamant reste";
                    String remLine = " §8• §7" + remainder + " " + remWord + " sur le chemin.";
                    this.players.forEach(p -> p.sendMessage(remLine));
                }
            } else {
                String remWord = (remainder > 1) ? "diamants restent" : "diamant reste";
                String msg = Plugin.getPrefix() + "§7Pas assez de diamants pour tous : §b" + remainder + " " + remWord + " §7sur le chemin !";
                this.players.forEach(p -> p.sendMessage(msg));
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

    public void toggleReady(DPlayer dp) {
        if (this.phase != ExpeditionPhase.CHOICE || !this.players.contains(dp)) return;

        dp.setReady(!dp.isReady());
        giveReadyItem(dp);

        Player p = dp.getPlayer();
        if (p != null) {
            p.playSound(p.getLocation(), Sound.CLICK, 0.8f, dp.isReady() ? 1.5f : 0.8f);
            p.sendMessage(Plugin.getPrefix() + (dp.isReady() ? "§aTu es prêt !" : "§cTu n'es plus prêt."));
        }

        checkAllReady();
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

    private void giveReadyItem(DPlayer dp) {
        Player p = dp.getPlayer();
        if (p == null) return;

        byte dyeColor = dp.isReady() ? (byte) 10 : (byte) 8; // Vert lime (prêt) / Gris (pas prêt)
        String name = dp.isReady() ? "§a§lPRÊT §7(Clic droit pour annuler)" : "§7§lPAS PRÊT §7(Clic droit pour valider)";

        p.getInventory().setItem(4, new CustomItemStack(Material.INK_SACK, 1, dyeColor)
                .setDisplayName(name)
                .build());
        p.updateInventory();
    }

    private void clearReadyItems() {
        for (DPlayer dp : this.players) {
            dp.setReady(false);
            Player p = dp.getPlayer();
            if (p != null) {
                p.getInventory().setItem(4, null);
                p.updateInventory();
            }
        }
    }

    private void broadcast(String message) {
        String formatted = (message.contains("===") || message.contains("---"))
                ? message
                : Plugin.getPrefix() + message;
        this.players.forEach(p -> p.sendMessage(formatted));
    }
}