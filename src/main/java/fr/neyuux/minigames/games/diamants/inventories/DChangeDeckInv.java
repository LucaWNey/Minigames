package fr.neyuux.minigames.games.diamants.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import fr.neyuux.minigames.games.diamants.config.DiamantsConfiguration;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public class DChangeDeckInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("diamants_config_deck_inv")
            .provider(new DChangeDeckInv())
            .size(6, 9)
            .title("§c§lConfig §4§lDeck")
            .closeable(true)
            .build();

    private static final int[] DIAMOND_VALUES = {1, 2, 3, 4, 5, 7, 9, 11, 13, 14, 15, 17};
    private final DiamantsConfiguration config = Diamants.CONFIG;

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.RED);

        contents.set(5, 4, ClickableItem.of(new CustomItemStack(Material.TNT, 1)
                .setDisplayName("§c§lRéinitialiser le Deck")
                .setLore(
                        " §8§l| §fRemet les 35 cartes par défaut.",
                        "",
                        " §8» §cCliquer pour réinitialiser"
                )
                .build(), ev -> config.fillDefaultDeck()));

        contents.set(5, 8, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                .setDisplayName("§cRetour")
                .build(), ev -> DiamantsConfigInv.INVENTORY.open(player)));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        // Ligne 1 : Dangers (cols 2 à 6)
        DangerCard.DangerCardType[] dangers = DangerCard.DangerCardType.values();
        for (int i = 0; i < dangers.length && i < 5; i++) {
            DangerCard.DangerCardType type = dangers[i];
            int count = (int) config.countDangers(type);

            contents.set(1, 2 + i, ClickableItem.of(new CustomItemStack(Material.REDSTONE, Math.min(64, Math.max(1, count)))
                    .setDisplayName("§cDanger : §l" + type.name())
                    .setLore(
                            " §8§l| §fQuantité : §c" + count,
                            "",
                            " §8» §aClic gauche : +1",
                            " §8» §cClic droit : -1"
                    )
                    .build(), ev -> {
                if (ev.isLeftClick()) config.getDefaultDeck().add(new DangerCard(type));
                else if (ev.isRightClick()) config.removeOneDanger(type);
            }));
        }

        // Lignes 2 et 3 : Diamants (6 par ligne, cols 1 à 6 ou 2 à 7)
        for (int i = 0; i < DIAMOND_VALUES.length; i++) {
            int val = DIAMOND_VALUES[i];
            int count = (int) config.countDiamonds(val);
            int row = (i < 6) ? 2 : 3;
            int col = 1 + (i % 6) + (i % 6 >= 3 ? 1 : 0); // Centré autour de la colonne 4

            contents.set(row, col, ClickableItem.of(new CustomItemStack(Material.DIAMOND, Math.min(64, Math.max(1, count)))
                    .setDisplayName("§bDiamants : §l" + val)
                    .setLore(
                            " §8§l| §fQuantité : §b" + count,
                            "",
                            " §8» §aClic gauche : +1",
                            " §8» §cClic droit : -1"
                    )
                    .build(), ev -> {
                if (ev.isLeftClick()) config.getDefaultDeck().add(new DiamondsCard(val));
                else if (ev.isRightClick()) config.removeOneDiamond(val);
            }));
        }

        // Ligne 4 : Trésors
        int treasures = (int) config.countTreasures();
        contents.set(4, 4, ClickableItem.of(new CustomItemStack(Material.GOLD_INGOT, Math.min(64, Math.max(1, treasures)))
                .setDisplayName("§6Cartes §lTrésor")
                .setLore(
                        " §8§l| §fQuantité : §6" + treasures,
                        "",
                        " §8» §aClic gauche : +1",
                        " §8» §cClic droit : -1"
                )
                .build(), ev -> {
            if (ev.isLeftClick()) config.getDefaultDeck().add(new TreasureCard());
            else if (ev.isRightClick()) config.removeOneTreasure();
        }));
    }
}