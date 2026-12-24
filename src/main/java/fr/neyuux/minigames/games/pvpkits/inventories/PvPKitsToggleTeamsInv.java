package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.games.pvpkits.PKTeamPreset;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public class PvPKitsToggleTeamsInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("pvpkits_config_teams_inv")
            .provider(new PvPKitsToggleTeamsInv())
            .size(3, 9)
            .title("§b§lÉquipes §9§lPvPKits")
            .closeable(true)
            .build();

    @Override
    public void init(Player player, InventoryContents contents) {
        contents.set(2, 4, ClickableItem.of(new CustomItemStack(Material.ARROW)
                .setDisplayName("§cRetour")
                .build(), click -> PvPKitsConfigInv.INVENTORY.open(player)));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        PKTeamPreset[] presets = PKTeamPreset.values();
        int[] cols = {1, 2, 3, 5, 6, 7};
        for (int i = 0; i < presets.length && i < cols.length; i++) {
            PKTeamPreset preset = presets[i];
            boolean enabled = PvPKits.CONFIG.isTeamEnabled(preset);
            contents.set(1, cols[i], ClickableItem.of(
                    new CustomItemStack(Material.WOOL, 1, (byte) preset.getWoolData())
                            .setDisplayName(preset.getPrimaryColor() + "§l" + preset.getDisplayName())
                            .setLore(
                                    " §8§l| §fStatut : " + (enabled ? "§aActivée" : "§cDésactivée"),
                                    "",
                                    " §8» §7Cliquer pour " + (enabled ? "§cdésactiver" : "§aactiver")
                            )
                            .build(),
                    click -> PvPKits.CONFIG.toggleTeam(preset)
            ));
        }
    }
}
