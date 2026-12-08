package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class LaunchSubCommand extends MGSubCommand {

    public LaunchSubCommand(@NonNull Plugin plugin) {
        super(plugin, "launch", "Charge un mini-jeu depuis le lobby", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (args.length < 2) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " launch <jeu>");
            return;
        }

        try {
            Games game = Games.valueOf(args[1].toUpperCase());
            if (game == Games.NONE) {
                player.sendMessage(Plugin.getPrefix() + "§cVous ne pouvez pas lancer le lobby.");
                return;
            }
            plugin.getGameManager().launchGame(game);
        } catch (IllegalArgumentException e) {
            player.sendMessage(Plugin.getPrefix() + "§cCe mini-jeu n'existe pas.");
        }
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return Arrays.stream(Games.values())
                    .filter(g -> g != Games.NONE)
                    .map(Enum::name)
                    .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return null;
    }
}