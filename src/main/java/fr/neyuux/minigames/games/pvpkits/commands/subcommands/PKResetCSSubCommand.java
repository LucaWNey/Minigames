package fr.neyuux.minigames.games.pvpkits.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.List;

public class PKResetCSSubCommand extends MGSubCommand {

    public PKResetCSSubCommand(@NonNull Plugin plugin) {
        super(plugin, "resetcs", "Recharge la Capacité Spéciale d'un joueur", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (!(plugin.getGameManager().getGameClass() instanceof PvPKits)) {
            player.sendMessage(Plugin.getPrefix() + "§cPvPKits n'est pas actif.");
            return;
        }

        Player target = (args.length >= 2) ? Bukkit.getPlayer(args[1]) : player;
        if (target == null) {
            player.sendMessage(Plugin.getPrefix() + "§cJoueur introuvable.");
            return;
        }

        plugin.getGameManager().getPlayer(target).ifPresent(gp -> {
            if (gp instanceof PKPlayer) {
                ((PKPlayer) gp).setCSState(CSState.READY);
                player.sendMessage(Plugin.getPrefix() + "§aCS de §f" + target.getName() + " §arechargée.");
            }
        });
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        return (args.length == 2) ? this.tabCompleteSearchPlayer(args, 1) : null;
    }
}
