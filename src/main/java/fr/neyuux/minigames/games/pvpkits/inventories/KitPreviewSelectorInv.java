package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PKTeam;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;

import java.util.ArrayList;
import java.util.List;

public class KitPreviewSelectorInv implements InventoryProvider {

    private final PvPKits pvpkits;

    public KitPreviewSelectorInv(PvPKits pvpkits) {
        this.pvpkits = pvpkits;
    }

    public static void open(Player player, PvPKits pvpkits, PKTeam team) {
        SmartInventory.builder()
                .id("pvpkits_kit_selector_" + team.getPreset().name())
                .provider(new KitPreviewSelectorInv(pvpkits))
                .size(3, 9)
                .title("§6Kits " + team.getPreset().getPrimaryColor() + team.getPreset().getDisplayName() + "s")
                .closeable(true)
                .build()
                .open(player);
    }

    @Override
    public void init(Player player, InventoryContents contents) {
        for (KitType type : KitType.values()) {
            boolean enabled = PvPKits.CONFIG.isKitEnabled(type);
            List<String> lore = new ArrayList<>(type.getLore());
            lore.add("");
            lore.add(enabled ? " §8» §aCliquer pour visiter la salle du kit" : " §8» §cKit désactivé");

            int row = type.getMenuSlot() / 9;
            int col = type.getMenuSlot() % 9;
            contents.set(row, col, ClickableItem.of(
                    new CustomItemStack(type.getIcon(), 1)
                            .setDisplayName(type.getDisplayName())
                            .setLore(lore)
                            .addItemFlags(ItemFlag.HIDE_ATTRIBUTES)
                            .build(),
                    click -> {
                        player.closeInventory();
                        Plugin.getInstance().getGameManager().getPlayer(player).ifPresent(gp -> {
                            if (gp instanceof PKPlayer) {
                                pvpkits.teleportToKitRoom((PKPlayer) gp, type);
                            }
                        });
                    }
            ));
        }
    }

    @Override
    public void update(Player player, InventoryContents contents) {
    }
}
