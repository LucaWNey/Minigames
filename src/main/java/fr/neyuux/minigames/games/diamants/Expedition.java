package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import lombok.Getter;
import org.bukkit.ChatColor;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class Expedition {

    private final DiamantsGame game;
    @Getter private final int expeditionNumber;
    @Getter private List<DPlayer> players;
    @Getter private int currentRound = 0;

    @Getter private int diamondsOnPath = 0;
    @Getter private final List<TreasureCard> treasuresOnPath = new ArrayList<>();
    @Getter private final List<DangerCard> dangersThisExpedition = new ArrayList<>();
    private final List<Card> cardsDrawn = new ArrayList<>();

    private boolean waitingForChoices = false;
    private BukkitTask roundTask;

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

        broadcast("§6§l=== EXPÉDITION #" + expeditionNumber + " ===");
        broadcast("§7" + players.size() + " joueurs participent");

        startNextRound();
    }

    public void cancel() {
        waitingForChoices = false;
        if (roundTask != null) {
            roundTask.cancel();
            roundTask = null;
        }
    }

    private void startNextRound() {
        if (players.isEmpty()) {
            endExpedition();
            return;
        }

        currentRound++;
        waitingForChoices = true;

        for (DPlayer player : players) {
            player.sendMessage(ChatColor.GOLD + "--- Manche " + currentRound + " ---");
            player.sendMessage("§ePoche : §b" + player.getPocketDiamonds() + " §7| §eCoffre : §a" + player.getChestDiamonds() + " §7| §eChemin : §b" + diamondsOnPath);
            player.sendMessage(ChatColor.GREEN + "Fais ton choix : continuer ou rentrer au campement !");
        }

        long delayTicks = Diamants.CONFIG.getChoiceTimeSeconds() * 20L;
        roundTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (waitingForChoices) {
                    processRound();
                }
            }
        }.runTaskLater(Plugin.getInstance(), delayTicks);
    }

    public void handlePlayerChoice(DPlayer player, boolean wantsToContinue) {
        if (!waitingForChoices) return;

        player.setAdvance(wantsToContinue);
        player.sendMessage(wantsToContinue
                ? ChatColor.GREEN + "Tu continues l'expédition !"
                : ChatColor.RED + "Tu rentres au campement !");
    }

    private void processRound() {
        if (!waitingForChoices) return;
        waitingForChoices = false;

        List<DPlayer> staying = players.stream()
                .filter(DPlayer::isAdvance)
                .filter(DPlayer::isOnline)
                .collect(Collectors.toList());

        List<DPlayer> leaving = players.stream()
                .filter(p -> !p.isAdvance())
                .collect(Collectors.toList());

        // 1. Gestion des joueurs qui rentrent au campement (partage du chemin + trésors en solo)
        if (!leaving.isEmpty()) {
            handleLeavingPlayers(leaving);
        }

        if (staying.isEmpty()) {
            players.clear();
            endExpedition();
            return;
        }

        // 2. Pioche de la carte suivante pour ceux qui continuent
        Card drawnCard = game.getDeck().draw();
        if (drawnCard == null) {
            broadcast("§cLa pioche est vide ! Tous les explorateurs rentrent avec leur poche.");
            staying.forEach(DPlayer::bankDiamonds);
            players.clear();
            endExpedition();
            return;
        }

        cardsDrawn.add(drawnCard);
        players = new ArrayList<>(staying);

        String cardMessage = getCardMessage(drawnCard);
        for (DPlayer player : staying) {
            player.sendMessage(cardMessage);
        }

        applyCardEffect(drawnCard, staying);

        if (players.isEmpty()) {
            endExpedition();
        } else {
            startNextRound();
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
                cardsDrawn.remove(treasure); // Trésor définitivement retiré du deck
            }
            treasuresOnPath.clear();
        }

        for (DPlayer player : leaving) {
            player.addPocketDiamonds(shareFromPath + treasureGain);
            int banked = player.getPocketDiamonds();
            player.bankDiamonds();

            String bonus = (shareFromPath > 0 ? " §7(dont §b+" + shareFromPath + " §7du chemin)" : "")
                    + (treasureGain > 0 ? " §6(dont +" + treasureGain + " de trésor !)" : "");
            player.sendMessage("§aTu rentres au campement avec §e" + banked + " diamants" + bonus + " §a! §7(Coffre : §a" + player.getChestDiamonds() + "§7)");
        }
    }

    private String getCardMessage(Card card) {
        if (card instanceof DangerCard) {
            return "§cCarte piochée : §lDANGER - " + ((DangerCard) card).getType().name();
        } else if (card instanceof TreasureCard) {
            return "§6Carte piochée : §lTRÉSOR §e(" + ((TreasureCard) card).getValue() + " diamants)";
        } else if (card instanceof DiamondsCard) {
            return "§bCarte piochée : §lDIAMANTS §f(" + ((DiamondsCard) card).getDiamonds() + ")";
        }
        return "§fCarte piochée : INCONNUE";
    }

    private void applyCardEffect(Card card, List<DPlayer> staying) {
        if (card instanceof DangerCard) {
            applyDangerEffect((DangerCard) card, staying);
        } else if (card instanceof TreasureCard) {
            applyTreasureEffect((TreasureCard) card, staying);
        } else if (card instanceof DiamondsCard) {
            applyDiamondsEffect((DiamondsCard) card, staying);
        }
    }

    private void applyDangerEffect(DangerCard danger, List<DPlayer> staying) {
        DangerCard.DangerCardType type = danger.getType();

        boolean alreadyMet = dangersThisExpedition.stream()
                .anyMatch(d -> d.getType() == type);

        if (alreadyMet) {
            for (DPlayer player : staying) {
                int lost = player.getPocketDiamonds();
                player.losePocketDiamonds();
                player.setAdvance(false);
                player.sendMessage("§c§lDouble calamité (" + type.name() + ") ! Tu fuis et perds tes §e" + lost + " diamants §cen poche !");
            }
            cardsDrawn.remove(danger); // Ce danger est définitivement retiré du deck
            this.players.clear();
        } else {
            dangersThisExpedition.add(danger);
            for (DPlayer player : staying) {
                player.sendMessage("§ePremier danger §c" + type.name() + " §erencontré ! Attention au prochain...");
            }
        }
    }

    private void applyTreasureEffect(TreasureCard treasure, List<DPlayer> staying) {
        treasuresOnPath.add(treasure);
        String msg = "§6Un trésor de §e" + treasure.getValue() + " diamants §6est posé sur le chemin ! §7(Récupérable en rentrant seul)";
        for (DPlayer player : staying) {
            player.sendMessage(msg);
        }
    }

    private void applyDiamondsEffect(DiamondsCard diamonds, List<DPlayer> staying) {
        int totalValue = diamonds.getDiamonds();
        if (staying.isEmpty()) return;

        int sharePerPlayer = totalValue / staying.size();
        int remainder = totalValue % staying.size();
        diamondsOnPath += remainder;

        for (DPlayer player : staying) {
            player.addPocketDiamonds(sharePerPlayer);
            player.sendMessage("§aTu reçois §b+" + sharePerPlayer + " diamants §7en poche"
                    + (remainder > 0 ? " §7(§b" + remainder + " §7restent sur le chemin)" : ""));
        }
    }

    private void endExpedition() {
        cancel();

        // Remet les cartes piochées (sauf double danger et trésors pris) dans le deck et remélange
        game.getDeck().addCards(cardsDrawn);
        game.getDeck().shuffle();
        cardsDrawn.clear();

        broadcast("§6§l=== EXPÉDITION #" + expeditionNumber + " TERMINÉE ===");
        game.onExpeditionFinished();
    }

    private void broadcast(String message) {
        players.forEach(p -> p.sendMessage(message));
    }

    public List<DPlayer> getRemainingPlayers() {
        return new ArrayList<>(players);
    }
}