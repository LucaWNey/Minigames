package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.elo.EloCalculator;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.RankDisplay;
import lombok.NonNull;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class TestEloSubCommand extends MGSubCommand {

    public TestEloSubCommand(@NonNull Plugin plugin) {
        super(plugin, "testelo", "Simule un gain/perte d'Elo selon les paramètres", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (args.length < 5) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " testelo <jeu> <perf> <nbJoueurs> <diffMmr|auto> [elo] [mmr]");
            return;
        }

        Games game = null;
        for (Games g : Games.values()) {
            if (g != Games.NONE && g.name().equalsIgnoreCase(args[1])) {
                game = g;
                break;
            }
        }
        if (game == null) {
            player.sendMessage(Plugin.getPrefix() + "§cMini-jeu invalide.");
            return;
        }

        double perf;
        int playerCount;
        Double explicitDiff = null;
        Integer currentPoints = null;
        Double currentMmr = null;

        try {
            perf = Double.parseDouble(args[2]);
            if (!Double.isFinite(perf) || perf < -1.0 || perf > 1.0) {
                player.sendMessage(Plugin.getPrefix() + "§cLa perf doit être comprise entre -1.0 et 1.0.");
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(Plugin.getPrefix() + "§cValeur de perf invalide (ex: 0.5, -0.33).");
            return;
        }

        try {
            playerCount = Integer.parseInt(args[3]);
            if (playerCount < 2) {
                player.sendMessage(Plugin.getPrefix() + "§cLe nombre de joueurs doit être >= 2.");
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(Plugin.getPrefix() + "§cNombre de joueurs invalide.");
            return;
        }

        if (!args[4].equalsIgnoreCase("auto")) {
            try {
                explicitDiff = Double.parseDouble(args[4]);
                if (!Double.isFinite(explicitDiff)) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                player.sendMessage(Plugin.getPrefix() + "§cdiffMmr invalide (nombre positif/négatif ou 'auto').");
                return;
            }
        }

        if (args.length >= 6) {
            try {
                currentPoints = Integer.parseInt(args[5]);
                if (currentPoints < 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                player.sendMessage(Plugin.getPrefix() + "§cElo optionnel invalide (entier >= 0).");
                return;
            }
        }

        if (args.length >= 7) {
            try {
                currentMmr = Double.parseDouble(args[6]);
                if (!Double.isFinite(currentMmr)) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                player.sendMessage(Plugin.getPrefix() + "§cMMR optionnel invalide.");
                return;
            }
        }

        if (explicitDiff == null && (currentPoints == null || currentMmr == null)) {
            player.sendMessage(Plugin.getPrefix() + "§cAvec 'auto', tu dois indiquer [elo] et [mmr].");
            return;
        }

        EloCalculator calculator = plugin.getEloManager().getCalculator();
        EloConfig config = plugin.getEloManager().getConfig();
        EloCalculator.SimulationResult res = calculator.simulate(
                game.name(), perf, playerCount, explicitDiff, currentPoints, currentMmr
        );

        String unit = (currentPoints != null && currentPoints >= config.getProdigyThreshold()) ? "pts" : "LP";
        String deltaStr = res.getLpDelta() > 0 ? "§a+" + res.getLpDelta() + " " + unit
                : (res.getLpDelta() < 0 ? "§c" + res.getLpDelta() + " " + unit : "§7±0 " + unit);

        player.sendMessage("§8§m----------------------------------------");
        player.sendMessage(Plugin.getPrefix() + "§6§lSimulation Elo §8- " + game.getPrefix());
        player.sendMessage(String.format(Locale.US,
                " §8• §fPerf §8: §e%+.3f §8| §fJoueurs §8: §e%d §7(réf %d, x%.2f)",
                res.getPerf(), res.getPlayerCount(), res.getReferencePlayers(), res.getPlayerCountMultiplier()));
        player.sendMessage(String.format(Locale.US,
                " §8• §fDiff MMR §8: §e%+.1f §7(effectif : %+.1f)",
                res.getRawMmrDiff(), res.getClampedMmrDiff()));
        player.sendMessage(" §8• §fGain calculé §8: " + deltaStr);

        if (res.getPointsBefore() != null && res.getPointsAfter() != null) {
            RankDisplay before = RankDisplay.resolve(res.getPointsBefore(), config, null);
            RankDisplay after = RankDisplay.resolve(res.getPointsAfter(), config, null);
            player.sendMessage(" §8• §fRang §8: " + before.formatFull() + " §8» " + after.formatFull());
        }
        if (res.getMmrBefore() != null && res.getMmrAfter() != null) {
            player.sendMessage(String.format(Locale.US,
                    " §8• §fMMR caché §8: §e%.1f §8» §e%.1f §7(%+.1f)",
                    res.getMmrBefore(), res.getMmrAfter(), res.getMmrDelta()));
        }
        player.sendMessage("§8§m----------------------------------------");
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return Arrays.stream(Games.values())
                    .filter(g -> g != Games.NONE)
                    .map(Enum::name)
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 3) {
            return Arrays.asList("0.5", "0.33", "0.17", "-0.17", "-0.33", "-0.5").stream()
                    .filter(s -> s.startsWith(args[2]))
                    .collect(Collectors.toList());
        }
        if (args.length == 4) {
            return Arrays.asList("2", "4", "6", "7", "10").stream()
                    .filter(s -> s.startsWith(args[3]))
                    .collect(Collectors.toList());
        }
        if (args.length == 5) {
            return Arrays.asList("0", "200", "500", "-200", "-500", "auto").stream()
                    .filter(s -> s.startsWith(args[4].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 6) {
            return Arrays.asList("0", "1000", "2000", "2800", "3000").stream()
                    .filter(s -> s.startsWith(args[5]))
                    .collect(Collectors.toList());
        }
        if (args.length == 7) {
            return Arrays.asList("1100", "1500", "2000", "2200").stream()
                    .filter(s -> s.startsWith(args[6]))
                    .collect(Collectors.toList());
        }
        return null;
    }
}