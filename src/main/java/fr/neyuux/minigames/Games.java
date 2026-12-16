package fr.neyuux.minigames;

import fr.neyuux.minigames.games.diamants.Diamants;
import lombok.Getter;
import org.bukkit.Material;

@Getter
public enum Games {
    NONE("§6§lMinigames", null, Material.BARRIER, 0, 0, 0),
    DIAMANTS("§a§lDiamants", Diamants.class, Material.DIAMOND, 1003.5, 113.2, -328.5);

    private final String prefix;
    private final Class<? extends GameClass> clazz;
    private final Material icon;
    private final double spawnX;
    private final double spawnY;
    private final double spawnZ;

    Games(String prefix, Class<? extends GameClass> clazz, Material icon, double spawnX, double spawnY, double spawnZ) {
        this.prefix = prefix;
        this.clazz = clazz;
        this.icon = icon;
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        this.spawnZ = spawnZ;
    }
}