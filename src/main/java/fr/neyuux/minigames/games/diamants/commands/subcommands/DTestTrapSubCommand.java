package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.rooms.DRoomManager;
import fr.neyuux.minigames.games.diamants.traps.DTrapManager;
import lombok.NonNull;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class DTestTrapSubCommand extends DiamantsSubCommand {

    public DTestTrapSubCommand(@NonNull Plugin plugin) {
        super(plugin, "testtrap", "Teste un piège en mode safe/fatal (ou stop)", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (args.length < 2) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " testtrap <danger|stop> [safe|fatal]");
            return;
        }

        Diamants diamants = getDiamants();
        if (diamants == null) {
            player.sendMessage(Plugin.getPrefix() + "§cDiamants doit être chargé pour utiliser cette commande.");
            return;
        }

        if (args[1].equalsIgnoreCase("stop")) {
            diamants.getDebugTrapManager().cleanupCurrentTrap();
            if (diamants.getCurrentGame() != null) {
                diamants.getCurrentGame().getTrapManager().cleanupCurrentTrap();
            }
            player.sendMessage(Plugin.getPrefix() + "§aPiège de test nettoyé.");
            return;
        }

        DangerCard.DangerCardType type;
        try {
            type = DangerCard.DangerCardType.valueOf(args[1].toUpperCase());
        } catch (IllegalArgumentException e) {
            player.sendMessage(Plugin.getPrefix() + "§cDanger inconnu.");
            return;
        }

        boolean fatal = args.length >= 3 && args[2].equalsIgnoreCase("fatal");
        DiamantsGame game = diamants.getCurrentGame();

        DRoomManager roomManager = (game != null) ? game.getRoomManager() : new DRoomManager();
        DRoom room = roomManager.getRoomForCard(new DangerCard(type), fatal);
        Expedition expedition = (game != null) ? game.getCurrentExpedition() : null;

        if (room.getSpawn() != null) {
            player.teleport(room.getSpawn());
        }

        DPlayer victim = (game != null && game.getDPlayer(player) != null)
                ? game.getDPlayer(player)
                : new DPlayer(player);

        DTrapManager targetManager = (game != null) ? game.getTrapManager() : diamants.getDebugTrapManager();
        targetManager.trigger(type, expedition, room, new ArrayList<>(Collections.singletonList(victim)), fatal);
        player.sendMessage(Plugin.getPrefix() + "§eTest du piège §c" + type.name() + " §7(" + (fatal ? "§4FATAL" : "§aSAFE")
                + "§7) lancé ! §7Utilise §f/" + label + " testtrap stop §7pour nettoyer.");
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            List<String> options = Arrays.stream(DangerCard.DangerCardType.values())
                    .map(Enum::name)
                    .collect(Collectors.toList());
            options.add("stop");
            return options.stream()
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 3 && !args[1].equalsIgnoreCase("stop")) {
            return Arrays.asList("safe", "fatal").stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return null;
    }
}