package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.PvPKitsConfiguration;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public class PvPKitsParametersInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("pvpkits_config_params_inv")
            .provider(new PvPKitsParametersInv())
            .size(4, 9)
            .title("§e§lParamètres §9§lPvPKits")
            .closeable(true)
            .build();

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.ORANGE);
        contents.set(3, 4, ClickableItem.of(new CustomItemStack(Material.ARROW)
                .setDisplayName("§cRetour")
                .build(), click -> PvPKitsConfigInv.INVENTORY.open(player)));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        PvPKitsConfiguration cfg = PvPKits.CONFIG;

        contents.set(1, 1, ClickableItem.of(new CustomItemStack(Material.REDSTONE_BLOCK)
                .setDisplayName("§c-10% Force")
                .build(), click -> cfg.adjustStrengthPercentage(-10.0)));
        contents.set(1, 2, ClickableItem.of(new CustomItemStack(Material.STAINED_GLASS_PANE, 1, (byte) 14)
                .setDisplayName("§c-5% Force")
                .build(), click -> cfg.adjustStrengthPercentage(-5.0)));
        contents.set(1, 3, ClickableItem.of(new CustomItemStack(Material.STAINED_GLASS_PANE, 1, (byte) 1)
                .setDisplayName("§6-1% Force")
                .build(), click -> cfg.adjustStrengthPercentage(-1.0)));

        contents.set(1, 4, ClickableItem.empty(new CustomItemStack(Material.BLAZE_POWDER)
                .setDisplayName("§4§lForce : §e" + (int) Math.round(cfg.getStrengthPercentage()) + "%")
                .setLore(
                        "§7Bonus par niveau (Force I).",
                        "§7Vanilla 1.8 = §f130%§7.",
                        "§7Appliqué en direct via NMS."
                ).build()));

        contents.set(1, 5, ClickableItem.of(new CustomItemStack(Material.STAINED_GLASS_PANE, 1, (byte) 5)
                .setDisplayName("§a+1% Force")
                .build(), click -> cfg.adjustStrengthPercentage(1.0)));
        contents.set(1, 6, ClickableItem.of(new CustomItemStack(Material.STAINED_GLASS_PANE, 1, (byte) 13)
                .setDisplayName("§a+5% Force")
                .build(), click -> cfg.adjustStrengthPercentage(5.0)));
        contents.set(1, 7, ClickableItem.of(new CustomItemStack(Material.EMERALD_BLOCK)
                .setDisplayName("§2+10% Force")
                .build(), click -> cfg.adjustStrengthPercentage(10.0)));

        contents.set(2, 2, ClickableItem.of(new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                .setDisplayName("§fCacher les Kits : " + (cfg.isHideKits() ? "§aOui" : "§cNon"))
                .setLore("§7Masque le kit dans le pseudo et le chat.")
                .build(), click -> cfg.setHideKits(!cfg.isHideKits())));

        contents.set(2, 4, ClickableItem.of(new CustomItemStack(Material.GOLDEN_APPLE)
                .setDisplayName("§fVie dans la TabList : " + (cfg.isHealthInTab() ? "§aOui" : "§cNon"))
                .setLore("§7Affiche les cœurs dans le Tab en jeu.")
                .build(), click -> {
            cfg.setHealthInTab(!cfg.isHealthInTab());
            cfg.applyHealthInTab(cfg.isHealthInTab());
        }));

        contents.set(2, 6, ClickableItem.of(new CustomItemStack(Material.DIAMOND)
                .setDisplayName("§fPartie Classée (Elo) : " + (cfg.isRanked() ? "§aOui" : "§cNon"))
                .setLore("§7Enregistre et met à jour l'Elo PVPKITS.")
                .build(), click -> cfg.setRanked(!cfg.isRanked())));
    }
}
