package fr.neyuux.minigames;

import fr.neyuux.minigames.chat.ChatManager;
import fr.neyuux.minigames.commands.MGMainCommand;
import fr.neyuux.minigames.database.DatabaseConfig;
import fr.neyuux.minigames.database.DatabaseManager;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.EloDisplayManager;
import fr.neyuux.minigames.elo.EloManager;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsCommand;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsSimulationStorage;
import fr.neyuux.minigames.games.pvpkits.commands.builder.PvPKitsCommand;
import fr.neyuux.minigames.items.CustomItemListener;
import fr.neyuux.minigames.listeners.GlobalListener;
import fr.neyuux.minigames.utils.HeldItemHider;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.PotionAttackDamageNerf;
import io.github.pr0methean.betterrandom.prng.Pcg64Random;
import io.github.pr0methean.betterrandom.seed.SecureRandomSeedGenerator;
import lombok.Getter;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.CommandMap;
import org.bukkit.craftbukkit.v1_8_R3.CraftServer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.util.Locale;
import java.util.logging.Level;
import fr.neyuux.minigames.commands.builder.MGCommand;
import java.util.ArrayList;
import java.util.List;

@Getter
public class Plugin extends JavaPlugin {

    private static Plugin INSTANCE;
    private static final String PREFIX_ARROW = " §8§l» §r";
    private static final String WORLD_NAME = "Minigames";
    public static final Pcg64Random RANDOM = new Pcg64Random(SecureRandomSeedGenerator.DEFAULT_INSTANCE);


    private GameManager gameManager;
    private ScoreboardManager scoreboardManager;
    private ActionBarManager actionBarManager;
    private ChatManager chatManager;
    private DatabaseManager databaseManager;
    private EloManager eloManager;
    private EloDisplayManager eloDisplayManager;
    private DiamantsSimulationStorage diamantsSimulationStorage;
    private World world;
    private final List<MGCommand> registeredCommands = new ArrayList<>();


    @Override
    public void onEnable() {
        INSTANCE = this;

        this.saveDefaultConfig();
        this.initGameDataFolders();
        this.diamantsSimulationStorage = new DiamantsSimulationStorage(
                this.getGameDataFolder(Games.DIAMANTS),
                this.getLogger()
        );

        try {
            PotionAttackDamageNerf.install(this.getLogger());
        } catch (ReflectiveOperationException e) {
            this.getLogger().log(Level.SEVERE, "[NMS] Impossible d'installer le patch dynamique de la Force.", e);
        }

        DatabaseConfig dbConfig = new DatabaseConfig(this.getConfig());
        this.databaseManager = new DatabaseManager(dbConfig, this.getLogger());
        try {
            this.databaseManager.connect();
        } catch (SQLException e) {
            this.getLogger().log(Level.SEVERE, "[Database] Impossible de se connecter à MySQL. Le système d'Elo fonctionnera en mode hors-ligne (non persisté).", e);
        }

        this.world = Bukkit.getWorld(WORLD_NAME);
        if (this.world == null) {
            this.getLogger().warning("Le monde '" + WORLD_NAME + "' est introuvable ! Utilisation du monde par défaut.");
            this.world = Bukkit.getWorlds().get(0);
        }

        this.gameManager = new GameManager();
        this.scoreboardManager = new ScoreboardManager(this);
        this.scoreboardManager.start();
        this.actionBarManager = new ActionBarManager(this);
        this.actionBarManager.start();
        this.chatManager = new ChatManager(this);
        this.eloDisplayManager = new EloDisplayManager(this);

        EloConfig eloConfig = new EloConfig(this.getConfig());
        this.eloManager = new EloManager(this, this.databaseManager, eloConfig);
        this.eloManager.init();

        new GlobalListener().register();
        new CustomItemListener().register();

        this.registerCommands(this.getCommandMap());

        // Activation à chaud (ex: via NeyGin_Core) : PlayerJoinEvent ne se déclenche pas pour les joueurs déjà en ligne
        for (Player online : Bukkit.getOnlinePlayers()) {
            this.eloManager.preloadOnlinePlayerAsync(online);
            this.gameManager.processPlayer(online, false);
            this.chatManager.syncPlayer(online);
            Plugin.updateTab(online);
            this.scoreboardManager.createBoard(online);
        }

        this.eloDisplayManager.refreshAll();
        HeldItemHider.injectAll();

        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (this.gameManager != null && this.gameManager.getGameClass() != null) {
            this.gameManager.closeGame();
        }
        PotionAttackDamageNerf.reset();
        HeldItemHider.clear();
        HeldItemHider.uninjectAll();
        if (this.scoreboardManager != null) {
            this.scoreboardManager.stop();
        }
        if (this.actionBarManager != null) {
            this.actionBarManager.stop();
        }
        if (this.eloDisplayManager != null) {
            this.eloDisplayManager.hideAll();
        }
        CommandMap commandMap = this.getCommandMap();
        for (MGCommand cmd : this.registeredCommands) {
            cmd.unregisterCommand(commandMap);
        }
        this.registeredCommands.clear();
        CustomItemListener.clearHandlers();

        if (this.databaseManager != null) {
            this.databaseManager.close();
        }
        super.onDisable();
        INSTANCE = null;
    }

    /**
     * Retourne un monde chargé par son nom, ou le charge depuis le disque s'il existe.
     * Repli sécurisé sur {@link #world} si le dossier du monde est absent.
     */
    public World getOrLoadWorld(String worldName) {
        if (worldName == null || worldName.isEmpty() || worldName.equals(WORLD_NAME)) {
            return this.world;
        }

        World existing = Bukkit.getWorld(worldName);
        if (existing != null) {
            return existing;
        }

        File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
        if (worldFolder.isDirectory()) {
            World loaded = new WorldCreator(worldName).createWorld();
            if (loaded != null) {
                return loaded;
            }
        }

        this.getLogger().warning("Le monde '" + worldName + "' est introuvable ! Utilisation de '" + this.world.getName() + "'.");
        return this.world;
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

    private void initGameDataFolders() {
        for (Games game : Games.values()) {
            if (game == Games.NONE) continue;
            File folder = getGameDataFolder(game);
            if (!folder.exists() && !folder.mkdirs()) {
                this.getLogger().warning("Impossible de créer le dossier de configuration pour " + game.name() + " : " + folder.getPath());
            }
        }
    }

    public File getGameDataFolder(@NonNull Games game) {
        if (game == Games.NONE) {
            return this.getDataFolder();
        }
        File folder = new File(this.getDataFolder(), game.name().toLowerCase(Locale.ROOT));
        if (!folder.exists()) {
            folder.mkdirs();
        }
        return folder;
    }

    private void registerCommands(@NonNull CommandMap commandMap) {
        MGMainCommand mainCmd = new MGMainCommand(this);
        mainCmd.registerCommand(commandMap);
        this.registeredCommands.add(mainCmd);

        DiamantsCommand diamantsCmd = new DiamantsCommand(this);
        diamantsCmd.registerCommand(commandMap);
        this.registeredCommands.add(diamantsCmd);

        PvPKitsCommand pvpkitsCmd = new PvPKitsCommand(this);
        pvpkitsCmd.registerCommand(commandMap);
        this.registeredCommands.add(pvpkitsCmd);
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
