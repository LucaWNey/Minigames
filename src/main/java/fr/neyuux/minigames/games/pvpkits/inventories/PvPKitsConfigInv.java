package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.GameClass;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.inventories.ListPlayersInv;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.stream.Collectors;

public class PvPKitsConfigInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("pvpkits_config_main_inv")
            .provider(new PvPKitsConfigInv())
            .size(5, 9)
            .title("§4§lConfig §9§lPvPKits")
            .closeable(true)
            .build();

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.RED);

        contents.set(1, 2, ClickableItem.of(new CustomItemStack(Material.CHEST, 1)
                .setDisplayName("§6Gérer les §lKits")
                .setLore(
                        " §8§l| §fActive ou désactive les",
                        " §8§l| §fkits disponibles.",
                        "",
                        " §8» §7Cliquer pour configurer"
                )
                .build(), click -> PvPKitsToggleKitsInv.INVENTORY.open(player)));

        contents.set(1, 4, ClickableItem.of(new CustomItemStack(Material.REDSTONE_COMPARATOR, 1)
                .setDisplayName("§e§lParamètres de la Partie")
                .setLore(
                        " §8§l| §fForce %, HideKits, Vie Tab,",
                        " §8§l| §fet mode classé Elo.",
                        "",
                        " §8» §7Cliquer pour configurer"
                )
                .build(), click -> PvPKitsParametersInv.INVENTORY.open(player)));

        contents.set(1, 6, ClickableItem.of(new CustomItemStack(Material.BANNER, 1, (byte) 15)
                .setDisplayName("§bGérer les §lÉquipes")
                .setLore(
                        " §8§l| §fActive ou désactive les",
                        " §8§l| §f6 équipes disponibles.",
                        "",
                        " §8» §7Cliquer pour configurer"
                )
                .build(), click -> PvPKitsToggleTeamsInv.INVENTORY.open(player)));

        contents.set(2, 4, ClickableItem.of(new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                .setDisplayName("§6Joueurs")
                .setLore(
                        " §8§l| §fPermet de gérer les joueurs",
                        " §8§l| §f(spectateur, OP).",
                        "",
                        " §8» §7Cliquer pour gérer"
                )
                .setSkullOwner(player.getName())
                .build(), click -> ListPlayersInv.getInventory(INVENTORY).open(player)));

        contents.set(3, 4, ClickableItem.of(new CustomItemStack(Material.BARRIER, 1)
                .setDisplayName("§cRetour au Lobby")
                .setLore(
                        " §8§l| §fFerme le jeu et renvoie",
                        " §8§l| §ftout le monde au lobby.",
                        "",
                        " §8» §cCliquer pour fermer"
                )
                .build(), click -> {
            player.closeInventory();
            Plugin.getInstance().getGameManager().closeGame();
        }));
    }

    @Override
    public void update(Player player, InventoryContents contents) {
        GameManager gm = Plugin.getInstance().getGameManager();

        contents.set(4, 2, ClickableItem.empty(new CustomItemStack(Material.SIGN)
                .setDisplayName("§aListe des §lConfigurateurs")
                .setLore(gm.getOPs().stream()
                        .map(gp -> "§a" + gp.getName())
                        .collect(Collectors.toCollection(ArrayList::new)))
                .build()));

        if (gm.getCurrentState() == GameState.WAITING) {
            GameClass gc = gm.getGameClass();
            contents.set(4, 4, ClickableItem.of(new CustomItemStack(Material.EMERALD_BLOCK, 1)
                    .setDisplayName("§a§lLancer la Partie")
                    .setLore(" §8» §aCliquer pour démarrer")
                    .build(), click -> {
                player.closeInventory();
                if (gc instanceof PvPKits && !gc.canStart()) {
                    String reason = gc.getStartBlockReason();
                    player.sendMessage(Plugin.getPrefix() + "§c" + (reason != null ? reason : "Impossible de démarrer."));
                    return;
                }
                gm.setCurrentState(GameState.STARTING);
                gm.startGame();
            }));
        } else if (gm.getCurrentState() == GameState.STARTING) {
            contents.set(4, 4, ClickableItem.of(new CustomItemStack(Material.REDSTONE_BLOCK, 1)
                    .setDisplayName("§c§lAnnuler le Lancement")
                    .setLore(" §8» §cCliquer pour annuler")
                    .build(), click -> gm.cancelStart()));
        } else {
            contents.set(4, 4, null);
        }
    }
}
