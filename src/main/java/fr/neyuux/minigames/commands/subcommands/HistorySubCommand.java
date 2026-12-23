package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.PlayerEloProfile;
import fr.neyuux.minigames.inventories.MatchHistoryInv;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class HistorySubCommand extends MGSubCommand {

    public HistorySubCommand(@NonNull Plugin plugin) {
        super(plugin, "history", "Affiche l'historique des parties d'un joueur",
                MGCommand.OPEN_USE, "mh", "matchhistory");
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        String targetName = player.getName();
        String requestedGameId = null;

        if (args.length == 2) {
            String parsedGame = parseGameId(args[1]);
            if (parsedGame != null) {
                requestedGameId = parsedGame;
            } else {
                targetName = args[1];
            }
        } else if (args.length >= 3) {
            targetName = args[1];
            requestedGameId = parseGameId(args[2]);
            if (requestedGameId == null) {
                player.sendMessage(Plugin.getPrefix() + "§cMini-jeu inconnu. Utilise §eGLOBAL §cou un jeu valide.");
                return;
            }
        }

        if (!plugin.getEloManager().isDatabaseConnected()) {
            player.sendMessage(Plugin.getPrefix() + "§cLa base de données est actuellement indisponible.");
            return;
        }

        final String finalTargetName = targetName;
        final String finalGameId = EloConfig.GLOBAL_GAME_ID.equalsIgnoreCase(requestedGameId) ? null : requestedGameId;

        plugin.getEloManager().fetchProfileByNameAsync(finalTargetName).thenAccept(optProfile -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;

                if (!optProfile.isPresent()) {
                    player.sendMessage(Plugin.getPrefix() + "§cAucun joueur trouvé pour §e" + finalTargetName + "§c.");
                    return;
                }

                PlayerEloProfile profile = optProfile.get();
                MatchHistoryInv.openAsync(player, profile.getPlayerUuid(), profile.getLastName(), finalGameId, 0);
            });
        });
    }

    @Nullable
    private String parseGameId(String input) {
        if (input.equalsIgnoreCase(EloConfig.GLOBAL_GAME_ID)) {
            return EloConfig.GLOBAL_GAME_ID;
        }
        for (Games game : Games.values()) {
            if (game != Games.NONE && game.name().equalsIgnoreCase(input)) {
                return game.name();
            }
        }
        return null;
    }

    private List<String> getGameCompletions(String prefix) {
        List<String> options = new ArrayList<>();
        options.add(EloConfig.GLOBAL_GAME_ID);
        for (Games g : Games.values()) {
            if (g != Games.NONE) {
                options.add(g.name());
            }
        }
        return options.stream()
                .filter(s -> s.toLowerCase().startsWith(prefix.toLowerCase()))
                .collect(Collectors.toList());
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            Set<String> suggestions = new LinkedHashSet<>();
            suggestions.addAll(this.tabCompleteSearchPlayer(args, 1));
            suggestions.addAll(getGameCompletions(args[1]));
            return new ArrayList<>(suggestions);
        }
        if (args.length == 3) {
            return getGameCompletions(args[2]);
        }
        return null;
    }
}
