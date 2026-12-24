package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;

public class PvPKitsToggleKitsInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("pvpkits_config_kits_inv")
            .provider(new PvPKitsToggleKitsInv())
            .size(4, 9)
            .title("§6§lKits §9§lPvPKits")
            .closeable(true)
            .build();

    @Override
    public void init(Player player, InventoryContents contents) {
        contents.set(3, 4, ClickableItem.of(new CustomItemStack(Material.ARROW)
                .setDisplayName("§cRetour")
                .build(), click -> PvPKitsConfigInv.INVENTORY.open(player)));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        for (KitType type : KitType.values()) {
            boolean enabled = PvPKits.CONFIG.isKitEnabled(type);
            int row = type.getMenuSlot() / 9;
            int col = type.getMenuSlot() % 9;
            contents.set(row, col, ClickableItem.of(
                    new CustomItemStack(type.getIcon(), 1)
                            .setDisplayName(type.getDisplayName())
                            .setLore(
                                    " §8§l| §fStatut : " + (enabled ? "§aActivé" : "§cDésactivé"),
                                    "",
                                    " §8» §7Cliquer pour " + (enabled ? "§cdésactiver" : "§aactiver")
                            )
                            .addItemFlags(ItemFlag.HIDE_ATTRIBUTES)
                            .build(),
                    click -> PvPKits.CONFIG.toggleKit(type)
            ));
        }
    }
}
