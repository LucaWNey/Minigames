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

public class PvPKitsStrengthInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("pvpkits_config_strength_inv")
            .provider(new PvPKitsStrengthInv())
            .size(3, 9)
            .title("§4§lForce §9§lPvPKits")
            .closeable(true)
            .build();

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.ORANGE);
        contents.set(2, 4, ClickableItem.of(new CustomItemStack(Material.ARROW)
                .setDisplayName("§cRetour")
                .build(), click -> PvPKitsParametersInv.INVENTORY.open(player)));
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
                        " §8§l| §7Bonus par niveau (Force I).",
                        " §8§l| §7Vanilla 1.8 = §f130%§7."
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
    }
}
