package fr.neyuux.minigames;

import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import lombok.Getter;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

@Getter
public enum Games {
    NONE("§6§lMinigames", null, Material.BARRIER, DyeColor.ORANGE, "Minigames", 0, 0, 0, 0f, 0f, false),
    DIAMANTS("§a§lDiamants", Diamants.class, Material.DIAMOND, DyeColor.LIME, "Minigames", 1003.5, 113.2, -328.5, 0f, 0f, true),
    PVPKITS("§4§lP§b§lv§4§lP §9§lKits", PvPKits.class, Material.IRON_SWORD, DyeColor.RED, "PvPKits", -6.096, 5.1, -2.486, -89.6f, -0.5f, false);

    private final String prefix;
    private final Class<? extends GameClass> clazz;
    private final Material icon;
    private final DyeColor color;
    private final String worldName;
    private final double spawnX;
    private final double spawnY;
    private final double spawnZ;
    private final float spawnYaw;
    private final float spawnPitch;
    private final boolean hasPodiums;

    Games(
            String prefix,
            Class<? extends GameClass> clazz,
            Material icon,
            DyeColor color,
            String worldName,
            double spawnX,
            double spawnY,
            double spawnZ,
            float spawnYaw,
            float spawnPitch,
            boolean hasPodiums
    ) {
        this.prefix = prefix;
        this.clazz = clazz;
        this.icon = icon;
        this.color = color;
        this.worldName = worldName;
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        this.spawnZ = spawnZ;
        this.spawnYaw = spawnYaw;
        this.spawnPitch = spawnPitch;
        this.hasPodiums = hasPodiums;
    }

    public Location getSpawnLocation() {
        return getSpawnLocation(Plugin.getInstance().getOrLoadWorld(this.worldName));
    }

    public Location getSpawnLocation(World world) {
        return new Location(world, this.spawnX, this.spawnY, this.spawnZ, this.spawnYaw, this.spawnPitch);
    }
}