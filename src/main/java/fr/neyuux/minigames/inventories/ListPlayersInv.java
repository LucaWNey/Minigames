package fr.neyuux.minigames.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.items.OpComparatorItem;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class ListPlayersInv implements InventoryProvider {

    private final SmartInventory parent;
    private int ticksSinceRefresh = 20;

    private ListPlayersInv(SmartInventory parent) {
        this.parent = parent;
    }

    public static SmartInventory getInventory(SmartInventory parent) {
        return SmartInventory.builder()
                .id("global_list_players_inv")
                .provider(new ListPlayersInv(parent))
                .size(5, 9)
                .title("§6§lGestion §fdes Joueurs")
                .closeable(true)
                .build();
    }

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.YELLOW);

        if (parent != null) {
            contents.set(4, 8, ClickableItem.of(new CustomItemStack(Material.ARROW, 1)
                    .setDisplayName("§cRetour")
                    .build(), ev -> parent.open(player)));
        }

        this.ticksSinceRefresh = 20;
        refreshPlayers(player, contents);
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        if (++this.ticksSinceRefresh < 20) return;
        this.ticksSinceRefresh = 0;
        refreshPlayers(player, contents);
    }

    private void refreshPlayers(Player viewer, InventoryContents contents) {
        // Nettoyage de la zone d'affichage avant réaffichage
        for (int r = 1; r <= 3; r++) {
            for (int c = 2; c <= 6; c++) {
                contents.set(r, c, null);
            }
        }

        GameManager gm = Plugin.getInstance().getGameManager();
        java.util.Collection<GamePlayer> players = gm.getPlayers();

        int row = 1;
        int col = 2;

        for (GamePlayer gp : players) {
            contents.set(row, col, ClickableItem.of(new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                    .setSkullOwner(gp.getName())
                    .setDisplayName("§e" + gp.getName())
                    .setLore(
                            " §8§l| §fStatut : " + (gp.isSpectator() ? "§7Spectateur" : "§aJoueur"),
                            " §8§l| §fConfigurateur : " + (gp.isOp() ? "§aOui" : "§cNon"),
                            "",
                            " §8» §7Clic gauche : §eBasculer Spectateur",
                            " §8» §7Clic droit : §cBasculer Configurateur"
                    ).build(), ev -> {
                if (ev.isLeftClick()) {
                    fr.neyuux.minigames.enums.GameState state = gm.getCurrentState();
                    if (state == fr.neyuux.minigames.enums.GameState.PLAYING
                            || state == fr.neyuux.minigames.enums.GameState.FINISHED) {
                        viewer.sendMessage(Plugin.getPrefix() + "§cImpossible de changer le statut spectateur en cours de partie.");
                        return;
                    }
                    gp.setSpectator(!gp.isSpectator());
                    if (gp.isSpectator()) gm.processSpectator(gp);
                    else gm.processPlayer(gp);
                    refreshPlayers(viewer, contents);
                } else if (ev.isRightClick()) {
                    gp.setOp(!gp.isOp());
                    Player target = gp.getPlayer();
                    if (target != null && !gp.isSpectator()
                            && (gm.getCurrentState() == fr.neyuux.minigames.enums.GameState.WAITING
                            || gm.getCurrentState() == fr.neyuux.minigames.enums.GameState.STARTING)) {
                        OpComparatorItem comp = new OpComparatorItem();
                        if (gp.isOp()) {
                            target.getInventory().setItem(GameManager.CONFIG_ITEM_SLOT, comp.build());
                        } else {
                            int slot = CustomItemStack.getSlot(target.getInventory(), comp);
                            if (slot != -1) target.getInventory().setItem(slot, null);
                        }
                        target.updateInventory();
                    }
                    refreshPlayers(viewer, contents);
                }
            }));

            col++;
            if (col > 6) {
                col = 2;
                row++;
                if (row > 3) break;
            }
        }
    }
}