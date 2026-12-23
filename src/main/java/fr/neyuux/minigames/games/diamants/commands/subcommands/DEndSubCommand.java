package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class DEndSubCommand extends DiamantsSubCommand {

    public DEndSubCommand(@NonNull Plugin plugin) {
        super(plugin, "end", "Termine la partie et lance le podium", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        DiamantsGame game = requireRunningGame(player);
        if (game == null) return;
        if (plugin.getGameManager().getCurrentState() == GameState.FINISHED) {
            player.sendMessage(Plugin.getPrefix() + "§cLa partie est déjà terminée.");
            return;
        }

        game.endGame();
        player.sendMessage(Plugin.getPrefix() + "§aFin de partie déclenchée.");
    }
}