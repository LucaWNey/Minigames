package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.items.OpComparatorItem;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class OpSubCommand extends MGSubCommand {

    public OpSubCommand(@NonNull Plugin plugin) {
        super(plugin, "op", "Gère les OP de la partie (add/remove/list)", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (args.length < 2) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " op <add|remove|list> [joueur]");
            return;
        }

        String action = args[1].toLowerCase();

        if (action.equals("list")) {
            String ops = plugin.getGameManager().getOPs().stream()
                    .map(GamePlayer::getName)
                    .collect(Collectors.joining("§7, §c"));
            player.sendMessage(Plugin.getPrefix() + "§7Configurateurs : §c" + (ops.isEmpty() ? "Aucun" : ops));
            return;
        }

        if (args.length < 3) {
            player.sendMessage(Plugin.getPrefix() + "§cPrécisez un joueur.");
            return;
        }

        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            player.sendMessage(Plugin.getPrefix() + "§cJoueur introuvable.");
            return;
        }

        Optional<GamePlayer> optTarget = plugin.getGameManager().getPlayer(target);
        if (!optTarget.isPresent()) {
            player.sendMessage(Plugin.getPrefix() + "§cCe joueur n'est pas enregistré dans un jeu.");
            return;
        }

        GamePlayer gameTarget = optTarget.get();
        OpComparatorItem comparator = new OpComparatorItem();
        fr.neyuux.minigames.enums.GameState state = plugin.getGameManager().getCurrentState();
        boolean canTouchInventory = !gameTarget.isSpectator()
                && (state == fr.neyuux.minigames.enums.GameState.WAITING
                || state == fr.neyuux.minigames.enums.GameState.STARTING);

        if (action.equals("add")) {
            gameTarget.setOp(true);
            if (canTouchInventory) {
                target.getInventory().setItem(GameManager.CONFIG_ITEM_SLOT, comparator.build());
                target.updateInventory();
            }
            player.sendMessage(Plugin.getPrefix() + "§a" + target.getName() + " est désormais OP.");
        } else if (action.equals("remove")) {
            gameTarget.setOp(false);
            if (canTouchInventory) {
                int slot = CustomItemStack.getSlot(target.getInventory(), comparator);
                if (slot != -1) {
                    target.getInventory().setItem(slot, null);
                    target.updateInventory();
                }
            }
            player.sendMessage(Plugin.getPrefix() + "§c" + target.getName() + " n'est plus OP.");
        } else {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " op <add|remove|list> [joueur]");
        }
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return Arrays.asList("add", "remove", "list").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 3 && !args[1].equalsIgnoreCase("list")) {
            return this.tabCompleteSearchPlayer(args, 2);
        }
        return null;
    }
}