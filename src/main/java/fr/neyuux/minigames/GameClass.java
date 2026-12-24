package fr.neyuux.minigames;

import fr.minuskube.inv.SmartInventory;
import fr.neyuux.minigames.elo.EloDelta;
import fr.neyuux.minigames.elo.MatchRecord;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.*;

public abstract class GameClass {

    protected final GameManager gameManager = Plugin.getInstance().getGameManager();


    public abstract Games getGameEnum();

    public abstract SmartInventory getMainConfigInv();

    public abstract GamePlayer createPlayer(Player player);

    public abstract Set<GameListener> getListeners();

    public abstract void onEnable();

    public abstract void onDisable();

    public abstract int getTeamsSize();

    public abstract boolean canStart();

    /** Message d'erreur explicite si {@link #canStart()} retourne {@code false} (ou {@code null}). */
    public String getStartBlockReason() { return null; }

    public abstract void start();

    public abstract void stop();


    public boolean canBreakBlocks() { return false; }

    public boolean canPlaceBlocks() { return false; }

    public boolean canTakeDamage() { return false; }

    public boolean canPvP() { return false; }

    public boolean canLoseFood() { return false; }

    public boolean canDropItems() { return false; }

    public boolean canInteractWithBlock(PlayerInteractEvent event) { return false; }

    public boolean canDamageMobs() { return false; }

    public boolean canRegen() { return false; }

    public void processSpectator(GamePlayer gamePlayer) {}

    public void processPlayer(GamePlayer gamePlayer) {}

    public void onPlayerReconnect(GamePlayer gamePlayer) {}

    public List<String> getScoreboardLines(GamePlayer gamePlayer) {
        return Arrays.asList(
                "",
                "§fJeu : " + this.getGameEnum().getPrefix(),
                "§fRang : " + Plugin.getInstance().getEloManager()
                        .getGlobalRankDisplay(gamePlayer.getPlayerUuid())
                        .formatShort(),
                "§fÉtat : §e" + this.gameManager.getCurrentState().name(),
                "§fJoueurs : §a" + this.gameManager.getPlayingPlayers().size(),
                ""
        );
    }

    public Map<UUID, EloDelta> recordMatch(MatchRecord record) {
        return Plugin.getInstance().getEloManager().recordMatch(record);
    }
}
