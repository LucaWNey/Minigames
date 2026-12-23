package fr.neyuux.minigames.games.pvpkits.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class PKSetKitSubCommand extends MGSubCommand {

    public PKSetKitSubCommand(@NonNull Plugin plugin) {
        super(plugin, "setkit", "Assigne un kit à un joueur", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (!(plugin.getGameManager().getGameClass() instanceof PvPKits)) {
            player.sendMessage(Plugin.getPrefix() + "§cPvPKits n'est pas actif.");
            return;
        }
        if (args.length < 3) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " setkit <joueur> <kit>");
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        KitType kitType = KitType.fromName(args[2]);
        if (target == null || kitType == null) {
            player.sendMessage(Plugin.getPrefix() + "§cJoueur ou kit invalide.");
            return;
        }

        Optional<?> opt = plugin.getGameManager().getPlayer(target);
        if (!opt.isPresent() || !(opt.get() instanceof PKPlayer)) {
            player.sendMessage(Plugin.getPrefix() + "§cJoueur introuvable dans la partie.");
            return;
        }

        PKPlayer pkp = (PKPlayer) opt.get();
        pkp.setSelectedKit(kitType);
        pkp.refreshDisplayName();
        player.sendMessage(Plugin.getPrefix() + "§aKit de §f" + target.getName() + " §adéfini sur " + kitType.getDisplayName() + "§a.");
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return this.tabCompleteSearchPlayer(args, 1);
        }
        if (args.length == 3) {
            return Arrays.stream(KitType.values())
                    .map(Enum::name)
                    .filter(s -> s.toLowerCase().startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return null;
    }
}
