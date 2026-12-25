package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.elo.*;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

public class EloSubCommand extends MGSubCommand {

    public EloSubCommand(@NonNull Plugin plugin) {
        super(plugin, "elo", "Affiche ton Elo ou celui d'un joueur", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        String targetName = player.getName();
        String requestedGameId = null;

        if (args.length >= 2 && (args[1].equalsIgnoreCase("set") || args[1].equalsIgnoreCase("setmmr"))) {
            if (!MGCommand.OP_USE.test(player)) {
                player.sendMessage(Plugin.getPrefix() + MGCommand.NO_PERMS_MESSAGE);
                return;
            }
            if (args[1].equalsIgnoreCase("set")) {
                handleSetElo(player, label, args);
            } else {
                handleSetMmr(player, label, args);
            }
            return;
        }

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

        if (requestedGameId == null) {
            Games currentGame = plugin.getGameManager().getCurrentGame();
            if (currentGame != null && currentGame != Games.NONE) {
                requestedGameId = currentGame.name();
            }
        }

        final String finalTargetName = targetName;
        final String finalGameId = requestedGameId;
        EloManager eloManager = plugin.getEloManager();

        eloManager.fetchProfileByNameAsync(finalTargetName).thenAccept(optProfile -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;

                if (!optProfile.isPresent()) {
                    player.sendMessage(Plugin.getPrefix() + "§cAucun profil Elo trouvé pour §e" + finalTargetName + "§c.");
                    return;
                }

                PlayerEloProfile profile = optProfile.get();
                if (finalGameId != null) {
                    sendSingleGameElo(player, profile, finalGameId);
                } else {
                    sendOverviewElo(player, profile);
                }
            });
        });
    }

    private void sendOverviewElo(Player viewer, PlayerEloProfile profile) {
        EloManager eloManager = plugin.getEloManager();
        EloConfig config = eloManager.getConfig();
        EloRating global = profile.getRatings().get(EloConfig.GLOBAL_GAME_ID);
        if (global == null) {
            global = EloRating.createDefault(profile.getPlayerUuid(), EloConfig.GLOBAL_GAME_ID, config);
        }
        RankDisplay globalRank = eloManager.resolveRank(profile.getPlayerUuid(), EloConfig.GLOBAL_GAME_ID, global.getRankPoints());
        RankDisplay globalPeak = RankDisplay.resolve(global.getPeakPoints(), config, null);

        viewer.sendMessage("§8§m----------------------------------------");
        viewer.sendMessage("§6§lProfil Elo §8- §f" + profile.getLastName());
        viewer.sendMessage(" §8• §fGlobal §8: " + globalRank.formatFull());
        viewer.sendMessage(" §8• §fPic Global §8: " + globalPeak.formatFull());
        viewer.sendMessage(String.format(Locale.US,
                " §8• §fStats §8: §e%d §7parties §8| §a%d §7victoires (%.1f%%) §8| §6%d §7podiums",
                global.getGamesPlayed(), global.getWins(), global.getWinRate(), global.getPodiums()));

        List<Games> playedGames = Arrays.stream(Games.values())
                .filter(g -> g != Games.NONE)
                .filter(g -> {
                    EloRating r = profile.getRatings().get(g.name());
                    return r != null && r.getGamesPlayed() > 0;
                })
                .collect(Collectors.toList());

        if (!playedGames.isEmpty()) {
            viewer.sendMessage("");
            viewer.sendMessage(" §fPar mini-jeu :");
            for (Games game : playedGames) {
                EloRating r = profile.getRatings().get(game.name());
                if (r == null) continue;
                RankDisplay display = eloManager.resolveRank(profile.getPlayerUuid(), game.name(), r.getRankPoints());
                viewer.sendMessage(" §8• " + game.getPrefix() + " §8: " + display.formatFull()
                        + " §7(" + r.getWins() + "W / " + r.getGamesPlayed() + "G)");
            }
        } else {
            viewer.sendMessage("");
            viewer.sendMessage(" §7Aucune partie classée jouée pour le moment.");
        }
        viewer.sendMessage("§8§m----------------------------------------");
    }

    private void sendSingleGameElo(Player viewer, PlayerEloProfile profile, String gameId) {
        EloManager eloManager = plugin.getEloManager();
        EloConfig config = eloManager.getConfig();
        EloRating rating = profile.getOrCreateRating(gameId, config);
        RankDisplay current = eloManager.resolveRank(profile.getPlayerUuid(), gameId, rating.getRankPoints());
        RankDisplay peak = RankDisplay.resolve(rating.getPeakPoints(), config, null);

        Games game = parseConcreteGame(gameId);
        boolean showPodiums = (game == null) || game.isHasPodiums();

        viewer.sendMessage("§8§m----------------------------------------");
        viewer.sendMessage("§6§lElo " + formatGameTitle(gameId) + " §8- §f" + profile.getLastName());
        viewer.sendMessage(" §8• §fRang actuel §8: " + current.formatFull());
        viewer.sendMessage(" §8• §fPic d'Elo §8: " + peak.formatFull());
        String statsLine = String.format(Locale.US,
                " §8• §fParties §8: §e%d §8| §fVictoires §8: §a%d §7(%.1f%%)",
                rating.getGamesPlayed(), rating.getWins(), rating.getWinRate());
        if (showPodiums) {
            statsLine += String.format(Locale.US, " §8| §fPodiums §8: §6%d", rating.getPodiums());
        }
        viewer.sendMessage(statsLine);
        viewer.sendMessage("§8§m----------------------------------------");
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
        boolean isOp = MGCommand.OP_USE.test(player);

        if (args.length == 2) {
            Set<String> suggestions = new LinkedHashSet<>();
            if (isOp) {
                for (String opAction : Arrays.asList("set", "setmmr")) {
                    if (opAction.startsWith(args[1].toLowerCase())) {
                        suggestions.add(opAction);
                    }
                }
            }
            suggestions.addAll(this.tabCompleteSearchPlayer(args, 1));
            suggestions.addAll(getGameCompletions(args[1]));
            return new ArrayList<>(suggestions);
        }

        if (isOp && (args[1].equalsIgnoreCase("set") || args[1].equalsIgnoreCase("setmmr"))) {
            if (args.length == 3) {
                return this.tabCompleteSearchPlayer(args, 2);
            }
            if (args.length == 4) {
                return Arrays.stream(Games.values())
                        .filter(g -> g != Games.NONE)
                        .map(Enum::name)
                        .filter(s -> s.toLowerCase().startsWith(args[3].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (args.length == 5) {
                List<String> presets = args[1].equalsIgnoreCase("set")
                        ? Arrays.asList("0", "400", "1200", "2400", "2800", "2950")
                        : Arrays.asList("800", "1100", "1500", "2000", "2400");
                return presets.stream().filter(s -> s.startsWith(args[4])).collect(Collectors.toList());
            }
            if (args.length == 6 && args[1].equalsIgnoreCase("set")) {
                return Arrays.asList("true", "false").stream()
                        .filter(s -> s.startsWith(args[5].toLowerCase()))
                        .collect(Collectors.toList());
            }
            return null;
        }

        if (args.length == 3) {
            return getGameCompletions(args[2]);
        }
        return null;
    }


    private void handleSetElo(Player sender, String label, String[] args) {
        if (args.length < 5) {
            sender.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " elo set <joueur> <jeu> <points> [syncMmr:true|false]");
            return;
        }

        String targetName = args[2];
        Games game = parseConcreteGame(args[3]);
        if (game == null) {
            sender.sendMessage(Plugin.getPrefix() + "§cMini-jeu invalide (ex: DIAMANTS).");
            return;
        }

        int points;
        try {
            points = Integer.parseInt(args[4]);
            if (points < 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            sender.sendMessage(Plugin.getPrefix() + "§cNombre de points invalide (entier >= 0).");
            return;
        }

        boolean syncMmr = args.length >= 6 && Boolean.parseBoolean(args[5]);

        plugin.getEloManager().setPlayerEloAsync(targetName, game, points, syncMmr).thenAccept(optRating -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!sender.isOnline()) return;
                if (!optRating.isPresent()) {
                    sender.sendMessage(Plugin.getPrefix() + "§cImpossible de modifier l'Elo de §e" + targetName + " §c(joueur introuvable ou erreur BDD).");
                    return;
                }
                EloRating r = optRating.get();
                RankDisplay display = plugin.getEloManager().resolveRank(r.getPlayerUuid(), game.name(), r.getRankPoints());
                sender.sendMessage(Plugin.getPrefix() + "§aElo " + game.getPrefix() + " §ade §f" + targetName
                        + " §adéfini à " + display.formatFull()
                        + (syncMmr ? String.format(Locale.US, " §7(MMR synchronisé : §e%.1f§7)", r.getHiddenMmr()) : " §7(MMR inchangé)"));
            });
        });
    }

    private void handleSetMmr(Player sender, String label, String[] args) {
        if (args.length < 5) {
            sender.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " elo setmmr <joueur> <jeu> <mmr>");
            return;
        }

        String targetName = args[2];
        Games game = parseConcreteGame(args[3]);
        if (game == null) {
            sender.sendMessage(Plugin.getPrefix() + "§cMini-jeu invalide (ex: DIAMANTS).");
            return;
        }

        double mmr;
        try {
            mmr = Double.parseDouble(args[4]);
            if (!Double.isFinite(mmr)) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            sender.sendMessage(Plugin.getPrefix() + "§cValeur de MMR invalide.");
            return;
        }

        plugin.getEloManager().setPlayerMmrAsync(targetName, game, mmr).thenAccept(optRating -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!sender.isOnline()) return;
                if (!optRating.isPresent()) {
                    sender.sendMessage(Plugin.getPrefix() + "§cImpossible de modifier le MMR de §e" + targetName + " §c(joueur introuvable ou erreur BDD).");
                    return;
                }
                EloRating r = optRating.get();
                sender.sendMessage(String.format(Locale.US,
                        "%s§aMMR caché %s §ade §f%s §adéfini à §e%.1f§a.",
                        Plugin.getPrefix(), game.getPrefix(), targetName, r.getHiddenMmr()));
            });
        });
    }

    @Nullable
    private Games parseConcreteGame(String input) {
        for (Games g : Games.values()) {
            if (g != Games.NONE && g.name().equalsIgnoreCase(input)) {
                return g;
            }
        }
        return null;
    }
}