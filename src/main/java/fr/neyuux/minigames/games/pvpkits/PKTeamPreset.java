package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.teams.GameTeamColor;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.World;

import javax.annotation.Nullable;

/**
 * Les 6 équipes fixes historiques de PvPKits.
 * L'ancienne équipe Noire utilise {@link GameTeamColor#DARK_GRAY} (§8) pour rester lisible en jeu.
 */
@Getter
public enum PKTeamPreset {

    RED(
            GameTeamColor.RED, "Rouge", "Rouge", "§4", "§c",
            58.854, 5.0, -49.787, 0.1f, 2.4f,
            -484.0, 95.5, -266.0, -90f, 0f,
            71.5, -60.5,
            (short) 14
    ),
    BLUE(
            GameTeamColor.BLUE, "Bleu", "Bleue", "§1", "§b",
            58.323, 5.01, -32.289, 179.9f, 1.6f,
            -557.0, 95.5, -198.0, 0f, 0f,
            84.5, -38.5,
            (short) 11
    ),
    GREEN(
            GameTeamColor.GREEN, "Vert", "Verte", "§a", "§2",
            58.323, 5.01, -12.289, 179.9f, 1.6f,
            -298.0, 95.5, -268.0, 90f, 0f,
            71.5, -18.5,
            (short) 5
    ),
    PINK(
            GameTeamColor.LIGHT_PURPLE, "Rose", "Rose", "§d", "§5",
            44.094, 5.01, 27.115, 179.9f, 1.6f,
            -230.0, 95.5, -8.0, 180f, 0f,
            71.5, 58.5,
            (short) 6
    ),
    DARK_GRAY(
            GameTeamColor.DARK_GRAY, "Gris Foncé", "Gris Foncé", "§8", "§7",
            58.323, 5.01, 27.115, 179.9f, 1.6f,
            -232.0, 95.5, -194.0, 0f, 0f,
            71.5, 28.5,
            (short) 7
    ),
    YELLOW(
            GameTeamColor.YELLOW, "Jaune", "Jaune", "§e", "§6",
            58.716, 5.01, 5.266, 179.1f, 1.6f,
            -558.0, 95.5, -12.0, 180f, 0f,
            81.5, 4.5,
            (short) 4
    );

    private final GameTeamColor teamColor;
    private final String displayName;
    private final String adjectiveName;
    private final String primaryColor;
    private final String secondaryColor;
    private final double roomX;
    private final double roomY;
    private final double roomZ;
    private final float roomYaw;
    private final float roomPitch;
    private final double islandX;
    private final double islandY;
    private final double islandZ;
    private final float islandYaw;
    private final float islandPitch;
    private final double kitOriginX;
    private final double kitOriginZ;
    private final short woolData;

    PKTeamPreset(
            GameTeamColor teamColor,
            String displayName,
            String adjectiveName,
            String primaryColor,
            String secondaryColor,
            double roomX, double roomY, double roomZ, float roomYaw, float roomPitch,
            double islandX, double islandY, double islandZ, float islandYaw, float islandPitch,
            double kitOriginX, double kitOriginZ,
            short woolData
    ) {
        this.teamColor = teamColor;
        this.displayName = displayName;
        this.adjectiveName = adjectiveName;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
        this.roomX = roomX;
        this.roomY = roomY;
        this.roomZ = roomZ;
        this.roomYaw = roomYaw;
        this.roomPitch = roomPitch;
        this.islandX = islandX;
        this.islandY = islandY;
        this.islandZ = islandZ;
        this.islandYaw = islandYaw;
        this.islandPitch = islandPitch;
        this.kitOriginX = kitOriginX;
        this.kitOriginZ = kitOriginZ;
        this.woolData = woolData;
    }

    public Location getMainRoomLocation() {
        Location loc = new Location(PvPKitsLocations.getWorld(), roomX, roomY, roomZ, roomYaw, roomPitch);
        if (loc.getWorld() != null && !loc.getChunk().isLoaded()) {
            loc.getChunk().load();
        }
        return loc;
    }

    public Location getIslandSpawnLocation() {
        World world = PvPKitsLocations.getWorld();
        Location loc = new Location(world, islandX, islandY, islandZ, islandYaw, islandPitch);
        if (world != null && !loc.getChunk().isLoaded()) {
            loc.getChunk().load();
        }
        return loc;
    }

    public Location getKitPreviewLocation(int offsetX, int offsetZ) {
        Location loc = new Location(PvPKitsLocations.getWorld(), kitOriginX + offsetX, 5.2, kitOriginZ + offsetZ, 90f, 0f);
        if (loc.getWorld() != null && !loc.getChunk().isLoaded()) {
            loc.getChunk().load();
        }
        return loc;
    }

    @Nullable
    public static PKTeamPreset fromColorCode(String colorCode) {
        if (colorCode == null) return null;
        for (PKTeamPreset preset : values()) {
            if (preset.primaryColor.equals(colorCode) || preset.teamColor.getColor().equals(colorCode)) {
                return preset;
            }
        }
        return null;
    }

    @Nullable
    public static PKTeamPreset fromGameTeamColor(GameTeamColor color) {
        if (color == null) return null;
        for (PKTeamPreset preset : values()) {
            if (preset.teamColor == color) {
                return preset;
            }
        }
        return null;
    }

    @Nullable
    public static PKTeamPreset fromSignLine(String line) {
        if (line == null) return null;
        String trimmed = line.trim();
        if (trimmed.length() >= 2) {
            PKTeamPreset byCode = fromColorCode(trimmed.substring(0, 2));
            if (byCode != null) return byCode;
        }
        String lower = trimmed.toLowerCase();
        if (lower.contains("rouge")) return RED;
        if (lower.contains("bleu")) return BLUE;
        if (lower.contains("vert")) return GREEN;
        if (lower.contains("rose")) return PINK;
        if (lower.contains("noir") || lower.contains("gris")) return DARK_GRAY;
        if (lower.contains("jaune")) return YELLOW;
        return null;
    }

    public static World ensureWorld() {
        return Plugin.getInstance().getOrLoadWorld(PvPKitsLocations.WORLD_NAME);
    }
}
