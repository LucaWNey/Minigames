package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import lombok.Getter;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.stream.Collectors;

@Getter
public class DiamantsGame {

    private final Diamants diamants;
    private final List<DPlayer> players;
    private final Deck deck;
    private int currentExpeditionNumber = 0;
    private Expedition currentExpedition;
    private int treasureCount = 0;

    public DiamantsGame(Diamants diamants) {
        this.diamants = diamants;
        this.players = Plugin.getInstance().getGameManager().getPlayingPlayers().stream()
                .map(gamePlayer -> (DPlayer) gamePlayer)
                .collect(Collectors.toList());
        this.deck = new Deck();
    }

    public void start() {
        deck.fillDefault();
        deck.shuffle();
        treasureCount = 0;
        currentExpeditionNumber = 0;
        players.forEach(DPlayer::resetForNewGame);

        startNextExpedition();
    }

    public void startNextExpedition() {
        if (currentExpeditionNumber >= Diamants.CONFIG.getExpeditionsCount()) {
            endGame();
            return;
        }

        players.forEach(DPlayer::resetForNewExpedition);

        List<DPlayer> activePlayers = players.stream()
                .filter(p -> p.getPlayer() != null && p.getPlayer().isOnline())
                .collect(Collectors.toList());

        if (activePlayers.isEmpty()) {
            endGame();
            return;
        }

        currentExpeditionNumber++;

        Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§l=== EXPÉDITION #" + currentExpeditionNumber + " DÉMARRÉE ===");

        currentExpedition = new Expedition(this, currentExpeditionNumber, activePlayers);
        currentExpedition.start();
    }

    public void onExpeditionFinished() {
        currentExpedition = null;
        startNextExpedition();
    }

    public void incrementTreasureCount() {
        this.treasureCount++;
    }

    public void forceStop() {
        if (currentExpedition != null) {
            currentExpedition.cancel();
            currentExpedition = null;
        }
    }

    public void endGame() {
        forceStop();

        DPlayer winner = null;
        int maxDiamonds = -1;

        for (DPlayer player : players) {
            if (player.getChestDiamonds() > maxDiamonds) {
                maxDiamonds = player.getChestDiamonds();
                winner = player;
            }
        }

        Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§l=== FIN DE LA PARTIE ===");
        if (winner != null) {
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§lGAGNANT : §e" + winner.getName() +
                    " §7avec §e" + winner.getChestDiamonds() + " diamants§7!");
        }

        Bukkit.broadcastMessage(Plugin.getPrefix() + "§7Scores finaux :");
        for (DPlayer player : players) {
            String color = (player == winner) ? "§6" : "§7";
            Bukkit.broadcastMessage(Plugin.getPrefix() + color + player.getName() + " : " + player.getChestDiamonds() + " diamants");
        }

        players.forEach(DPlayer::resetForNewExpedition);
        Plugin.getInstance().getGameManager().setCurrentState(GameState.FINISHED);
    }

    public DPlayer getDPlayer(org.bukkit.entity.Player player) {
        return players.stream()
                .filter(p -> p.getPlayerUuid().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }
}