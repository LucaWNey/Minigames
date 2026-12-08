package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class StopSubCommand extends MGSubCommand {

    public StopSubCommand(@NonNull Plugin plugin) {
        super(plugin, "stop", "Arrête la partie en cours", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (plugin.getGameManager().getGameClass() == null) {
            player.sendMessage(Plugin.getPrefix() + "§cAucun jeu n'est actuellement chargé.");
            return;
        }

        plugin.getGameManager().stopGame();
        player.sendMessage(Plugin.getPrefix() + "§aLa partie a été arrêtée.");
    }
}