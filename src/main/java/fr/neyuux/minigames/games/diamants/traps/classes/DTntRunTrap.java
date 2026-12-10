package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DTntRunTrap extends DAbstractFatalTrap {

    private static final long START_DELAY_TICKS = 50L;
    private static final long BREAK_DELAY_TICKS = 7L;
    private static final double FALL_DEATH_OFFSET = 12.0;
    private static final double HITBOX_OFFSET = 0.3;

    private final Set<Location> scheduledBlocks = new HashSet<>();

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        if (!fatal) return;

        double deathY = center.getY() - FALL_DEATH_OFFSET;
        center.getWorld().playSound(center, Sound.FUSE, 1.5f, 1.0f);

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (victims.isEmpty()) {
                    cancel();
                    return;
                }

                for (DPlayer dp : new ArrayList<>(victims)) {
                    Player player = dp.getPlayer();
                    if (player == null || !player.isOnline()) continue;

                    Location loc = player.getLocation();
                    if (loc.getY() <= deathY) {
                        if (expedition != null) {
                            expedition.eliminatePlayer(dp);
                        } else {
                            player.teleport(center);
                        }
                        continue;
                    }

                    checkBlocksUnderPlayer(loc);
                }
            }
        }.runTaskTimer(Plugin.getInstance(), START_DELAY_TICKS, 2L));
    }

    private void checkBlocksUnderPlayer(Location playerLoc) {
        double y = playerLoc.getY() - 0.1;

        for (double dx : new double[]{-HITBOX_OFFSET, HITBOX_OFFSET}) {
            for (double dz : new double[]{-HITBOX_OFFSET, HITBOX_OFFSET}) {
                Block block = playerLoc.getWorld().getBlockAt(
                        (int) Math.floor(playerLoc.getX() + dx),
                        (int) Math.floor(y),
                        (int) Math.floor(playerLoc.getZ() + dz)
                );

                if (isBreakableFloor(block)) {
                    scheduleBreak(block);
                }
            }
        }
    }

    private boolean isBreakableFloor(Block block) {
        Material type = block.getType();
        return type == Material.SAND
                || type == Material.GRAVEL
                || type == Material.TNT;
    }

    private void scheduleBreak(Block block) {
        Location loc = block.getLocation();
        if (!this.scheduledBlocks.add(loc)) return;

        saveBlock(block);
        Block below = block.getRelative(BlockFace.DOWN);
        boolean hasTntBelow = below.getType() == Material.TNT;
        if (hasTntBelow) {
            saveBlock(below);
        }

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                // false = pas de mise à jour physique (évite de faire tomber le sable/gravier voisin)
                block.setType(Material.AIR, false);
                if (hasTntBelow) {
                    below.setType(Material.AIR, false);
                }
            }
        }.runTaskLater(Plugin.getInstance(), BREAK_DELAY_TICKS));
    }

    @Override
    protected void onCleanup() {
        this.scheduledBlocks.clear();
    }
}