package fr.neyuux.minigames;

import fr.minuskube.inv.SmartInventory;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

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

    public abstract void start();

    public abstract void stop();


    public void processSpectator(GamePlayer gamePlayer) {
        Player player = gamePlayer.getPlayer();
        Games game = this.getGameEnum();

        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(gameManager.getPlayers()
                .stream()
                .filter(gamePlayer1 -> !gamePlayer1.isSpectator() && gamePlayer1.isOnline())
                .map(gamePlayer1 -> gamePlayer1.getPlayer().getLocation())
                .findAny()
                .orElse(new Location(Plugin.getInstance().getWorld(), game.getSpawnX(), game.getSpawnY(), game.getSpawnZ())));

    }

    public void processPlayer(GamePlayer gamePlayer) {

        Player player = gamePlayer.getPlayer();

        if (this.getGameEnum() == Games.NONE) {
            player.setGameMode(GameMode.ADVENTURE);
            player.getInventory().clear();
            player.getInventory().setArmorContents(new ItemStack[0]);
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false));
        }
    }

}
