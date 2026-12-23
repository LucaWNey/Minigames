package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class DSkipSubCommand extends DiamantsSubCommand {

    public DSkipSubCommand(@NonNull Plugin plugin) {
        super(plugin, "skip", "Passe immédiatement la phase en cours", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        DiamantsGame game = requireRunningGame(player);
        if (game == null) return;

        Expedition exp = game.getCurrentExpedition();
        if (exp == null || !exp.skipCurrentPhase()) {
            player.sendMessage(Plugin.getPrefix() + "§cAucune phase active à passer.");
            return;
        }

        player.sendMessage(Plugin.getPrefix() + "§aPhase passée !");
    }
}