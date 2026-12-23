package fr.neyuux.minigames.games.diamants.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.config.DiamantsConfiguration;
import fr.neyuux.minigames.inventories.ListPlayersInv;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.InventoryUtils;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.stream.Collectors;

public class DiamantsConfigInv implements InventoryProvider {

    public static final SmartInventory INVENTORY = SmartInventory.builder()
            .id("diamants_config_main_inv")
            .provider(new DiamantsConfigInv())
            .size(5, 9)
            .title("§a§lConfig §2§lDiamants")
            .closeable(true)
            .build();

    private final DiamantsConfiguration config = Diamants.CONFIG;

    @Override
    public void init(Player player, InventoryContents contents) {
        InventoryUtils.fillCorners(contents, DyeColor.LIME);

        contents.set(1, 2, ClickableItem.of(new CustomItemStack(Material.EMPTY_MAP, 1)
                .setDisplayName("§aGérer le §lDeck")
                .setLore(
                        " §8§l| §fPermet de modifier les",
                        " §8§l| §fcartes du deck.",
                        "",
                        " §8§l| §eActuel : §a§l" + config.getDefaultDeck().size() + " cartes",
                        "",
                        " §8» §7Cliquer pour configurer"
                )
                .build(), onClick -> DChangeDeckInv.INVENTORY.open(player)));

        contents.set(1, 4, ClickableItem.of(new CustomItemStack(Material.APPLE, 1)
                .setDisplayName("§a§lParamètres de la Partie")
                .setLore(
                        " §8§l| §fPermet de changer les",
                        " §8§l| §foptions de la partie.",
                        "",
                        " §8» §7Cliquer pour configurer"
                )
                .build(), onClick -> DParametersInv.INVENTORY.open(player)));

        contents.set(1, 6, ClickableItem.of(new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                .setDisplayName("§6Joueurs")
                .setLore(
                        " §8§l| §fPermet de gérer",
                        " §8§l| §fles joueurs §7§o(spectateur, OP)",
                        "",
                        " §8» §7Cliquer pour gérer"
                )
                .setSkullOwner(player.getName())
                .build(), onClick -> ListPlayersInv.getInventory(INVENTORY).open(player)));

        contents.set(3, 4, ClickableItem.of(new CustomItemStack(Material.BARRIER, 1)
                .setDisplayName("§cRetour au Lobby")
                .setLore(
                        " §8§l| §fFerme le jeu et renvoie",
                        " §8§l| §ftout le monde au lobby.",
                        "",
                        " §8» §cCliquer pour fermer"
                )
                .build(), onClick -> {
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
                        .map(human -> "§a" + human.getName())
                        .collect(Collectors.toCollection(ArrayList::new)))
                .build()));

        if (gm.getCurrentState() == GameState.WAITING) {
            contents.set(4, 4, ClickableItem.of(new CustomItemStack(Material.EMERALD_BLOCK, 1)
                    .setDisplayName("§a§lLancer la Partie")
                    .setLore(" §8» §aCliquer pour démarrer")
                    .build(), onClick -> {
                player.closeInventory();
                gm.setCurrentState(GameState.STARTING);
                gm.startGame();
            }));
        } else if (gm.getCurrentState() == GameState.STARTING) {
            contents.set(4, 4, ClickableItem.of(new CustomItemStack(Material.REDSTONE_BLOCK, 1)
                    .setDisplayName("§c§lAnnuler le Lancement")
                    .setLore(" §8» §cCliquer pour annuler")
                    .build(), onClick -> gm.cancelStart()));
        } else {
            contents.set(4, 4, null);
        }
    }
}