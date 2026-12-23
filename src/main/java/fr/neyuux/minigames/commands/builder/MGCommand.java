package fr.neyuux.minigames.commands.builder;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import lombok.Getter;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.lang.reflect.Field;
import java.util.logging.Level;
import org.bukkit.command.SimpleCommandMap;
import java.util.Map;

public abstract class MGCommand implements TabExecutor {

    public static String SYMBOL_COLOR = "§8";
    public static String SLASH_COLOR = "§4";
    public static String COMMAND_COLOR = "§c";
    public static String DESCRIPTION_COLOR = "§f";
    public static String NO_PERMS_MESSAGE = "§cVous n'avez pas la permission d'exécuter cette commande.";

    public static final Predicate<Player>
            OPEN_USE = player -> true,
            OP_USE = player -> player.isOp() || Plugin.getInstance().getGameManager().getPlayer(player).map(GamePlayer::isOp).orElse(false);

    protected final Plugin plugin;

    @Getter
    @NonNull
    private final String name;

    @Getter
    @NonNull
    protected final String[] aliases;

    protected final Predicate<Player> permissionTest;
    protected final List<MGSubCommand> subCommands;

    protected MGCommand(@NonNull Plugin plugin, @NonNull String name, @NonNull String... aliases) {
        this(plugin, name, OPEN_USE, aliases);
    }

    protected MGCommand(@NonNull Plugin plugin, @NonNull String name, @NonNull Predicate<Player> permissionTest, @NonNull String... aliases) {
        this.plugin = plugin;
        this.name = name;
        this.permissionTest = permissionTest;
        this.aliases = aliases;
        this.subCommands = new ArrayList<>();
    }

    private CommandProvider registeredProvider;

    public void registerCommand(@NonNull CommandMap commandMap) {
        this.registeredProvider = new CommandProvider(this);
        commandMap.register("minigames", this.registeredProvider);
    }

    @SuppressWarnings("unchecked")
    public void unregisterCommand(@NonNull CommandMap commandMap) {
        if (this.registeredProvider == null) return;
        try {
            Field field = SimpleCommandMap.class.getDeclaredField("knownCommands");
            field.setAccessible(true);
            Map<String, Command> knownCommands = (Map<String, Command>) field.get(commandMap);
            if (knownCommands != null) {
                knownCommands.entrySet().removeIf(entry -> entry.getValue() == this.registeredProvider);
            }
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().log(Level.WARNING, "[Commands] Impossible de désenregistrer /" + getName(), e);
        }
        this.registeredProvider.unregister(commandMap);
        this.registeredProvider = null;
    }

    public void addSubCommand(MGSubCommand subCommand) {
        this.subCommands.add(subCommand);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;

        final Player player = (Player) sender;
        if (!this.permissionTest.test(player)) {
            player.sendMessage(Plugin.getPrefix() + NO_PERMS_MESSAGE);
            return true;
        }

        if (args.length == 0 || this.subCommands.isEmpty()) {
            this.executeCommand(player, label, args);
            return true;
        }

        final String subCommandName = args[0];
        Optional<MGSubCommand> optSubCommand = this.getSubCommand(subCommandName);

        if (optSubCommand.isPresent()) {
            final MGSubCommand subCommand = optSubCommand.get();
            if (subCommand.getPermissionTest().test(player)) {
                subCommand.executeCommand(player, label, args);
            } else {
                player.sendMessage(Plugin.getPrefix() + NO_PERMS_MESSAGE);
            }
        } else {
            this.sendUse(player, label);
        }
        return true;
    }

    @Override
    @Nullable
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player) || args.length == 0) return null;

        final Player player = (Player) sender;
        if (!this.permissionTest.test(player)) return null;

        if (args.length == 1) {
            return this.tabComplete(player, label, args);
        }

        Optional<MGSubCommand> optSubCommand = this.getSubCommand(args[0]);
        if (optSubCommand.isPresent() && optSubCommand.get().getPermissionTest().test(player)) {
            return optSubCommand.get().tabComplete(player, label, args);
        }
        return null;
    }

    @NonNull
    protected Optional<MGSubCommand> getSubCommand(String subCommandName) {
        return this.subCommands.stream()
                .filter(subCommand -> subCommand.matches(subCommandName))
                .findAny();
    }

    public void sendUse(@NonNull Player player, @NonNull String labelUsed) {
        player.sendMessage(SYMBOL_COLOR + "§l§o\u2219§r " + SLASH_COLOR + "/" + COMMAND_COLOR + labelUsed);

        if (!this.subCommands.isEmpty()) player.sendMessage(" ");
        this.subCommands.stream()
                .filter(subCommand -> subCommand.getPermissionTest().test(player))
                .forEach(subCommand -> player.sendMessage(
                        SYMBOL_COLOR + "» " + SLASH_COLOR + "/" + COMMAND_COLOR + labelUsed + " " + subCommand.getName()
                                + " " + SYMBOL_COLOR + ": " + DESCRIPTION_COLOR + subCommand.getDescription() + "."
                ));
    }

    protected abstract void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args);

    @Nullable
    protected List<String> tabComplete(Player player, String label, String[] args) {
        return this.subCommands.stream()
                .filter(subCommand -> subCommand.getPermissionTest().test(player))
                .map(MGSubCommand::getName)
                .filter(name -> name.toLowerCase().startsWith(args[0].toLowerCase()))
                .collect(Collectors.toList());
    }

    /**
     * Permet de récupérer le tabComplete pour les commandes nécessitant un paramètre joueur.
     *
     * @param args        Arguments de la commande
     * @param indexSearch Position du pseudo dans les arguments (ex: /tp Neyuux_ -> indexSearch = 0)
     * @return La liste des joueurs correspondants
     */
    protected List<String> tabCompleteSearchPlayer(String[] args, int indexSearch) {
        String prefix = (args.length > indexSearch) ? args[indexSearch].toLowerCase() : "";
        if (plugin.getGameManager().getGameClass() == null) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(playerName -> playerName.toLowerCase().startsWith(prefix))
                    .collect(Collectors.toList());
        }
        return plugin.getGameManager().getPlayingPlayers().stream()
                .map(GamePlayer::getName)
                .filter(playerName -> playerName.toLowerCase().startsWith(prefix))
                .collect(Collectors.toList());
    }
}