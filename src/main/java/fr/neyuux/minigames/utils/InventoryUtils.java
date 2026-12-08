package fr.neyuux.minigames.utils;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.content.InventoryContents;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.DyeColor;
import org.bukkit.Material;

public class InventoryUtils {

    @SuppressWarnings("deprecation")
    public static void fillCorners(InventoryContents contents, DyeColor color) {
        fillCorners(contents, color.getWoolData());
    }

    public static void fillCorners(InventoryContents contents, byte data) {
        ClickableItem glass = ClickableItem.empty(
                new CustomItemStack(Material.STAINED_GLASS_PANE, 1, data).setDisplayName("§f").build()
        );

        int lastRow = contents.inventory().getRows() - 1;
        int lastCol = contents.inventory().getColumns() - 1;

        contents.set(0, 0, glass);
        contents.set(0, 1, glass);
        if (lastRow >= 1) contents.set(1, 0, glass);

        contents.set(0, lastCol - 1, glass);
        contents.set(0, lastCol, glass);
        if (lastRow >= 1) contents.set(1, lastCol, glass);

        if (lastRow >= 1) contents.set(lastRow - 1, 0, glass);
        contents.set(lastRow, 0, glass);
        contents.set(lastRow, 1, glass);

        if (lastRow >= 1) contents.set(lastRow - 1, lastCol, glass);
        contents.set(lastRow, lastCol - 1, glass);
        contents.set(lastRow, lastCol, glass);
    }
}