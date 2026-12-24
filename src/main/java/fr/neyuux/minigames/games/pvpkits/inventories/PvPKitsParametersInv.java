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
            .size(3, 9)
            .title("§e§lParamètres §9§lPvPKits")
            .closeable(true)
            .build();

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.ORANGE);
        contents.set(2, 4, ClickableItem.of(new CustomItemStack(Material.ARROW)
                .setDisplayName("§cRetour")
                .build(), click -> PvPKitsConfigInv.INVENTORY.open(player)));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        PvPKitsConfiguration cfg = PvPKits.CONFIG;

        contents.set(1, 1, ClickableItem.of(new CustomItemStack(Material.BLAZE_POWDER)
                .setDisplayName("§4§lForce")
                .setLore(
                        " §8§l| §fActuel : §e" + (int) Math.round(cfg.getStrengthPercentage()) + "%",
                        " §8§l| §7Bonus par niveau (Force I).",
                        "",
                        " §8» §7Cliquer pour configurer"
                )
                .build(), click -> PvPKitsStrengthInv.INVENTORY.open(player)));

        contents.set(1, 3, ClickableItem.of(new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                .setDisplayName("§fCacher les Kits")
                .setLore(
                        " §8§l| §fStatut : " + (cfg.isHideKits() ? "§aActivé" : "§cDésactivé"),
                        " §8§l| §7Masque le kit dans le pseudo et le chat.",
                        "",
                        " §8» §7Cliquer pour " + (cfg.isHideKits() ? "§cdésactiver" : "§aactiver")
                )
                .build(), click -> cfg.setHideKits(!cfg.isHideKits())));

        contents.set(1, 5, ClickableItem.of(new CustomItemStack(Material.GOLDEN_APPLE)
                .setDisplayName("§fVie dans la TabList")
                .setLore(
                        " §8§l| §fStatut : " + (cfg.isHealthInTab() ? "§aActivé" : "§cDésactivé"),
                        " §8§l| §7Affiche les cœurs dans le Tab en jeu.",
                        "",
                        " §8» §7Cliquer pour " + (cfg.isHealthInTab() ? "§cdésactiver" : "§aactiver")
                )
                .build(), click -> {
            cfg.setHealthInTab(!cfg.isHealthInTab());
            cfg.applyHealthInTab(cfg.isHealthInTab());
        }));

        contents.set(1, 7, ClickableItem.of(new CustomItemStack(Material.DIAMOND)
                .setDisplayName("§fPartie Classée (Elo)")
                .setLore(
                        " §8§l| §fStatut : " + (cfg.isRanked() ? "§aActivé" : "§cDésactivé"),
                        " §8§l| §7Enregistre et met à jour l'Elo PVPKITS.",
                        "",
                        " §8» §7Cliquer pour " + (cfg.isRanked() ? "§cdésactiver" : "§aactiver")
                )
                .build(), click -> cfg.setRanked(!cfg.isRanked())));
    }
}
