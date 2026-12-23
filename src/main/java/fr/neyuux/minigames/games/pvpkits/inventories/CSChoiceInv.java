package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Menu Hopper SmartInvs réutilisable pour les kits offrant un choix de Capacité Spéciale.
 */
public class CSChoiceInv implements InventoryProvider {

    private final ItemStack leftItem;
    private final String infoTitle;
    private final List<String> infoLore;
    private final ItemStack rightItem;
    private final Runnable onLeft;
    private final Runnable onRight;

    public CSChoiceInv(
            ItemStack leftItem,
            String infoTitle,
            List<String> infoLore,
            ItemStack rightItem,
            Runnable onLeft,
            Runnable onRight
    ) {
        this.leftItem = leftItem;
        this.infoTitle = infoTitle;
        this.infoLore = infoLore;
        this.rightItem = rightItem;
        this.onLeft = onLeft;
        this.onRight = onRight;
    }

    public static void open(
            Player player,
            String title,
            ItemStack leftItem,
            String infoTitle,
            List<String> infoLore,
            ItemStack rightItem,
            Runnable onLeft,
            Runnable onRight
    ) {
        SmartInventory.builder()
                .id("pvpkits_cs_choice_" + player.getUniqueId())
                .type(InventoryType.HOPPER)
                .provider(new CSChoiceInv(leftItem, infoTitle, infoLore, rightItem, onLeft, onRight))
                .title(title)
                .closeable(true)
                .build()
                .open(player);
    }

    @Override
    public void init(Player player, InventoryContents contents) {
        contents.set(0, 0, ClickableItem.of(leftItem, click -> {
            player.closeInventory();
            onLeft.run();
        }));
        contents.set(0, 2, ClickableItem.empty(
                new CustomItemStack(Material.BOOK_AND_QUILL)
                        .setDisplayName(infoTitle)
                        .setLore(infoLore)
                        .build()
        ));
        contents.set(0, 4, ClickableItem.of(rightItem, click -> {
            player.closeInventory();
            onRight.run();
        }));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
    }
}
