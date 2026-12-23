package fr.neyuux.minigames.games.pvpkits.listeners;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.PvPKitsArenaManager;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.kits.impl.PyromaneKit;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.Set;

public class PvPKitsGameListener extends GameListener {

    private static final Set<Material> PLACEABLE_BLOCKS = EnumSet.of(
            Material.FIRE,
            Material.IRON_BLOCK,
            Material.DIAMOND_BLOCK,
            Material.GOLD_BLOCK,
            Material.COAL_BLOCK,
            Material.DIRT,
            Material.TNT
    );

    private static final Set<Material> BREAKABLE_BLOCKS = EnumSet.of(
            Material.IRON_BLOCK,
            Material.DIAMOND_BLOCK,
            Material.GOLD_BLOCK,
            Material.COAL_BLOCK,
            Material.DIRT,
            Material.TNT
    );

    private final PvPKits pvpkits;

    public PvPKitsGameListener(PvPKits pvpkits) {
        this.pvpkits = pvpkits;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlaceBlock(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE) return;

        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.isCombatPhase()) {
            event.setCancelled(true);
            return;
        }

        Block block = event.getBlockPlaced();
        if (!PLACEABLE_BLOCKS.contains(block.getType())) {
            event.setCancelled(true);
            return;
        }

        ItemStack held = player.getInventory().getItem(player.getInventory().getHeldItemSlot());
        if (held != null && held.getType() == Material.FLINT_AND_STEEL && block.getType() != Material.FIRE) {
            return;
        }

        PvPKitsArenaManager arena = game.getArenaManager();
        arena.recordPlayerPlacedBlock(block);

        PKPlayer pkp = game.getPKPlayer(player.getUniqueId());
        if (pkp != null && pkp.getActiveKit() instanceof PyromaneKit) {
            ((PyromaneKit) pkp.getActiveKit()).trackPlacedBlock(block);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakBlock(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE) return;

        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.isCombatPhase()) {
            event.setCancelled(true);
            return;
        }

        Block block = event.getBlock();
        PvPKitsArenaManager arena = game.getArenaManager();
        if (!BREAKABLE_BLOCKS.contains(block.getType()) || !arena.isPlayerPlacedBlock(block)) {
            event.setCancelled(true);
            NMSUtils.sendActionBar(player, Plugin.getPrefix() + "§cVous ne pouvez pas casser un bloc qui n'a pas été posé par un joueur !");
            return;
        }

        arena.unmarkPlayerPlacedBlock(block);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockFromTo(BlockFromToEvent event) {
        Material type = event.getBlock().getType();
        if (type == Material.STATIONARY_LAVA || type == Material.STATIONARY_WATER) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().clear();
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.getArenaManager().isPlayerPlacedBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.isRunning()) return;

        PKPlayer pkp = game.getPKPlayer(event.getPlayer().getUniqueId());
        if (pkp != null && pkp.isAliveInGame() && pkp.getActiveKit() != null) {
            pkp.getActiveKit().onInteract(event);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.isRunning()) return;

        PKPlayer pkp = game.getPKPlayer(event.getPlayer().getUniqueId());
        if (pkp != null && pkp.isAliveInGame() && pkp.getActiveKit() != null) {
            pkp.getActiveKit().onConsume(event);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onZombieTarget(EntityTargetLivingEntityEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null) return;
        if (!(event.getEntity() instanceof Zombie) || !(event.getTarget() instanceof Player)) return;

        PKPlayer owner = game.findZombieOwner((Zombie) event.getEntity());
        PKPlayer target = game.getPKPlayer(event.getTarget().getUniqueId());
        if (owner != null && target != null && (owner.equals(target) || owner.isSameTeam(target))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game != null && game.isRunning()) {
            PKPlayer pkp = game.getPKPlayer(event.getPlayer().getUniqueId());
            if (pkp != null && pkp.isAliveInGame()) {
                game.eliminate(pkp, null, Plugin.getPrefix() + event.getPlayer().getDisplayName() + " §cs'est déconnecté.");
            }
        }
    }
}
