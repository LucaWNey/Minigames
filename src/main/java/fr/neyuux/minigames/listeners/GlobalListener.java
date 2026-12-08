package fr.neyuux.minigames.listeners;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Optional;

public class GlobalListener extends GameListener {

    private final GameManager gameManager = Plugin.getInstance().getGameManager();

    @EventHandler
    public void onJoin(PlayerJoinEvent ev) {
        Player player = ev.getPlayer();
        Optional<GamePlayer> optionalGamePlayer = this.gameManager.getPlayer(player);

        Plugin.updateTab(player);

        if (optionalGamePlayer.isPresent()) {
            GamePlayer gamePlayer = optionalGamePlayer.get();
            gamePlayer.getWaitingMessages().forEach(player::sendMessage);
            gamePlayer.getWaitingMessages().clear();

            if (gamePlayer.isSpectator()) {
                this.gameManager.processSpectator(gamePlayer);
            } else if (this.gameManager.getCurrentState() == GameState.WAITING
                    || this.gameManager.getCurrentState() == GameState.STARTING) {
                this.gameManager.processPlayer(gamePlayer);
            }
        } else if (this.gameManager.getGameClass() != null) {
            GamePlayer gamePlayer = this.gameManager.getGameClass().createPlayer(player);
            this.gameManager.getPlayers().add(gamePlayer);

            if (this.gameManager.getCurrentState() == GameState.PLAYING
                    || this.gameManager.getCurrentState() == GameState.FINISHED) {
                gamePlayer.setSpectator(true);
                this.gameManager.processSpectator(gamePlayer);
            } else {
                this.gameManager.processPlayer(gamePlayer);
            }
        } else {
            this.gameManager.processPlayer(player);
        }

        Plugin.getInstance().getScoreboardManager().createBoard(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent ev) {
        Plugin.getInstance().getScoreboardManager().deleteBoard(ev.getPlayer());
    }
}