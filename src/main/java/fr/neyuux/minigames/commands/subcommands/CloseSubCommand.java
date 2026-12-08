package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class CloseSubCommand extends MGSubCommand {

    public CloseSubCommand(@NonNull Plugin plugin) {
        super(plugin, "close", "Ferme le mini-jeu et renvoie au lobby", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        plugin.getGameManager().closeGame();
    }
}