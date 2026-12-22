package fr.neyuux.minigames.games.diamants.rooms;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class DChestManager {

    private static final int[] CORNER_SLOTS = {0, 1, 7, 8, 9, 17, 18, 19, 25, 26};
    private static final int[] EXTENDED_PLAYER_SLOTS = {10, 11, 12, 13, 14, 15, 16, 2, 3, 4, 5, 6, 20, 21, 23, 24};


    private Inventory currentInventory;
    private final Map<Integer, UUID> slotOwners = new HashMap<>();
    private final Map<UUID, Integer> pendingDiamonds = new HashMap<>();

    public void setupDiamondsChest(List<DPlayer> activePlayers, int sharePerPlayer, int remainder) {
        clear();

        this.currentInventory = Bukkit.createInventory(null, 27, "§b§lCoffre aux Diamants");
        fillCorners(this.currentInventory, (short) 3); // Vitres bleu clair

        if (sharePerPlayer > 0) {
            boolean compact = activePlayers.size() <= 7;
            int startSlot = compact ? 10 + (7 - activePlayers.size()) / 2 : 0;

            for (int i = 0; i < activePlayers.size(); i++) {
                DPlayer dp = activePlayers.get(i);
                this.pendingDiamonds.put(dp.getPlayerUuid(), sharePerPlayer);

                int slot;
                if (compact) {
                    slot = startSlot + i;
                } else {
                    if (i >= EXTENDED_PLAYER_SLOTS.length) continue;
                    slot = EXTENDED_PLAYER_SLOTS[i];
                }

                String color = dp.getTeamColor() != null ? dp.getTeamColor() : "§f";
                ItemStack diamondStack = new CustomItemStack(Material.DIAMOND, Math.min(64, sharePerPlayer))
                        .setDisplayName(color + "§lPart de " + dp.getName())
                        .setLore(
                                " §8§l| §fMontant : §b" + sharePerPlayer + " diamant" + (sharePerPlayer > 1 ? "s" : ""),
                                "",
                                " §8» §aCliquer pour récupérer"
                        )
                        .build();

                this.currentInventory.setItem(slot, diamondStack);
                this.slotOwners.put(slot, dp.getPlayerUuid());
            }
        }

        if (remainder > 0) {
            ItemStack leftoverStack = new CustomItemStack(Material.DIAMOND, Math.min(64, remainder))
                    .setDisplayName("§7§lDiamants en trop §8(Chemin)")
                    .setLore(
                            " §8§l| §fMontant : §b" + remainder + " diamant" + (remainder > 1 ? "s" : ""),
                            " §8§l| §7Impossible à partager équitablement.",
                            "",
                            " §8» §eRécupérables en rentrant au campement"
                    )
                    .build();

            this.currentInventory.setItem(22, leftoverStack);
        }
    }

    public void setupTreasureChest() {
        clear();

        this.currentInventory = Bukkit.createInventory(null, 27, "§6§lCoffre au Trésor");
        fillCorners(this.currentInventory, (short) 4); // Vitres jaunes

        ItemStack relic = new CustomItemStack(Material.GOLD_INGOT, 1)
                .setDisplayName("§6§lRelique")
                .setLore(
                        " §8§l| §7Un trésor unique repose ici.",
                        "",
                        " §8» §eRécupérable uniquement en rentrant seul !"
                )
                .addGlowEffect()
                .build();

        this.currentInventory.setItem(13, relic);
    }

    public void openChest(Player player) {
        if (this.currentInventory == null) return;
        player.playSound(player.getLocation(), Sound.CHEST_OPEN, 0.8f, 1.0f);
        player.openInventory(this.currentInventory);
    }

    public boolean isManagedInventory(Inventory inv) {
        return this.currentInventory != null && this.currentInventory.equals(inv);
    }

    public boolean hasActiveChest() {
        return this.currentInventory != null;
    }

    public boolean hasPendingDiamonds() {
        return !this.pendingDiamonds.isEmpty();
    }

    public int getPendingDiamonds(UUID playerUuid) {
        return this.pendingDiamonds.getOrDefault(playerUuid, 0);
    }

    public void handleClick(InventoryClickEvent event, DPlayer dPlayer) {
        if (!isManagedInventory(event.getInventory())) return;
        event.setCancelled(true);

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= this.currentInventory.getSize()) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR || clicked.getType() == Material.STAINED_GLASS_PANE) return;

        Player player = dPlayer.getPlayer();
        if (player == null) return;

        UUID owner = this.slotOwners.get(rawSlot);
        if (owner == null) {
            player.playSound(player.getLocation(), Sound.VILLAGER_NO, 0.8f, 1.0f);
            player.sendMessage(Plugin.getPrefix() + "§cCe butin reste sur le chemin pour ceux qui rentrent !");
            return;
        }

        if (!owner.equals(dPlayer.getPlayerUuid())) {
            player.playSound(player.getLocation(), Sound.VILLAGER_NO, 0.8f, 1.0f);
            player.sendMessage(Plugin.getPrefix() + "§cCes diamants ne te sont pas assignés !");
            return;
        }

        Integer amount = this.pendingDiamonds.remove(owner);
        this.slotOwners.remove(rawSlot);
        this.currentInventory.setItem(rawSlot, null);

        if (amount != null && amount > 0) {
            dPlayer.addPocketDiamonds(amount);
            player.playSound(player.getLocation(), Sound.ORB_PICKUP, 1.0f, 1.2f);
            player.sendMessage(Plugin.getPrefix() + "§aTu récupères §b+" + amount + " diamants §adans ta poche !");
            Plugin.getInstance().getScoreboardManager().updateBoard(player);
        }
    }

    /**
     * Attribue automatiquement les parts non récupérées avant de passer à la phase de choix.
     */
    public void collectRemaining(List<DPlayer> players) {
        if (!this.pendingDiamonds.isEmpty()) {
            for (DPlayer dp : players) {
                Integer remaining = this.pendingDiamonds.remove(dp.getPlayerUuid());
                if (remaining != null && remaining > 0) {
                    dp.addPocketDiamonds(remaining);
                    dp.sendMessage(Plugin.getPrefix() + "§7(Auto) §aTu récupères tes §b+" + remaining + " diamants §aen poche.");
                    Player p = dp.getPlayer();
                    if (p != null) {
                        Plugin.getInstance().getScoreboardManager().updateBoard(p);
                    }
                }
            }
        }
        clear();
    }

    public void clear() {
        if (this.currentInventory != null) {
            for (HumanEntity viewer : new ArrayList<>(this.currentInventory.getViewers())) {
                viewer.closeInventory();
            }
            this.currentInventory.clear();
            this.currentInventory = null;
        }
        this.slotOwners.clear();
        this.pendingDiamonds.clear();
    }

    private void fillCorners(Inventory inv, short glassColor) {
        ItemStack pane = new ItemStack(Material.STAINED_GLASS_PANE, 1, glassColor);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            pane.setItemMeta(meta);
        }

        for (int slot : CORNER_SLOTS) {
            inv.setItem(slot, pane);
        }
    }
}