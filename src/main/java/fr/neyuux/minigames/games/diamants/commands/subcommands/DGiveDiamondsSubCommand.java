package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class DGiveDiamondsSubCommand extends DiamantsSubCommand {

    public DGiveDiamondsSubCommand(@NonNull Plugin plugin) {
        super(plugin, "givediamonds", "Ajoute ou retire des diamants à un joueur", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        DiamantsGame game = requireRunningGame(player);
        if (game == null) return;

        if (args.length < 3) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " givediamonds <joueur> <montant> [chest|pocket]");
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(Plugin.getPrefix() + "§cJoueur introuvable.");
            return;
        }

        DPlayer dTarget = game.getDPlayer(target);
        if (dTarget == null) {
            player.sendMessage(Plugin.getPrefix() + "§cCe joueur ne participe pas à la partie.");
            return;
        }

        int amount;
        try {
            amount = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            player.sendMessage(Plugin.getPrefix() + "§cMontant invalide.");
            return;
        }

        boolean pocket = args.length >= 4 && args[3].equalsIgnoreCase("pocket");
        if (pocket) {
            dTarget.setPocketDiamonds(Math.max(0, dTarget.getPocketDiamonds() + amount));
        } else {
            dTarget.setChestDiamonds(Math.max(0, dTarget.getChestDiamonds() + amount));
        }

        Plugin.getInstance().getScoreboardManager().updateBoard(target);
        player.sendMessage(Plugin.getPrefix() + "§a" + (pocket ? "Poche" : "Coffre") + " de " + dTarget.getTeamColor()
                + dTarget.getName() + " §amis à jour (§b" + (pocket ? dTarget.getPocketDiamonds() : dTarget.getChestDiamonds()) + "◆§a).");
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return tabCompleteSearchPlayer(args, 1);
        }
        if (args.length == 3) {
            return Arrays.asList("5", "10", "25", "-5").stream()
                    .filter(s -> s.startsWith(args[2]))
                    .collect(Collectors.toList());
        }
        if (args.length == 4) {
            return Arrays.asList("chest", "pocket").stream()
                    .filter(s -> s.startsWith(args[3].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return null;
    }
}