package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.GameClass;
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
        GameClass gameClass = plugin.getGameManager().getGameClass();
        if (gameClass == null) {
            player.sendMessage(Plugin.getPrefix() + "§cAucun jeu n'est actuellement chargé.");
            return;
        }
        if (plugin.getGameManager().getCurrentState() != GameState.WAITING) {
            player.sendMessage(Plugin.getPrefix() + "§cLa partie est déjà en cours de lancement ou démarrée.");
            return;
        }
        if (!gameClass.canStart()) {
            String reason = gameClass.getStartBlockReason();
            player.sendMessage(Plugin.getPrefix() + "§c" + (reason != null ? reason : "Impossible de démarrer la partie pour le moment."));
            return;
        }

        plugin.getGameManager().startGame();
    }
}