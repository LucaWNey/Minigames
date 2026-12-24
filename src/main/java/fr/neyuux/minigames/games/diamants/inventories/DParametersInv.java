package fr.neyuux.minigames.games.diamants.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.config.DiamantsConfiguration;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;

public class DParametersInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("diamants_config_params_inv")
            .provider(new DParametersInv())
            .size(3, 9)
            .title("§f§lParamètres §7Diamants")
            .closeable(true)
            .build();

    private final DiamantsConfiguration config = Diamants.CONFIG;

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.WHITE);

        contents.set(2, 8, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                .setDisplayName("§cRetour")
                .build(), ev -> DiamantsConfigInv.INVENTORY.open(player)));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        // Nombre d'expéditions (Pioche en fer)
        contents.set(1, 2, ClickableItem.of(new CustomItemStack(Material.IRON_PICKAXE, config.getExpeditionsCount())
                .setDisplayName("§fNombre d'§lExpéditions")
                .setLore(
                        " §8§l| §fActuel : §e" + config.getExpeditionsCount(),
                        "",
                        " §8» §aClic gauche : +1",
                        " §8» §cClic droit : -1"
                )
                .addItemFlags(ItemFlag.HIDE_ATTRIBUTES)
                .build(), ev -> {
            int current = config.getExpeditionsCount();
            if (ev.isLeftClick() && current < 10) config.setExpeditionsCount(current + 1);
            else if (ev.isRightClick() && current > 1) config.setExpeditionsCount(current - 1);
        }));

        // Temps de choix
        contents.set(1, 4, ClickableItem.of(new CustomItemStack(Material.WATCH, 1)
                .setDisplayName("§fTemps de §lChoix")
                .setLore(
                        " §8§l| §fActuel : §e" + config.getChoiceTimeSeconds() + "s",
                        "",
                        " §8» §aClic gauche : +5s",
                        " §8» §cClic droit : -5s"
                )
                .build(), ev -> {
            int current = config.getChoiceTimeSeconds();
            if (ev.isLeftClick() && current < 180) config.setChoiceTimeSeconds(current + 5);
            else if (ev.isRightClick() && current > 5) config.setChoiceTimeSeconds(current - 5);
        }));

        // Valeurs des trésors
        contents.set(1, 6, ClickableItem.of(new CustomItemStack(Material.GOLD_NUGGET, 1)
                .setDisplayName("§fValeur des §lTrésors")
                .setLore(
                        " §8§l| §fActuel : §6" + config.getBaseTreasureValue() + " §f/ §6" + config.getHighTreasureValue() + " diamants",
                        "",
                        " §8» §7Cliquer pour basculer"
                )
                .build(), ev -> {
            if (config.getBaseTreasureValue() == 5) {
                config.setBaseTreasureValue(10);
                config.setHighTreasureValue(15);
            } else {
                config.setBaseTreasureValue(5);
                config.setHighTreasureValue(10);
            }
        }));
    }
}