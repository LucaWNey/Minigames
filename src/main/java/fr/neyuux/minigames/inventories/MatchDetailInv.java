package fr.neyuux.minigames.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.database.repositories.MatchRepository;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MatchDetailInv implements InventoryProvider {

    public static final int PAGE_SIZE = 28; // Lignes 1..4, colonnes 1..7

    private final MatchRepository.DetailedMatchHistoryRow match;
    private final List<MatchRepository.MatchPlayerDetailRow> players;
    private final UUID historyTargetUuid;
    private final String historyTargetName;
    @Nullable
    private final String historySelectedGameId;
    private final int historyPage;
    private final int page;

    private MatchDetailInv(
            MatchRepository.DetailedMatchHistoryRow match,
            List<MatchRepository.MatchPlayerDetailRow> players,
            UUID historyTargetUuid,
            String historyTargetName,
            @Nullable String historySelectedGameId,
            int historyPage,
            int page
    ) {
        this.match = match;
        this.players = players;
        this.historyTargetUuid = historyTargetUuid;
        this.historyTargetName = historyTargetName;
        this.historySelectedGameId = historySelectedGameId;
        this.historyPage = historyPage;
        this.page = page;
    }

    public static void openAsync(
            Player viewer,
            MatchRepository.DetailedMatchHistoryRow match,
            UUID historyTargetUuid,
            String historyTargetName,
            @Nullable String historySelectedGameId,
            int historyPage
    ) {
        Plugin plugin = Plugin.getInstance();
        plugin.getEloManager().fetchMatchPlayersAsync(match.getMatchId()).thenAccept(players -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!viewer.isOnline()) return;
                openLoaded(viewer, match, players, historyTargetUuid, historyTargetName, historySelectedGameId, historyPage, 0);
            });
        });
    }

    private static void openLoaded(
            Player viewer,
            MatchRepository.DetailedMatchHistoryRow match,
            List<MatchRepository.MatchPlayerDetailRow> players,
            UUID historyTargetUuid,
            String historyTargetName,
            @Nullable String historySelectedGameId,
            int historyPage,
            int page
    ) {
        int safePage = Math.max(0, page);
        String title = buildTitle(match.getGameId(), match.getMatchId());

        SmartInventory inv = SmartInventory.builder()
                .id("match_detail_" + match.getMatchId() + "_" + safePage)
                .provider(new MatchDetailInv(
                        match, players, historyTargetUuid, historyTargetName, historySelectedGameId, historyPage, safePage
                ))
                .size(6, 9)
                .title(title)
                .closeable(true)
                .build();

        inv.open(viewer);
    }

    private static String buildTitle(String gameId, long matchId) {
        String prefix = MatchHistoryInv.formatGamePrefix(gameId);
        String title = prefix + " §8- §fPartie #" + matchId;
        if (title.length() > 32) {
            title = prefix + " §8#" + matchId;
        }
        if (title.length() > 32) {
            title = title.substring(0, 32);
        }
        while (title.endsWith("§")) {
            title = title.substring(0, title.length() - 1);
        }
        return title;
    }

    @Override
    public void init(Player player, InventoryContents contents) {
        Games game = MatchHistoryInv.parseGame(this.match.getGameId());
        DyeColor borderColor = (game != null && game.getColor() != null) ? game.getColor() : DyeColor.ORANGE;
        InventoryUtils.fillCorners(contents, borderColor);

        // --- Item résumé de la partie en haut au centre ---
        contents.set(0, 4, ClickableItem.empty(buildMatchSummaryItem(game)));

        // --- Têtes des participants (lignes 1..4, cols 1..7) ---
        if (this.players.isEmpty()) {
            contents.set(2, 4, ClickableItem.empty(new CustomItemStack(Material.BARRIER, 1)
                    .setDisplayName("§cAucun joueur trouvé")
                    .setLore(" §8§l| §7Impossible de charger les participants.")
                    .build()));
        } else {
            int startIndex = this.page * PAGE_SIZE;
            int endIndex = Math.min(this.players.size(), startIndex + PAGE_SIZE);
            int index = startIndex;
            EloConfig cfg = this.match.isRanked() ? Plugin.getInstance().getEloManager().getConfig() : null;
            int totalPlayers = Math.max(this.match.getPlayerCount(), this.players.size());

            for (int row = 1; row <= 4 && index < endIndex; row++) {
                for (int col = 1; col <= 7 && index < endIndex; col++) {
                    MatchRepository.MatchPlayerDetailRow participant = this.players.get(index++);
                    contents.set(row, col, ClickableItem.empty(buildPlayerHeadItem(participant, totalPlayers, cfg)));
                }
            }
        }

        // --- Barre inférieure (pagination + retour à l'historique) ---
        if (this.page > 0) {
            contents.set(5, 2, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                    .setDisplayName("§e« Page précédente §7(" + this.page + ")")
                    .build(), ev -> {
                player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.0f);
                openLoaded(player, this.match, this.players, this.historyTargetUuid,
                        this.historyTargetName, this.historySelectedGameId, this.historyPage, this.page - 1);
            }));
        }

        contents.set(5, 4, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                .setDisplayName("§cRetour")
                .setLore(" §8» §7Retourner à l'historique")
                .build(), ev -> {
            player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.0f);
            MatchHistoryInv.openAsync(player, this.historyTargetUuid, this.historyTargetName,
                    this.historySelectedGameId, this.historyPage);
        }));

        if ((this.page + 1) * PAGE_SIZE < this.players.size()) {
            contents.set(5, 6, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                    .setDisplayName("§ePage suivante » §7(" + (this.page + 2) + ")")
                    .build(), ev -> {
                player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.0f);
                openLoaded(player, this.match, this.players, this.historyTargetUuid,
                        this.historyTargetName, this.historySelectedGameId, this.historyPage, this.page + 1);
            }));
        }
    }

    @Override
    public void update(Player player, InventoryContents contents) {
    }

    private ItemStack buildMatchSummaryItem(@Nullable Games game) {
        Material icon = (game != null && game.getIcon() != null) ? game.getIcon() : Material.PAPER;
        int totalPlayers = Math.max(this.match.getPlayerCount(), this.players.size());

        List<String> lore = new ArrayList<>();
        lore.add("§8§m------------------------");
        lore.add(" §8• §fDate §8: §7" + MatchHistoryInv.formatDate(this.match.getEndedAtMs()));
        lore.add(" §8• §fDurée §8: §e" + MatchHistoryInv.formatDuration(this.match.getDurationSeconds()));
        lore.add(" §8• §fJoueurs §8: §e" + totalPlayers);
        lore.add(" §8• §fMode §8: " + (this.match.isRanked() ? "§aClassé" : "§7Non classé"));

        List<String> metaLines = MatchHistoryInv.buildMatchMetadataLore(
                this.match.getGameId(), this.match.getMetadataJson(), true
        );
        if (!metaLines.isEmpty()) {
            lore.add("");
            lore.add("§b§lRésumé de la partie :");
            lore.addAll(metaLines);
        }

        lore.add("§8§m------------------------");

        return new CustomItemStack(icon, 1)
                .setDisplayName(MatchHistoryInv.formatGamePrefix(this.match.getGameId()) + " §8- §fPartie #" + this.match.getMatchId())
                .setLore(lore)
                .addGlowEffect()
                .addItemFlags(ItemFlag.HIDE_ATTRIBUTES)
                .build();
    }

    private ItemStack buildPlayerHeadItem(
            MatchRepository.MatchPlayerDetailRow participant,
            int totalPlayers,
            @Nullable EloConfig cfg
    ) {
        int amount = Math.max(1, Math.min(64, participant.getPlacement()));
        boolean isTarget = participant.getPlayerUuid().equals(this.historyTargetUuid);
        String nameColor = isTarget ? "§e§l" : "§f§l";

        Games game = MatchHistoryInv.parseGame(this.match.getGameId());
        boolean showTotalDenominator = (game == null) || game.isHasPodiums();
        String placeLine = " §8• §fClassement §8: " + MatchHistoryInv.formatPlaceTag(participant.getPlacement())
                + (showTotalDenominator ? " §7/ " + totalPlayers : "");

        List<String> lore = new ArrayList<>();
        lore.add("§8§m------------------------");
        lore.add(placeLine);

        if (participant.getTeamId() != null && !participant.getTeamId().isEmpty()) {
            lore.add(" §8• §fÉquipe §8: " + MatchHistoryInv.formatTeamId(this.match.getGameId(), participant.getTeamId()));
        }

        if (this.match.isRanked() && cfg != null) {
            lore.add(MatchHistoryInv.formatEloLine(participant.getPointsAfter(), participant.getPointsDelta(), cfg));
        }

        List<String> statLines = MatchHistoryInv.buildPlayerStatsLore(this.match.getGameId(), participant.getStatsJson());
        if (!statLines.isEmpty()) {
            lore.add("");
            lore.add("§b§lStatistiques :");
            lore.addAll(statLines);
        }

        lore.add("§8§m------------------------");

        // Ordre important : setSkullOwner avant setDisplayName/setLore, sans addGlowEffect sur une tête en 1.8.8
        return new CustomItemStack(Material.SKULL_ITEM, amount, (byte) 3)
                .setSkullOwner(participant.getPlayerName())
                .setDisplayName(MatchHistoryInv.formatPlaceTag(participant.getPlacement()) + " " + nameColor + participant.getPlayerName())
                .setLore(lore)
                .build();
    }
}
