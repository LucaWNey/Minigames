package fr.neyuux.minigames;

import fr.neyuux.minigames.commands.MGMainCommand;
import fr.neyuux.minigames.games.diamants.commands.DiamantsCommand;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.listeners.GlobalListener;
import fr.neyuux.minigames.utils.NMSUtils;
import io.github.pr0methean.betterrandom.prng.Pcg64Random;
import io.github.pr0methean.betterrandom.seed.DefaultSeedGenerator;
import lombok.Getter;
import lombok.NonNull;
import net.minecraft.server.v1_8_R3.IChatBaseComponent;
import net.minecraft.server.v1_8_R3.PacketPlayOutChat;
import net.minecraft.server.v1_8_R3.PacketPlayOutPlayerListHeaderFooter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandMap;
import org.bukkit.craftbukkit.v1_8_R3.CraftServer;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;

@Getter
public class Plugin extends JavaPlugin {

    private static Plugin INSTANCE;
    private static final String PREFIX_ARROW = " §8§l» §r";
    private static final String WORLD_NAME = "Minigames";
    public static final Pcg64Random RANDOM = new Pcg64Random(DefaultSeedGenerator.DEFAULT_SEED_GENERATOR);


    private GameManager gameManager;
    private ScoreboardManager scoreboardManager;
    private ActionBarManager actionBarManager;
    private World world;


    @Override
    public void onEnable() {
        INSTANCE = this;

        this.gameManager = new GameManager();
        this.scoreboardManager = new ScoreboardManager(this);
        this.scoreboardManager.start();
        this.actionBarManager = new ActionBarManager(this);
        this.actionBarManager.start();
        this.world = Bukkit.getWorld(WORLD_NAME);
        if (this.world == null) {
            this.getLogger().warning("Le monde '" + WORLD_NAME + "' est introuvable ! Utilisation du monde par défaut.");
            this.world = Bukkit.getWorlds().get(0);
        }

        new GlobalListener().register();
        new CustomItemStack(Material.ACACIA_DOOR_ITEM).register();

        this.registerCommands(this.getCommandMap());

        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (this.gameManager != null && this.gameManager.getGameClass() != null) {
            this.gameManager.closeGame();
        }
        if (this.scoreboardManager != null) {
            this.scoreboardManager.stop();
        }
        if (this.actionBarManager != null) {
            this.actionBarManager.stop();
        }
        super.onDisable();
    }

    public static Plugin getInstance() {
        return INSTANCE;
    }

    public static String getPrefix() {
        return getInstance().getGameManager().getCurrentGame().getPrefix() + PREFIX_ARROW;
    }

    public static String getPrefixWithoutArrow() {
        return getInstance().getGameManager().getCurrentGame().getPrefix();
    }


    public static void updateTab(Player player) {
        setPlayerTabList(player, getPrefixWithoutArrow() + "\n" + "§fBienvenue sur la map de §c§lNeyuux_" + "\n" + "§bDev by §c§lNeyuux_§b & §c§lKamikalios" + "\n", "\n" + "§fMerci à moi même.");
    }

    public CommandMap getCommandMap() {
        return ((CraftServer) Bukkit.getServer()).getCommandMap();
    }

    private void registerCommands(@NonNull CommandMap commandMap) {
        new MGMainCommand(this).registerCommand(commandMap);
        new DiamantsCommand(this).registerCommand(commandMap);
    }


    public static void setPlayerTabList(Player player, String header, String footer) {
        NMSUtils.setTabList(player, header, footer);
    }

    public static void sendActionBar(Player p, String message) {
        NMSUtils.sendActionBar(p, message);
    }

    public static void sendActionBarToAllPlayers(String msg) {
        for (Player player : Bukkit.getOnlinePlayers())
            sendActionBar(player, msg);
    }
}
