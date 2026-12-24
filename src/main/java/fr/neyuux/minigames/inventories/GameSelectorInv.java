package fr.neyuux.minigames.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.DyeColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;

public class GameSelectorInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("game_selector_inv")
            .provider(new GameSelectorInv())
            .size(3, 9)
            .title("§6§lSélection §fdu Jeu")
            .closeable(true)
            .build();

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.ORANGE);

        GameManager gameManager = Plugin.getInstance().getGameManager();
        int col = 2;

        for (Games game : Games.values()) {
            if (game == Games.NONE) continue;

            CustomItemStack gameItem = new CustomItemStack(game.getIcon(), 1)
                    .setDisplayName(game.getPrefix())
                    .setLore("", " §8» §7Cliquer pour lancer " + game.getPrefix())
                    .addItemFlags(ItemFlag.HIDE_ATTRIBUTES);

            contents.set(1, col, ClickableItem.of(gameItem.build(), ev -> {
                Player clicker = (Player) ev.getWhoClicked();
                clicker.closeInventory();
                gameManager.launchGame(game);
            }));

            col++;
            if (col > 6) break;
        }
    }

    @Override
    public void update(Player player, InventoryContents contents) {

    }
}