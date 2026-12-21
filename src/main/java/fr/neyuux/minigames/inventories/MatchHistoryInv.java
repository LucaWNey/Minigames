package fr.neyuux.minigames.inventories;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.database.repositories.MatchRepository;
import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.RankDisplay;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.text.SimpleDateFormat;
import java.util.*;

public class MatchHistoryInv implements InventoryProvider {

    public static final int PAGE_SIZE = 28; // Lignes 1..4, colonnes 1..7

    private final UUID targetUuid;
    private final String targetName;
    @Nullable
    private final String selectedGameId; // null = GLOBAL
    private final int page;
    private final List<MatchRepository.DetailedMatchHistoryRow> matches;
    private final boolean hasNextPage;

    private MatchHistoryInv(
            UUID targetUuid,
            String targetName,
            @Nullable String selectedGameId,
            int page,
            List<MatchRepository.DetailedMatchHistoryRow> matches,
            boolean hasNextPage
    ) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.selectedGameId = selectedGameId;
        this.page = page;
        this.matches = matches;
        this.hasNextPage = hasNextPage;
    }

    public static void openAsync(Player viewer, UUID targetUuid, String targetName, @Nullable String gameId, int page) {
        Plugin plugin = Plugin.getInstance();
        int safePage = Math.max(0, page);
        int offset = safePage * PAGE_SIZE;

        // On demande PAGE_SIZE + 1 résultats pour savoir s'il existe une page suivante
        plugin.getEloManager().fetchMatchHistoryAsync(targetUuid, gameId, PAGE_SIZE + 1, offset).thenAccept(rows -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!viewer.isOnline()) return;

                boolean next = rows.size() > PAGE_SIZE;
                List<MatchRepository.DetailedMatchHistoryRow> pageRows = next
                        ? new ArrayList<>(rows.subList(0, PAGE_SIZE))
                        : rows;

                String filterLabel = (gameId == null || EloConfig.GLOBAL_GAME_ID.equalsIgnoreCase(gameId))
                        ? "Global"
                        : formatShortGameName(gameId);

                String title = "§6§lHistorique §8- §f" + targetName;
                if (title.length() > 32) {
                    title = "§6§lHist. §8- §f" + targetName;
                }
                if (title.length() > 32) {
                    title = title.substring(0, 32);
                }

                SmartInventory inv = SmartInventory.builder()
                        .id("match_history_" + targetUuid + "_" + filterLabel + "_" + safePage)
                        .provider(new MatchHistoryInv(targetUuid, targetName, gameId, safePage, pageRows, next))
                        .size(6, 9)
                        .title(title)
                        .closeable(true)
                        .build();

                inv.open(viewer);
            });
        });
    }

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.ORANGE);

        // --- Barre de filtres en haut (ligne 0, entre les vitres : cols 2 à 6) ---
        boolean isGlobal = (this.selectedGameId == null || EloConfig.GLOBAL_GAME_ID.equalsIgnoreCase(this.selectedGameId));
        CustomItemStack globalItem = new CustomItemStack(Material.NETHER_STAR, 1)
                .setDisplayName(isGlobal ? "§e§l★ Global §a(Actif)" : "§e§lGlobal")
                .setLore(
                        " §8§l| §7Affiche les parties de tous",
                        " §8§l| §7les mini-jeux confondus.",
                        "",
                        isGlobal ? " §8» §aFiltre actif" : " §8» §eCliquer pour filtrer"
                );
        if (isGlobal) globalItem.addGlowEffect();

        contents.set(0, 2, ClickableItem.of(globalItem.build(), ev -> {
            if (!isGlobal) {
                player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.2f);
                openAsync(player, targetUuid, targetName, null, 0);
            }
        }));

        int filterCol = 3;
        for (Games game : Games.values()) {
            if (game == Games.NONE) continue;
            if (filterCol > 6) break;

            boolean active = game.name().equalsIgnoreCase(this.selectedGameId);
            CustomItemStack gameFilter = new CustomItemStack(game.getIcon(), 1)
                    .setDisplayName(game.getPrefix() + (active ? " §a(Actif)" : ""))
                    .setLore(
                            " §8§l| §7Affiche uniquement les parties",
                            " §8§l| §7de " + game.getPrefix() + "§7.",
                            "",
                            active ? " §8» §aFiltre actif" : " §8» §eCliquer pour filtrer"
                    );
            if (active) gameFilter.addGlowEffect();

            final String targetGameId = game.name();
            contents.set(0, filterCol, ClickableItem.of(gameFilter.build(), ev -> {
                if (!active) {
                    player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.2f);
                    openAsync(player, targetUuid, targetName, targetGameId, 0);
                }
            }));
            filterCol++;
        }

        // --- Contenu central (lignes 1..4, cols 1..7) ---
        if (this.matches.isEmpty()) {
            contents.set(2, 4, ClickableItem.empty(new CustomItemStack(Material.BARRIER, 1)
                    .setDisplayName("§cAucune partie trouvée")
                    .setLore(" §8§l| §7Aucune partie enregistrée pour ce filtre.")
                    .build()));
        } else {
            int index = 0;
            for (int row = 1; row <= 4 && index < this.matches.size(); row++) {
                for (int col = 1; col <= 7 && index < this.matches.size(); col++) {
                    MatchRepository.DetailedMatchHistoryRow match = this.matches.get(index++);
                    contents.set(row, col, ClickableItem.of(buildMatchItem(match), ev -> {
                        player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.2f);
                        MatchDetailInv.openAsync(player, match, this.targetUuid, this.targetName, this.selectedGameId, this.page);
                    }));
                }
            }
        }

        // --- Barre inférieure (pagination + profil) ---
        if (this.page > 0) {
            contents.set(5, 3, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                    .setDisplayName("§e« Page précédente §7(" + this.page + ")")
                    .build(), ev -> {
                player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.0f);
                openAsync(player, targetUuid, targetName, selectedGameId, page - 1);
            }));
        }

        String filterTitle = isGlobal ? "§eGlobal" : formatGamePrefix(this.selectedGameId);
        contents.set(5, 4, ClickableItem.empty(new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                .setSkullOwner(this.targetName)
                .setDisplayName("§6§l" + this.targetName)
                .setLore(
                        " §8§l| §fFiltre §8: " + filterTitle,
                        " §8§l| §fPage §8: §e" + (this.page + 1)
                )
                .build()));

        if (this.hasNextPage) {
            contents.set(5, 5, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                    .setDisplayName("§ePage suivante » §7(" + (this.page + 2) + ")")
                    .build(), ev -> {
                player.playSound(player.getLocation(), Sound.CLICK, 0.8f, 1.0f);
                openAsync(player, targetUuid, targetName, selectedGameId, page + 1);
            }));
        }
    }

    @Override
    public void update(Player player, InventoryContents contents) {
    }

    private org.bukkit.inventory.ItemStack buildMatchItem(MatchRepository.DetailedMatchHistoryRow match) {
        Games game = parseGame(match.getGameId());
        Material icon = (game != null && game.getIcon() != null) ? game.getIcon() : Material.PAPER;
        int amount = Math.max(1, Math.min(64, match.getPlacement()));

        List<String> lore = new ArrayList<>();
        String dateStr = formatDate(match.getEndedAtMs());

        // 1. Informations générales
        lore.add("§8§m------------------------");
        lore.add(" §8• §fDate §8: §7" + dateStr);
        lore.add(" §8• §fDurée §8: §e" + formatDuration(match.getDurationSeconds()));
        lore.add(" §8• §fJoueurs §8: §e" + match.getPlayerCount());
        lore.add(" §8• §fMode §8: " + (match.isRanked() ? "§aClassé" : "§7Non classé"));

        if (match.getTeamId() != null && !match.getTeamId().isEmpty()) {
            lore.add(" §8• §fÉquipe §8: §e" + match.getTeamId());
        }

        if (match.isRanked()) {
            EloConfig cfg = Plugin.getInstance().getEloManager().getConfig();
            lore.add(formatEloLine(match.getPointsAfter(), match.getPointsDelta(), cfg));
        }

        // 2. Podium (+ placement du joueur s'il est hors podium)
        lore.add("");
        lore.add("§6§lPodium :");
        if (match.getPodium().isEmpty()) {
            lore.add(" §8• §7Non disponible");
        } else {
            Map<Integer, List<String>> byPlace = new TreeMap<>();
            for (MatchRepository.PodiumEntry entry : match.getPodium()) {
                boolean isTarget = entry.getPlayerName().equalsIgnoreCase(this.targetName);
                String formattedName = isTarget ? "§e§l" + entry.getPlayerName() : "§f" + entry.getPlayerName();
                byPlace.computeIfAbsent(entry.getPlacement(), k -> new ArrayList<>()).add(formattedName);
            }
            for (Map.Entry<Integer, List<String>> entry : byPlace.entrySet()) {
                String placePrefix = formatPlaceTag(entry.getKey());
                String names = String.join("§7, ", entry.getValue());
                lore.add(" " + placePrefix + " " + names);
            }
        }

        if (match.getPlacement() > 3) {
            lore.add(" §8• §fPlacement de " + this.targetName + " §8: §e#" + match.getPlacement()
                    + " §7/ " + match.getPlayerCount());
        }

        // 3. Statistiques spécifiques au mini-jeu (JSON)
        List<String> specificLines = buildGameSpecificLore(match.getGameId(), match.getStatsJson(), match.getMetadataJson());
        if (!specificLines.isEmpty()) {
            lore.add("");
            lore.add("§b§lStatistiques :");
            lore.addAll(specificLines);
        }

        lore.add("§8§m------------------------");
        lore.add(" §8» §eCliquer pour voir les détails");

        CustomItemStack item = new CustomItemStack(icon, amount)
                .setDisplayName(formatGamePrefix(match.getGameId()) + " §8- " + formatPlaceTag(match.getPlacement())
                        + " §8(#" + match.getMatchId() + ")")
                .setLore(lore);

        if (match.getPlacement() == 1) {
            item.addGlowEffect();
        }
        return item.build();
    }

    private List<String> buildGameSpecificLore(String gameId, @Nullable String statsJson, @Nullable String metadataJson) {
        List<String> lines = new ArrayList<>();
        lines.addAll(buildPlayerStatsLore(gameId, statsJson));
        if (Games.DIAMANTS.name().equalsIgnoreCase(gameId)) {
            lines.addAll(buildMatchMetadataLore(gameId, metadataJson, false));
        }
        return lines;
    }

    static List<String> buildPlayerStatsLore(String gameId, @Nullable String statsJson) {
        List<String> lines = new ArrayList<>();
        JsonObject stats = parseJsonObject(statsJson);
        if (stats == null) {
            return lines;
        }

        if (Games.DIAMANTS.name().equalsIgnoreCase(gameId)) {
            if (stats.has("chest_diamonds")) {
                lines.add(" §8• §fDiamants en coffre §8: §b" + stats.get("chest_diamonds").getAsInt() + " ◆");
            }
            if (stats.has("treasures_claimed")) {
                lines.add(" §8• §fTrésors récupérés §8: §6" + stats.get("treasures_claimed").getAsInt());
            }
            if (stats.has("diamonds_lost_in_pocket")) {
                lines.add(" §8• §fDiamants perdus §8: §c" + stats.get("diamonds_lost_in_pocket").getAsInt() + " ◆");
            }
            if (stats.has("max_pocket_banked")) {
                lines.add(" §8• §fMeilleur retour §8: §a" + stats.get("max_pocket_banked").getAsInt() + " ◆");
            }
            if (stats.has("total_returns")) {
                String solo = stats.has("solo_returns") ? " §7(dont §e" + stats.get("solo_returns").getAsInt() + " §7solo)" : "";
                lines.add(" §8• §fRetours §8: §e" + stats.get("total_returns").getAsInt() + solo);
            }
            if (stats.has("trap_deaths")) {
                lines.add(" §8• §fMorts sur piège §8: §c" + stats.get("trap_deaths").getAsInt());
            }
            if (stats.has("rounds_survived")) {
                lines.add(" §8• §fManches survécues §8: §e" + stats.get("rounds_survived").getAsInt());
            }
            return lines;
        }

        // Affichage générique automatique pour les futurs mini-jeux
        for (Map.Entry<String, JsonElement> entry : stats.entrySet()) {
            lines.add(" §8• §f" + prettifyKey(entry.getKey()) + " §8: §e" + formatJsonValue(entry.getValue()));
        }
        return lines;
    }

    static List<String> buildMatchMetadataLore(String gameId, @Nullable String metadataJson, boolean detailView) {
        List<String> lines = new ArrayList<>();
        JsonObject meta = parseJsonObject(metadataJson);
        if (meta == null) {
            return lines;
        }

        if (Games.DIAMANTS.name().equalsIgnoreCase(gameId)) {
            if (meta.has("expeditions_played")) {
                int played = meta.get("expeditions_played").getAsInt();
                int configured = meta.has("expeditions_configured")
                        ? meta.get("expeditions_configured").getAsInt()
                        : played;
                // On masque le cas standard 5/5 affiché sur presque toutes les parties
                if (played != configured || configured != 5) {
                    String cfg = meta.has("expeditions_configured") ? "/" + configured : "";
                    lines.add(" §8• §fExpéditions §8: §e" + played + cfg);
                }
            }
            if (detailView && meta.has("total_rounds")) {
                lines.add(" §8• §fManches jouées §8: §e" + meta.get("total_rounds").getAsInt());
            }
            if (meta.has("treasures_claimed")) {
                String label = detailView ? "Trésors récupérés" : "Trésors (partie)";
                lines.add(" §8• §f" + label + " §8: §6" + meta.get("treasures_claimed").getAsInt());
            }
            if (detailView && meta.has("total_diamonds_lost")) {
                lines.add(" §8• §fDiamants perdus §8: §c" + meta.get("total_diamonds_lost").getAsInt() + " ◆");
            }
            if (meta.has("fatal_traps_triggered") && meta.get("fatal_traps_triggered").isJsonArray()) {
                JsonArray arr = meta.getAsJsonArray("fatal_traps_triggered");
                if (arr.size() > 0) {
                    List<String> traps = new ArrayList<>();
                    for (JsonElement el : arr) {
                        traps.add(el.getAsString());
                    }
                    lines.add(" §8• §fCalamités §8: §c" + String.join("§7, §c", traps));
                } else if (detailView) {
                    lines.add(" §8• §fCalamités §8: §7Aucune");
                }
            }
            return lines;
        }

        // Affichage générique automatique pour les futurs mini-jeux en vue détaillée
        if (detailView) {
            for (Map.Entry<String, JsonElement> entry : meta.entrySet()) {
                lines.add(" §8• §f" + prettifyKey(entry.getKey()) + " §8: §e" + formatJsonValue(entry.getValue()));
            }
        }
        return lines;
    }

    static String formatEloLine(int pointsAfter, int pointsDelta, EloConfig cfg) {
        RankDisplay after = RankDisplay.resolve(pointsAfter, cfg, null);
        String deltaStr = pointsDelta > 0 ? "§a+" + pointsDelta
                : (pointsDelta < 0 ? "§c" + pointsDelta : "§7±0");
        String unit = after.getTier().isHasDivisions() ? "LP" : "pts";
        return " §8• §fElo §8: " + after.formatShort() + " §8(" + deltaStr + " " + unit + "§8)";
    }

    @Nullable
    static JsonObject parseJsonObject(@Nullable String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JsonElement element = new JsonParser().parse(json);
            return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (Exception e) {
            return null;
        }
    }

    static String formatJsonValue(JsonElement el) {
        if (el.isJsonArray()) {
            List<String> vals = new ArrayList<>();
            for (JsonElement item : el.getAsJsonArray()) {
                vals.add(item.getAsString());
            }
            return String.join(", ", vals);
        }
        return el.isJsonPrimitive() ? el.getAsString() : el.toString();
    }

    static String prettifyKey(String key) {
        String spaced = key.replace('_', ' ');
        return spaced.isEmpty() ? key : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    @Nullable
    static Games parseGame(String gameId) {
        if (gameId == null) return null;
        try {
            return Games.valueOf(gameId.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String formatGamePrefix(String gameId) {
        Games g = parseGame(gameId);
        return (g != null && g != Games.NONE) ? g.getPrefix() : "§f" + gameId;
    }

    private static String formatShortGameName(String gameId) {
        Games g = parseGame(gameId);
        return (g != null) ? g.name() : gameId;
    }

    static String formatPlaceTag(int place) {
        switch (place) {
            case 1: return "§6§l#1";
            case 2: return "§7§l#2";
            case 3: return "§c§l#3";
            default: return "§e#" + place;
        }
    }

    static String formatDate(long epochMs) {
        return epochMs > 0 ? new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date(epochMs)) : "Inconnue";
    }

    static String formatDuration(int totalSeconds) {
        if (totalSeconds <= 0) return "0s";
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return minutes > 0 ? String.format(Locale.US, "%dm %02ds", minutes, seconds) : seconds + "s";
    }
}
