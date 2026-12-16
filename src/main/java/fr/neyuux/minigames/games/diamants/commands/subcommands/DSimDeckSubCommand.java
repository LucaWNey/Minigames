package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import io.github.pr0methean.betterrandom.prng.Pcg64Random;
import io.github.pr0methean.betterrandom.seed.DefaultSeedGenerator;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class DSimDeckSubCommand extends DiamantsSubCommand {

    private static final int DEFAULT_ITERATIONS = 100_000;
    private static final int MAX_ITERATIONS = 1_000_000;

    private final AtomicBoolean running = new AtomicBoolean(false);

    public DSimDeckSubCommand(@NonNull Plugin plugin) {
        super(plugin, "simdeck", "Simule des tirages du deck configuré (async)", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (!running.compareAndSet(false, true)) {
            player.sendMessage(Plugin.getPrefix() + "§cUne simulation du deck est déjà en cours.");
            return;
        }

        int iterations = DEFAULT_ITERATIONS;
        if (args.length >= 2) {
            try {
                iterations = Integer.parseInt(args[1]);
                if (iterations < 100 || iterations > MAX_ITERATIONS) {
                    running.set(false);
                    player.sendMessage(Plugin.getPrefix() + "§cLe nombre d'itérations doit être entre 100 et " + MAX_ITERATIONS + ".");
                    return;
                }
            } catch (NumberFormatException e) {
                running.set(false);
                player.sendMessage(Plugin.getPrefix() + "§cNombre d'itérations invalide.");
                return;
            }
        }

        // Snapshot du deck sur le thread principal (thread-safe)
        List<Card> deckSnapshot = new ArrayList<>(Diamants.CONFIG.getDefaultDeck());
        if (deckSnapshot.isEmpty()) {
            running.set(false);
            player.sendMessage(Plugin.getPrefix() + "§cLe deck configuré est vide !");
            return;
        }

        final int totalIterations = iterations;
        sendToConfigurators(Plugin.getPrefix() + "§eSimulation du deck lancée (§f" + totalIterations + " §etirages sur §f" + deckSnapshot.size() + " §ecartes)...");

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            long startTime = System.currentTimeMillis();
            try {
                Pcg64Random random = new Pcg64Random(DefaultSeedGenerator.DEFAULT_SEED_GENERATOR);

                Map<Card.CardType, Integer> firstCardCounts = new EnumMap<>(Card.CardType.class);
                Map<DangerCard.DangerCardType, Integer> dangerCounts = new EnumMap<>(DangerCard.DangerCardType.class);

                long totalRounds = 0;
                int minRounds = Integer.MAX_VALUE;
                int maxRounds = 0;

                long totalDiamonds = 0;
                int minDiamonds = Integer.MAX_VALUE;
                int maxDiamonds = 0;
                int zeroDiamondRuns = 0;
                int noDoubleDangerRuns = 0;

                List<Card> workingDeck = new ArrayList<>(deckSnapshot);

                for (int i = 0; i < totalIterations; i++) {
                    Collections.shuffle(workingDeck, random);

                    // Statistiques sur la 1re carte
                    Card first = workingDeck.get(0);
                    firstCardCounts.merge(first.getType(), 1, Integer::sum);
                    if (first instanceof DangerCard) {
                        dangerCounts.merge(((DangerCard) first).getCardType(), 1, Integer::sum);
                    }

                    // Simulation jusqu'au 1er double danger
                    Set<DangerCard.DangerCardType> seenDangers = EnumSet.noneOf(DangerCard.DangerCardType.class);
                    int rounds = 0;
                    int diamonds = 0;
                    boolean hitDoubleDanger = false;

                    for (Card card : workingDeck) {
                        rounds++;
                        if (card instanceof DiamondsCard) {
                            diamonds += ((DiamondsCard) card).getDiamonds();
                        } else if (card instanceof DangerCard) {
                            if (!seenDangers.add(((DangerCard) card).getCardType())) {
                                hitDoubleDanger = true;
                                break;
                            }
                        }
                    }

                    if (!hitDoubleDanger) noDoubleDangerRuns++;

                    totalRounds += rounds;
                    if (rounds < minRounds) minRounds = rounds;
                    if (rounds > maxRounds) maxRounds = rounds;

                    totalDiamonds += diamonds;
                    if (diamonds < minDiamonds) minDiamonds = diamonds;
                    if (diamonds > maxDiamonds) maxDiamonds = diamonds;
                    if (diamonds == 0) zeroDiamondRuns++;
                }

                long elapsedMs = System.currentTimeMillis() - startTime;
                List<String> report = buildReport(
                        deckSnapshot.size(), totalIterations, elapsedMs,
                        firstCardCounts, dangerCounts,
                        (double) totalRounds / totalIterations, minRounds, maxRounds,
                        (double) totalDiamonds / totalIterations, minDiamonds, maxDiamonds,
                        zeroDiamondRuns, noDoubleDangerRuns
                );

                // Retour sur le thread principal pour l'envoi des messages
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
            int deckSize, int iterations, long elapsedMs,
            Map<Card.CardType, Integer> firstCardCounts,
            Map<DangerCard.DangerCardType, Integer> dangerCounts,
            double avgRounds, int minRounds, int maxRounds,
            double avgDiamonds, int minDiamonds, int maxDiamonds,
            int zeroDiamondRuns, int noDoubleDangerRuns
    ) {
        List<String> lines = new ArrayList<>();
        lines.add("§8§m----------------------------------------");
        lines.add(Plugin.getPrefix() + "§6§lSimulation du Deck §7(" + deckSize + " cartes | " + iterations + " tirages | " + elapsedMs + "ms)");

        lines.add(" §f1re carte tirée :");
        for (Card.CardType type : Card.CardType.values()) {
            int count = firstCardCounts.getOrDefault(type, 0);
            double pct = (count * 100.0) / iterations;
            lines.add(String.format(Locale.US, " §8• §e%-8s §7: §f%.2f%%", type.name(), pct));
        }

        if (!dangerCounts.isEmpty()) {
            String dangerDetail = dangerCounts.entrySet().stream()
                    .map(e -> String.format(Locale.US, "§c%s §7(%.2f%%)", e.getKey().name(), (e.getValue() * 100.0) / iterations))
                    .collect(Collectors.joining("§8, "));
            lines.add(" §fDangers (1re carte) : " + dangerDetail);
        }

        lines.add(" §fAvant le 1er double danger :");
        lines.add(String.format(Locale.US, " §8• §fManches : §e%.2f §7(min %d, max %d)", avgRounds, minRounds, maxRounds));
        lines.add(String.format(Locale.US, " §8• §fDiamants : §b%.2f ◆ §7(min %d, max %d, 0◆ : %.1f%%)",
                avgDiamonds, minDiamonds, maxDiamonds, (zeroDiamondRuns * 100.0) / iterations));

        if (noDoubleDangerRuns > 0) {
            lines.add(String.format(Locale.US, " §8• §aSans double danger : %.2f%%", (noDoubleDangerRuns * 100.0) / iterations));
        }
        lines.add("§8§m----------------------------------------");
        return lines;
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
        return null;
    }
}