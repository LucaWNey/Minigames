package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DTntRunTrap extends DAbstractFatalTrap {

    private static final long START_DELAY_TICKS = 50L;
    private static final long BREAK_DELAY_TICKS = 6L;
    private static final double FALL_DEATH_OFFSET = 12.0;
    private static final double HITBOX_OFFSET = 0.3;
    private static final long LADDER_REMOVE_DELAY_TICKS = 30L;

    private final Set<Location> scheduledBlocks = new HashSet<>();

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        if (!fatal) return;

        prepareFatalArena(room);

        double deathBaseY = (room.getLadderZone() != null && room.getLadderZone().getCenterLocation() != null)
                ? room.getLadderZone().getCenterLocation().getBlockY()
                : center.getBlockY();
        double deathY = deathBaseY - FALL_DEATH_OFFSET;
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
                            expedition.eliminatePlayer(dp, null, true);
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

    @Override
    public String getDeathMessage(DPlayer victim, Entity killer) {
        return victim.getTeamColor() + victim.getName() + " §cest tombé dans le vide !";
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

    @SuppressWarnings("deprecation")
    private boolean isBreakableFloor(Block block) {
        Material type = block.getType();
        if (type != Material.SAND && type != Material.GRAVEL) {
            return false;
        }
        Block below = block.getRelative(BlockFace.DOWN);
        return below.getType() == Material.WOOL && below.getData() == (byte) 14;
    }

    private void scheduleBreak(Block block) {
        Location loc = block.getLocation();
        if (!this.scheduledBlocks.add(loc)) return;

        Block below = block.getRelative(BlockFace.DOWN);

        // Sauvegarde la laine rouge en premier pour qu'elle soit restaurée avant le sable/gravier
        saveBlock(below);
        saveBlock(block);

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                // pas de mise à jour physique
                block.setType(Material.AIR, false);
                below.setType(Material.AIR, false);
            }
        }.runTaskLater(Plugin.getInstance(), BREAK_DELAY_TICKS));
    }

    @SuppressWarnings("deprecation")
    private void prepareFatalArena(DRoom room) {
        // Remplace les trapdoors par du sable + laine rouge en dessous
        if (room.getTrapdoorZone() != null) {
            room.getTrapdoorZone().forEachBlock(block -> {
                if (block.getType() == Material.TRAP_DOOR || block.getType() == Material.IRON_TRAPDOOR) {
                    Block below = block.getRelative(BlockFace.DOWN);
                    saveBlock(below);
                    saveBlock(block);

                    below.setType(Material.WOOL, false);
                    below.setData((byte) 14, false);
                    block.setType(Material.SAND, false);
                }
            });
        }

        // Supprime l'échelle et les blocs de barrier
        if (room.getLadderZone() != null) {
            trackTask(new BukkitRunnable() {
                @Override
                public void run() {
                    room.getLadderZone().forEachBlock(block -> {
                        Block current = block;
                        while (current.getType() == Material.LADDER || current.getType() == Material.BARRIER) {
                            saveBlock(current);
                            current.setType(Material.AIR, false);
                            current = current.getRelative(BlockFace.UP);
                        }
                    });
                }
            }.runTaskLater(Plugin.getInstance(), LADDER_REMOVE_DELAY_TICKS));
        }
    }

    @Override
    protected void onCleanup() {
        this.scheduledBlocks.clear();
    }
}