package fr.neyuux.minigames;

import fr.neyuux.minigames.games.diamants.Diamants;
import lombok.Getter;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.World;

@Getter
public enum Games {
    NONE("§6§lMinigames", null, Material.BARRIER, DyeColor.ORANGE, 0, 0, 0),
    DIAMANTS("§a§lDiamants", Diamants.class, Material.DIAMOND, DyeColor.LIME, 1003.5, 113.2, -328.5);

    private final String prefix;
    private final Class<? extends GameClass> clazz;
    private final Material icon;
    private final DyeColor color;
    private final double spawnX;
    private final double spawnY;
    private final double spawnZ;

    Games(String prefix, Class<? extends GameClass> clazz, Material icon, DyeColor color, double spawnX, double spawnY, double spawnZ) {
        this.prefix = prefix;
        this.clazz = clazz;
        this.icon = icon;
        this.color = color;
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        this.spawnZ = spawnZ;
    }

    public Location getSpawnLocation(World world) {
        return new Location(world, this.spawnX, this.spawnY, this.spawnZ);
    }
}