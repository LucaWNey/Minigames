package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.enums.GameState;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class StartSubCommand extends MGSubCommand {

    public StartSubCommand(@NonNull Plugin plugin) {
        super(plugin, "start", "Démarre le compte à rebours du mini-jeu", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (plugin.getGameManager().getGameClass() == null) {
            player.sendMessage(Plugin.getPrefix() + "§cAucun jeu n'est actuellement chargé.");
            return;
        }
        if (plugin.getGameManager().getCurrentState() != GameState.WAITING) {
            player.sendMessage(Plugin.getPrefix() + "§cLa partie est déjà en cours de lancement ou démarrée.");
            return;
        }

        if (!plugin.getGameManager().getGameClass().canStart()) {
            player.sendMessage(Plugin.getPrefix() + "§cLes conditions ne sont pas réunies pour démarrer la partie.");
            return;
        }

        plugin.getGameManager().startGame();
    }
}