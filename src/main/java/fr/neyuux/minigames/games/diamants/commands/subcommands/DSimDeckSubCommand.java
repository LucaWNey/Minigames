package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsDeckConfigSnapshot;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsDeckSimulator;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsSimulationResult;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsSimulationStorage;
import io.github.pr0methean.betterrandom.prng.Pcg64Random;
import io.github.pr0methean.betterrandom.seed.SecureRandomSeedGenerator;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class DSimDeckSubCommand extends DiamantsSubCommand {

    private static final int DEFAULT_ITERATIONS = 100_000;
    private static final int MIN_ITERATIONS = 100;
    private static final int MAX_ITERATIONS = 1_000_000;
    private static final int DEFAULT_PLAYERS = 5;
    private static final int MIN_PLAYERS = 1;
    private static final int MAX_PLAYERS = 32;

    private final AtomicBoolean running = new AtomicBoolean(false);

    public DSimDeckSubCommand(@NonNull Plugin plugin) {
        super(plugin, "simdeck", "Simule des parties complètes du deck configuré (async)", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        Diamants diamants = this.getDiamants();
        if (diamants == null) {
            player.sendMessage(Plugin.getPrefix() + "§cLe mini-jeu Diamants n'est pas actif.");
            return;
        }

        if (!running.compareAndSet(false, true)) {
            player.sendMessage(Plugin.getPrefix() + "§cUne simulation du deck est déjà en cours.");
            return;
        }

        int iterations = DEFAULT_ITERATIONS;
        int playerCount = DEFAULT_PLAYERS;
        boolean writeLast = false;

        try {
            if (args.length == 2 && isBooleanLiteral(args[1])) {
                writeLast = Boolean.parseBoolean(args[1]);
            } else {
                if (args.length >= 2) {
                    iterations = Integer.parseInt(args[1]);
                    if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
                        running.set(false);
                        player.sendMessage(Plugin.getPrefix() + "§cLe nombre d'itérations doit être entre " + MIN_ITERATIONS + " et " + MAX_ITERATIONS + ".");
                        return;
                    }
                }
                if (args.length == 3 && isBooleanLiteral(args[2])) {
                    writeLast = Boolean.parseBoolean(args[2]);
                } else {
                    if (args.length >= 3) {
                        playerCount = Integer.parseInt(args[2]);
                        if (playerCount < MIN_PLAYERS || playerCount > MAX_PLAYERS) {
                            running.set(false);
                            player.sendMessage(Plugin.getPrefix() + "§cLe nombre de joueurs doit être entre " + MIN_PLAYERS + " et " + MAX_PLAYERS + ".");
                            return;
                        }
                    }
                    if (args.length >= 4) {
                        if (!isBooleanLiteral(args[3])) {
                            running.set(false);
                            player.sendMessage(Plugin.getPrefix() + "§cL'argument write doit être §etrue §cou §efalse§c.");
                            return;
                        }
                        writeLast = Boolean.parseBoolean(args[3]);
                    }
                }
            }
        } catch (NumberFormatException e) {
            running.set(false);
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " simdeck [itérations] [joueurs] [write]");
            return;
        }

        // Snapshot immuable de la configuration sur le thread principal (thread-safe)
        DiamantsDeckConfigSnapshot snapshot = DiamantsDeckConfigSnapshot.fromConfiguration(Diamants.CONFIG, playerCount);
        if (snapshot.getDeckSize() == 0) {
            running.set(false);
            player.sendMessage(Plugin.getPrefix() + "§cLe deck configuré est vide !");
            return;
        }

        final int totalIterations = iterations;
        final boolean shouldWriteLast = writeLast;
        final DiamantsSimulationStorage storage = diamants.getDiamantsSimulationStorage();
        sendToConfigurators(Plugin.getPrefix() + "§eSimulation lancée (§f" + totalIterations + " §eparties | §f"
                + snapshot.getPlayerCount() + " §ejoueurs | §f" + snapshot.getExpeditions() + " §eexp. | §f"
                + snapshot.getDeckSize() + " §ecartes)...");

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                Pcg64Random random = new Pcg64Random(SecureRandomSeedGenerator.DEFAULT_INSTANCE);
                DiamantsSimulationResult result = DiamantsDeckSimulator.simulate(snapshot, totalIterations, random);

                boolean cacheSaved = storage != null && storage.saveToCache(result);
                boolean lastSaved = shouldWriteLast && storage != null && storage.saveLastSimulation(result);

                List<String> report = buildReport(result, cacheSaved, shouldWriteLast, lastSaved);

                if (!plugin.isEnabled()) return;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    for (String line : report) {
                        sendToConfigurators(line);
                    }
                });
            } finally {
                running.set(false);
            }
        });
    }

    private List<String> buildReport(
            DiamantsSimulationResult result,
            boolean cacheSaved,
            boolean writeRequested,
            boolean lastSaved
    ) {
        DiamantsDeckConfigSnapshot cfg = result.getConfig();
        List<String> lines = new ArrayList<>();
        lines.add("§8§m----------------------------------------");
        lines.add(Plugin.getPrefix() + "§6§lSimulation Diamants §7(" + result.getIterations()
                + " parties | " + cfg.getPlayerCount() + "J | " + cfg.getExpeditions() + " exp. | "
                + result.getElapsedMs() + "ms)");

        lines.add(String.format(Locale.US,
                " §8• §fAttendu (coffre/J) §8: §b%.2f ◆ §7(σ = %.2f | SE = ±%.4f)",
                result.getExpectedMean(), result.getExpectedStd(), result.getStandardError()));

        lines.add(String.format(Locale.US,
                " §8• §fDistribution §8: §7P25 §f%.0f §8| §eMédiane %.0f §8| §7P75 §f%.0f §8| §aP90 %.0f",
                result.getP25(), result.getMedian(), result.getP75(), result.getP90()));

        lines.add(String.format(Locale.US,
                " §8• §fScore moyen gagnant §8: §6%.2f ◆",
                result.getWinnerMean()));

        lines.add(String.format(Locale.US,
                " §8• §fDiamants/partie §8: §b%.2f §7révélés §8| §a%.2f §7sécurisés §8| §cPerte %.1f%%",
                result.getAvgRevealedPerGame(), result.getAvgSecuredPerGame(), result.getLossRate() * 100.0));

        lines.add(String.format(Locale.US,
                " §8• §fDurée moy. d'exp. §8: §e%.2f §7manches §8(calamité : %.1f%% des exp.)",
                result.getAvgExpeditionRounds(), result.getFatalExpeditionRate() * 100.0));

        lines.add(String.format(Locale.US,
                " §8• §fManche moy. de mort §8: §c%.2f §7(sans sorties : §f%.2f§7)",
                result.getAvgDeathRound(), result.getAvgTheoreticalDoubleDangerRound()));

        double[] byExp = result.getAvgDeathRoundByExpedition();
        if (byExp.length > 0) {
            StringBuilder expLine = new StringBuilder(" §8• §fMort par exp. §8: ");
            for (int i = 0; i < byExp.length; i++) {
                if (i > 0) expLine.append(" §8| ");
                expLine.append("§7E").append(i + 1).append(": §f")
                        .append(byExp[i] > 0.0 ? String.format(Locale.US, "%.2f", byExp[i]) : "-");
            }
            lines.add(expLine.toString());
        }

        StringBuilder persistLine = new StringBuilder(" §8• §fClé §8: §7" + cfg.getConfigKey());
        persistLine.append(cacheSaved ? " §8| §aCache OK" : " §8| §cCache ERR");
        if (writeRequested) {
            persistLine.append(lastSaved ? " §8| §a" + DiamantsSimulationStorage.LAST_SIM_FILE_NAME + " écrit"
                    : " §8| §cÉcriture YAML ERR");
        }
        lines.add(persistLine.toString());
        lines.add("§8§m----------------------------------------");
        return lines;
    }

    private static boolean isBooleanLiteral(String arg) {
        return "true".equalsIgnoreCase(arg) || "false".equalsIgnoreCase(arg);
    }

    private void sendToConfigurators(String message) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (MGCommand.OP_USE.test(p)) {
                p.sendMessage(message);
            }
        }
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return Arrays.asList("10000", "100000", "500000").stream()
                    .filter(s -> s.startsWith(args[1]))
                    .collect(Collectors.toList());
        }
        if (args.length == 3) {
            return Arrays.asList("2", "3", "4", "5", "6", "8", "10").stream()
                    .filter(s -> s.startsWith(args[2]))
                    .collect(Collectors.toList());
        }
        if (args.length == 4) {
            return Arrays.asList("true", "false").stream()
                    .filter(s -> s.startsWith(args[3].toLowerCase(Locale.ROOT)))
                    .collect(Collectors.toList());
        }
        return null;
    }
}