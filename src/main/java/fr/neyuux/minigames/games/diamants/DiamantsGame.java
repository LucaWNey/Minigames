package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.diamants.rooms.DRoomManager;
import fr.neyuux.minigames.games.diamants.traps.DTrapManager;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.TeamManager;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

@Getter
public class DiamantsGame {

    private final Diamants diamants;
    private final List<DPlayer> players;
    private final Deck deck;
    private final DRoomManager roomManager;
    private final DTrapManager trapManager;

    private int currentExpeditionNumber = 0;
    private Expedition currentExpedition;
    private int treasureCount = 0;

    public DiamantsGame(Diamants diamants) {
        this.diamants = diamants;
        this.players = Plugin.getInstance().getGameManager().getPlayingPlayers().stream()
                .map(gamePlayer -> (DPlayer) gamePlayer)
                .collect(Collectors.toList());
        this.deck = new Deck();
        this.roomManager = new DRoomManager();
        this.trapManager = new DTrapManager();
    }

    public void start() {
        deck.fillDefault();
        deck.shuffle();
        treasureCount = 0;
        currentExpeditionNumber = 0;

        TeamManager teamManager = Plugin.getInstance().getGameManager().getTeamManager();
        for (DPlayer player : players) {
            player.resetForNewGame();
            if (player.getTeam() == null) {
                GameTeam team = teamManager.createTeam();
                if (team != null) {
                    team.join(player);
                }
            }
        }

        startNextExpedition();
    }

    public void startNextExpedition() {
        if (currentExpeditionNumber >= Diamants.CONFIG.getExpeditionsCount()) {
            endGame();
            return;
        }

        List<DPlayer> activePlayers = players.stream()
                .filter(p -> p.getPlayer() != null && p.getPlayer().isOnline())
                .collect(Collectors.toList());

        if (activePlayers.isEmpty()) {
            endGame();
            return;
        }

        for (DPlayer dp : activePlayers) {
            dp.resetForNewExpedition();
            Player p = dp.getPlayer();
            if (p != null) {
                p.setGameMode(GameMode.ADVENTURE);
                p.setHealth(p.getMaxHealth());
                p.setFoodLevel(20);
            }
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
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§6§lGAGNANT : " + winner.getTeamColor() + winner.getName()
                    + " §7avec §e" + winner.getChestDiamonds() + " diamants §7!");
        }

        Bukkit.broadcastMessage(Plugin.getPrefix() + "§7Scores finaux :");
        for (DPlayer player : players) {
            String color = (player == winner) ? "§6" : "§7";
            Bukkit.broadcastMessage(Plugin.getPrefix() + color + player.getName() + " : " + player.getChestDiamonds() + " diamants");
        }

        players.forEach(DPlayer::resetForNewExpedition);
        Plugin.getInstance().getGameManager().setCurrentState(GameState.FINISHED);
    }

    public DPlayer getDPlayer(Player player) {
        return players.stream()
                .filter(p -> p.getPlayerUuid().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }
}