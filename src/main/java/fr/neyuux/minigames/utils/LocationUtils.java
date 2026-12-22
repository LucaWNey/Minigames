package fr.neyuux.minigames.utils;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.Collection;

public final class LocationUtils {

    private LocationUtils() {
    }

    public static Location of(World world, double x, double y, double z) {
        return new Location(world, x, y, z);
    }

    public static Location of(World world, double x, double y, double z, float yaw, float pitch) {
        return new Location(world, x, y, z, yaw, pitch);
    }

    public static boolean isSameBlock(Location a, Location b) {
        if (a == null || b == null || a.getWorld() == null || !a.getWorld().equals(b.getWorld())) {
            return false;
        }
        return a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }

    public static Location randomOffset(Location center, double minRadius, double maxRadius, double yOffset) {
        double angle = Plugin.RANDOM.nextDouble() * Math.PI * 2;
        double dist = minRadius + Plugin.RANDOM.nextDouble() * Math.max(0, maxRadius - minRadius);
        return center.clone().add(Math.cos(angle) * dist, yOffset, Math.sin(angle) * dist);
    }

    public static Player getNearestPlayer(Location origin, Collection<? extends GamePlayer> candidates) {
        if (origin == null || origin.getWorld() == null || candidates == null) return null;

        Player nearest = null;
        double minDistSq = Double.MAX_VALUE;

        for (GamePlayer gp : candidates) {
            Player p = gp.getPlayer();
            if (p == null || !p.isOnline() || !p.getWorld().equals(origin.getWorld())) continue;

            double distSq = p.getLocation().distanceSquared(origin);
            if (distSq < minDistSq) {
                minDistSq = distSq;
                nearest = p;
            }
        }
        return nearest;
    }

    public static Location randomSafeLocation(World world, int x1, int z1, int x2, int z2, int minY, int maxY) {
        if (world == null) return null;

        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);

        for (int attempt = 0; attempt < 40; attempt++) {
            int x = minX + Plugin.RANDOM.nextInt(maxX - minX + 1);
            int z = minZ + Plugin.RANDOM.nextInt(maxZ - minZ + 1);

            for (int y = maxY; y >= minY; y--) {
                Block ground = world.getBlockAt(x, y - 1, z);
                Block feet = world.getBlockAt(x, y, z);
                Block head = world.getBlockAt(x, y + 1, z);

                if (ground.getType().isSolid()
                        && feet.getType() == Material.AIR
                        && head.getType() == Material.AIR) {
                    return new Location(world, x + 0.5, y, z + 0.5);
                }
            }
        }
        return null;
    }

    public static org.bukkit.util.Vector rotateY(org.bukkit.util.Vector v, double degrees) {
        double rad = Math.toRadians(degrees);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new org.bukkit.util.Vector(v.getX() * cos - v.getZ() * sin, 0, v.getX() * sin + v.getZ() * cos);
    }
}