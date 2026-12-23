package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.enums.GameState;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class SpecSubCommand extends MGSubCommand {

    public SpecSubCommand(@NonNull Plugin plugin) {
        super(plugin, "spec", "Gère le mode spectateur (join/leave/list)", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (args.length < 2) {
            sendUsage(player, label);
            return;
        }

        String action = args[1].toLowerCase();

        switch (action) {
            case "list":
                String specs = plugin.getGameManager().getSpectators().stream()
                        .map(GamePlayer::getName)
                        .collect(Collectors.joining("§7, §f"));
                player.sendMessage(Plugin.getPrefix() + "§7Spectateurs : §f" + (specs.isEmpty() ? "Aucun" : specs));
                break;

            case "join":
                GameState joinState = plugin.getGameManager().getCurrentState();
                if (joinState != GameState.WAITING && joinState != GameState.STARTING) {
                    player.sendMessage(Plugin.getPrefix() + "§cImpossible de passer spectateur en cours de partie.");
                    return;
                }
                Optional<GamePlayer> optJoin = plugin.getGameManager().getPlayer(player);
                if (!optJoin.isPresent()) {
                    player.sendMessage(Plugin.getPrefix() + "§cVous n'êtes dans aucune partie.");
                    return;
                }
                GamePlayer gpJoin = optJoin.get();
                if (gpJoin.isSpectator()) {
                    player.sendMessage(Plugin.getPrefix() + "§cVous êtes déjà spectateur.");
                    return;
                }
                gpJoin.setSpectator(true);
                plugin.getGameManager().processSpectator(gpJoin);
                player.sendMessage(Plugin.getPrefix() + "§eVous êtes désormais spectateur.");
                break;

            case "leave":
                GameState state = plugin.getGameManager().getCurrentState();
                if (state != GameState.WAITING && state != GameState.STARTING) {
                    player.sendMessage(Plugin.getPrefix() + "§cImpossible de quitter le mode spectateur en cours de partie.");
                    return;
                }
                Optional<GamePlayer> optLeave = plugin.getGameManager().getPlayer(player);
                if (!optLeave.isPresent()) {
                    player.sendMessage(Plugin.getPrefix() + "§cVous n'êtes dans aucune partie.");
                    return;
                }
                GamePlayer gpLeave = optLeave.get();
                if (!gpLeave.isSpectator()) {
                    player.sendMessage(Plugin.getPrefix() + "§cVous n'êtes pas spectateur.");
                    return;
                }
                gpLeave.setSpectator(false);
                plugin.getGameManager().processPlayer(gpLeave);
                player.sendMessage(Plugin.getPrefix() + "§aVous n'êtes plus spectateur.");
                break;

            case "add":
            case "remove":
                if (!MGCommand.OP_USE.test(player)) {
                    player.sendMessage(Plugin.getPrefix() + MGCommand.NO_PERMS_MESSAGE);
                    return;
                }
                if (args.length < 3) {
                    player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " spec " + action + " <joueur>");
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    player.sendMessage(Plugin.getPrefix() + "§cJoueur introuvable.");
                    return;
                }
                Optional<GamePlayer> optTarget = plugin.getGameManager().getPlayer(target);
                if (!optTarget.isPresent()) {
                    player.sendMessage(Plugin.getPrefix() + "§cCe joueur n'est pas dans une partie.");
                    return;
                }
                GamePlayer gameTarget = optTarget.get();
                GameState targetState = plugin.getGameManager().getCurrentState();
                if (targetState != GameState.WAITING && targetState != GameState.STARTING) {
                    player.sendMessage(Plugin.getPrefix() + "§cImpossible de modifier le statut spectateur en cours de partie.");
                    return;
                }
                if (action.equals("add")) {
                    gameTarget.setSpectator(true);
                    plugin.getGameManager().processSpectator(gameTarget);
                    player.sendMessage(Plugin.getPrefix() + "§e" + target.getName() + " est désormais spectateur.");
                } else {
                    gameTarget.setSpectator(false);
                    plugin.getGameManager().processPlayer(gameTarget);
                    player.sendMessage(Plugin.getPrefix() + "§a" + target.getName() + " est désormais joueur.");
                }
                break;

            default:
                sendUsage(player, label);
                break;
        }
    }

    private void sendUsage(Player player, String label) {
        if (MGCommand.OP_USE.test(player)) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " spec <join|leave|list|add|remove> [joueur]");
        } else {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " spec <join|leave|list>");
        }
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        boolean isOp = MGCommand.OP_USE.test(player);

        if (args.length == 2) {
            List<String> actions = new ArrayList<>(Arrays.asList("join", "leave", "list"));
            if (isOp) {
                actions.add("add");
                actions.add("remove");
            }
            return actions.stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 3 && isOp) {
            if (args[1].equalsIgnoreCase("add")) {
                return plugin.getGameManager().getPlayingPlayers().stream()
                        .map(GamePlayer::getName)
                        .filter(name -> name.toLowerCase().startsWith(args[2].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (args[1].equalsIgnoreCase("remove")) {
                return plugin.getGameManager().getSpectators().stream()
                        .map(GamePlayer::getName)
                        .filter(name -> name.toLowerCase().startsWith(args[2].toLowerCase()))
                        .collect(Collectors.toList());
            }
        }

        return null;
    }
}