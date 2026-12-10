package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.rooms.DRoomManager;
import lombok.NonNull;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class DTpSubCommand extends DiamantsSubCommand {

    public DTpSubCommand(@NonNull Plugin plugin) {
        super(plugin, "tp", "Téléporte dans une salle de Diamants", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (args.length < 2) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " tp <salle>");
            return;
        }

        Map<String, Location> rooms = getRoomManager().getTeleportLocations();
        Location target = rooms.get(args[1].toLowerCase());
        if (target == null) {
            player.sendMessage(Plugin.getPrefix() + "§cSalle introuvable.");
            return;
        }

        player.teleport(target);
        player.sendMessage(Plugin.getPrefix() + "§aTéléporté dans la salle §e" + args[1].toLowerCase() + "§a.");
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return getRoomManager().getTeleportLocations().keySet().stream()
                    .filter(name -> name.startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return null;
    }

    private DRoomManager getRoomManager() {
        Diamants diamants = getDiamants();
        if (diamants != null && diamants.getCurrentGame() != null) {
            return diamants.getCurrentGame().getRoomManager();
        }
        return new DRoomManager();
    }
}