package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PKTeam;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class DeadTeammateReviveInv implements InventoryProvider {

    private final PvPKitsGame game;
    private final PKPlayer healer;
    private final PKTeam team;

    public DeadTeammateReviveInv(PvPKitsGame game, PKPlayer healer, PKTeam team) {
        this.game = game;
        this.healer = healer;
        this.team = team;
    }

    public static void open(Player viewer, PvPKitsGame game, PKPlayer healer, PKTeam team) {
        SmartInventory.builder()
                .id("pvpkits_revive_" + viewer.getUniqueId())
                .provider(new DeadTeammateReviveInv(game, healer, team))
                .size(3, 9)
                .title("§7Coéquipiers §4§lMORTS")
                .closeable(true)
                .build()
                .open(viewer);
    }

    @Override
    public void init(Player player, InventoryContents contents) {
        List<PKPlayer> dead = team.getEliminatedOnlinePlayers();
        for (int i = 0; i < dead.size() && i < 27; i++) {
            PKPlayer target = dead.get(i);
            contents.set(i / 9, i % 9, ClickableItem.of(
                    new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                            .setSkullOwner(target.getName())
                            .setDisplayName(team.getPreset().getPrimaryColor() + target.getName())
                            .setLore(
                                    "§7Ressuscite le joueur §d" + target.getName() + "§7.",
                                    "§7Il réapparaîtra sur l'île de votre équipe."
                            )
                            .build(),
                    click -> {
                        player.closeInventory();
                        if (game.revivePlayer(healer, target)) {
                            healer.setCSState(CSState.USED);
                            healer.addCsUse();
                        }
                    }
            ));
        }
    }

    @Override
    public void update(Player player, InventoryContents contents) {
    }
}
