package fr.neyuux.minigames.utils;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Objects;
import java.util.function.Consumer;

public class Zone {

    private final World world;
    private final boolean isRadius;

    // Mode cuboïde
    private final double minX, minY, minZ;
    private final double maxX, maxY, maxZ;

    // Mode rayon
    private final Location center;
    private final double radiusSquared;

    private Zone(World world, double x1, double y1, double z1, double x2, double y2, double z2) {
        this.world = world;
        this.isRadius = false;
        this.minX = Math.min(x1, x2);
        this.minY = Math.min(y1, y2);
        this.minZ = Math.min(z1, z2);
        this.maxX = Math.max(x1, x2);
        this.maxY = Math.max(y1, y2);
        this.maxZ = Math.max(z1, z2);
        this.center = null;
        this.radiusSquared = 0;
    }

    private Zone(Location center, double radius) {
        Objects.requireNonNull(center, "center");
        this.world = center.getWorld();
        this.isRadius = true;
        this.center = center.clone();
        this.radiusSquared = radius * radius;
        this.minX = this.minY = this.minZ = 0;
        this.maxX = this.maxY = this.maxZ = 0;
    }

    public static Zone cuboid(World world, double x1, double y1, double z1, double x2, double y2, double z2) {
        return new Zone(world, x1, y1, z1, x2, y2, z2);
    }

    public static Zone radius(Location center, double radius) {
        return new Zone(center, radius);
    }

    public boolean contains(Location loc) {
        if (loc == null || loc.getWorld() == null || !loc.getWorld().equals(this.world)) {
            return false;
        }

        if (this.isRadius) {
            return loc.distanceSquared(this.center) <= this.radiusSquared;
        }

        return loc.getX() >= minX && loc.getX() <= maxX
                && loc.getY() >= minY && loc.getY() <= maxY
                && loc.getZ() >= minZ && loc.getZ() <= maxZ;
    }

    public void forEachBlock(Consumer<Block> action) {
        if (this.world == null) return;

        int xMin, yMin, zMin, xMax, yMax, zMax;
        if (this.isRadius && this.center != null) {
            int r = (int) Math.ceil(Math.sqrt(this.radiusSquared));
            xMin = center.getBlockX() - r;
            yMin = center.getBlockY() - r;
            zMin = center.getBlockZ() - r;
            xMax = center.getBlockX() + r;
            yMax = center.getBlockY() + r;
            zMax = center.getBlockZ() + r;
        } else {
            xMin = (int) Math.floor(minX);
            yMin = (int) Math.floor(minY);
            zMin = (int) Math.floor(minZ);
            xMax = (int) Math.floor(maxX);
            yMax = (int) Math.floor(maxY);
            zMax = (int) Math.floor(maxZ);
        }

        for (int x = xMin; x <= xMax; x++) {
            for (int y = yMin; y <= yMax; y++) {
                for (int z = zMin; z <= zMax; z++) {
                    Block block = this.world.getBlockAt(x, y, z);
                    if (!this.isRadius || contains(block.getLocation().add(0.5, 0.5, 0.5))) {
                        action.accept(block);
                    }
                }
            }
        }
    }

    public Location getCenterLocation() {
        if (this.world == null) return null;

        if (this.isRadius) {
            return this.center != null ? this.center.clone() : null;
        }

        return new Location(
                this.world,
                (minX + maxX) / 2.0,
                (minY + maxY) / 2.0,
                (minZ + maxZ) / 2.0
        );
    }
}