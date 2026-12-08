package fr.neyuux.minigames.commands.builder.games;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import lombok.NonNull;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Un alias de {@link MGCommand} mais sans les messages d'erreur de permission.
 */
public abstract class MiniGameCommand extends MGCommand {

    protected MiniGameCommand(@NonNull Plugin plugin, @NonNull String name, @NonNull String... aliases) {
        super(plugin, name, aliases);
    }

    protected MiniGameCommand(@NonNull Plugin plugin, @NonNull String name, @NonNull Predicate<Player> permissionTest, @NonNull String... aliases) {
        super(plugin, name, permissionTest, aliases);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) return true;

        final Player player = (Player) sender;
        if (this.permissionTest.test(player)) {
            if (args.length == 0 || this.subCommands.isEmpty()) {
                this.executeCommand(player, label, args);
            } else {
                Optional<MGSubCommand> optSubCommand = this.getSubCommand(args[0]);
                if (optSubCommand.isPresent()) {
                    final MGSubCommand subCommand = optSubCommand.get();
                    if (subCommand.getPermissionTest().test(player)) {
                        subCommand.executeCommand(player, label, args);
                    }
                } else {
                    this.sendUse(player, label);
                }
            }
        }
        return true;
    }

    @Override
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
}