package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.LeaderboardEntry;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class TopSubCommand extends MGSubCommand {

    private static final int PAGE_SIZE = 10;

    public TopSubCommand(@NonNull Plugin plugin) {
        super(plugin, "top", "Affiche le classement Elo global ou par mini-jeu", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        Games currentGame = plugin.getGameManager().getCurrentGame();
        String gameId = (currentGame != null && currentGame != Games.NONE)
                ? currentGame.name()
                : EloConfig.GLOBAL_GAME_ID;
        int page = 1;

        if (args.length >= 2) {
            Integer maybePage = tryParsePositiveInt(args[1]);
            if (maybePage != null) {
                page = maybePage;
            } else {
                String parsedGame = parseGameId(args[1]);
                if (parsedGame == null) {
                    player.sendMessage(Plugin.getPrefix() + "§cMini-jeu inconnu. Usage : §e/" + label + " top [jeu] [page]");
                    return;
                }
                gameId = parsedGame;
            }
        }

        if (args.length >= 3) {
            Integer parsedPage = tryParsePositiveInt(args[2]);
            if (parsedPage == null) {
                player.sendMessage(Plugin.getPrefix() + "§cNuméro de page invalide.");
                return;
            }
            page = parsedPage;
        }

        if (!plugin.getEloManager().isDatabaseConnected()) {
            player.sendMessage(Plugin.getPrefix() + "§cLa base de données est actuellement indisponible.");
            return;
        }

        final String finalGameId = gameId;
        final int finalPage = page;
        long offset = ((long) finalPage - 1L) * PAGE_SIZE;

        plugin.getEloManager().fetchTopAsync(finalGameId, PAGE_SIZE, offset).thenAccept(entries -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;

                if (entries.isEmpty()) {
                    player.sendMessage("§7Aucun joueur classé pour "
                            + formatGameTitle(finalGameId) + " §7(page " + finalPage + ").");
                    return;
                }

                player.sendMessage("§8§m----------------------------------------");
                player.sendMessage("§6§lClassement " + formatGameTitle(finalGameId)
                        + " §7(Page " + finalPage + ")");
                player.sendMessage("");

                for (LeaderboardEntry entry : entries) {
                    String posPrefix = formatPosition(entry.getPosition());
                    player.sendMessage(String.format(Locale.US,
                            " %s §f%s §8» %s §8| §a%dW§7/%dG",
                            posPrefix,
                            entry.getLastName(),
                            entry.getRankDisplay().formatFull(),
                            entry.getWins(),
                            entry.getGamesPlayed()
                    ));
                }
                player.sendMessage("§8§m----------------------------------------");
            });
        });
    }

    private String formatPosition(int pos) {
        switch (pos) {
            case 1: return "§6§l#1";
            case 2: return "§7§l#2";
            case 3: return "§c§l#3";
            default: return "§8#" + pos;
        }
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

    @Nullable
    private Integer tryParsePositiveInt(String input) {
        try {
            int val = Integer.parseInt(input);
            return val >= 1 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String formatGameTitle(String gameId) {
        if (EloConfig.GLOBAL_GAME_ID.equals(gameId)) {
            return "§e§lGlobal";
        }
        try {
            return Games.valueOf(gameId).getPrefix();
        } catch (IllegalArgumentException e) {
            return "§f" + gameId;
        }
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            List<String> options = new ArrayList<>();
            options.add(EloConfig.GLOBAL_GAME_ID);
            for (Games g : Games.values()) {
                if (g != Games.NONE) {
                    options.add(g.name());
                }
            }
            return options.stream()
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 3) {
            return Arrays.asList("1", "2", "3").stream()
                    .filter(s -> s.startsWith(args[2]))
                    .collect(Collectors.toList());
        }
        return null;
    }
}