package fr.neyuux.minigames.commands.builder;

import lombok.NonNull;
import org.bukkit.command.CommandSender;
import org.bukkit.command.defaults.BukkitCommand;

import java.util.Arrays;
import java.util.List;

public class CommandProvider extends BukkitCommand {

    private final MGCommand command;

    public CommandProvider(@NonNull MGCommand command) {
        super(command.getName(), "", "/" + command.getName(), Arrays.asList(command.getAliases()));
        this.command = command;
    }

    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        return this.command.onCommand(sender, this, commandLabel, args);
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) throws IllegalArgumentException {
        return this.command.onTabComplete(sender, this, alias, args);
    }
}