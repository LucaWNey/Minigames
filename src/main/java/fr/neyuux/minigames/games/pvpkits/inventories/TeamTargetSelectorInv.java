package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.minuskube.inv.ClickableItem;
import fr.minuskube.inv.SmartInventory;
import fr.minuskube.inv.content.InventoryContents;
import fr.minuskube.inv.content.InventoryProvider;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PKTeam;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Sélecteur réutilisable équipe ennemie -> joueur ennemi (Empoisonnement Sorcière, Téléport XRayeur).
 */
public final class TeamTargetSelectorInv {

    private TeamTargetSelectorInv() {
    }

    public static void openTeamMenu(
            Player viewer,
            PvPKitsGame game,
            PKTeam ownTeam,
            String title,
            Function<PKPlayer, String> playerLoreProvider,
            Consumer<PKPlayer> onSelect
    ) {
        SmartInventory.builder()
                .id("pvpkits_target_team_" + viewer.getUniqueId())
                .size(1, 9)
                .title(title)
                .closeable(true)
                .provider(new InventoryProvider() {
                    @Override
                    public void init(Player player, InventoryContents contents) {
                        int slot = 0;
                        for (PKTeam team : game.getAliveTeams()) {
                            if (team == ownTeam) continue;
                            contents.set(0, slot++, ClickableItem.of(
                                    new CustomItemStack(Material.WOOL, 1, (byte) team.getPreset().getWoolData())
                                            .setDisplayName(team.getFormattedName())
                                            .setLore("§7Joueurs en vie : §e" + team.getAlivePlayers().size())
                                            .build(),
                                    click -> openPlayerMenu(player, team, playerLoreProvider, onSelect)
                            ));
                            if (slot >= 9) break;
                        }
                    }

                    @Override
                    public void update(Player player, InventoryContents contents) {
                    }
                })
                .build()
                .open(viewer);
    }

    private static void openPlayerMenu(
            Player viewer,
            PKTeam targetTeam,
            Function<PKPlayer, String> playerLoreProvider,
            Consumer<PKPlayer> onSelect
    ) {
        SmartInventory.builder()
                .id("pvpkits_target_player_" + viewer.getUniqueId())
                .size(3, 9)
                .title(targetTeam.getPreset().getPrimaryColor() + "Équipe " + targetTeam.getPreset().getAdjectiveName())
                .closeable(true)
                .provider(new InventoryProvider() {
                    @Override
                    public void init(Player player, InventoryContents contents) {
                        List<PKPlayer> alive = targetTeam.getAlivePlayers();
                        for (int i = 0; i < alive.size() && i < 27; i++) {
                            PKPlayer target = alive.get(i);
                            Player targetPlayer = target.getPlayer();
                            if (targetPlayer == null) continue;
                            contents.set(i / 9, i % 9, ClickableItem.of(
                                    new CustomItemStack(Material.SKULL_ITEM, 1, (byte) 3)
                                            .setSkullOwner(targetPlayer.getName())
                                            .setDisplayName(targetPlayer.getDisplayName())
                                            .setLore(playerLoreProvider.apply(target))
                                            .build(),
                                    click -> {
                                        player.closeInventory();
                                        onSelect.accept(target);
                                    }
                            ));
                        }
                    }

                    @Override
                    public void update(Player player, InventoryContents contents) {
                    }
                })
                .build()
                .open(viewer);
    }
}
