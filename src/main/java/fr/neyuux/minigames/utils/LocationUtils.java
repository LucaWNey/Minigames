package fr.neyuux.minigames.utils;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import org.bukkit.Location;
import org.bukkit.World;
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
}