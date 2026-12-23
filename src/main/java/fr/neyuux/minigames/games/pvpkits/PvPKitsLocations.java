package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Centralise toutes les coordonnées fixes de la map dédiée {@code "PvPKits"}.
 */
public final class PvPKitsLocations {

    public static final String WORLD_NAME = Games.PVPKITS.getWorldName();

    private PvPKitsLocations() {
    }

    public static World getWorld() {
        return Plugin.getInstance().getOrLoadWorld(WORLD_NAME);
    }

    public static Location getLobbySpawn() {
        return Games.PVPKITS.getSpawnLocation();
    }

    public static Location getWaitingRoom() {
        return new Location(getWorld(), -1.539, 5.0, -43.465, -89f, 1f);
    }

    /**
     * Les 18 intersections / ponts / centres où apparaissent les Gilets Jaunes de Macron.
     */
    public static List<Location> getGiletsJaunesSpawns() {
        World w = getWorld();
        return Collections.unmodifiableList(Arrays.asList(
                new Location(w, -231.5, 94, -159.5, 180f, 0f), // Pont Noir (Gris Foncé)
                new Location(w, -230.5, 94, -41.5, 0f, 0f),    // Pont Rose
                new Location(w, -233.5, 102, -111.5, 0f, 0f),  // Interm Noir
                new Location(w, -230.5, 102, -89.5, 180f, 0f), // Interm Rose
                new Location(w, -243.5, 102, -102.5, 90f, 0f), // Interm Rose-Noir Centre
                new Location(w, -339.5, 118, -102.5, 90f, 0f), // Centre Rose-Noir

                new Location(w, -449.5, 94, -264.5, 90f, 0f),   // Pont Rouge
                new Location(w, -331.5, 94, -266.5, -90f, 0f),  // Pont Vert
                new Location(w, -401.5, 102, -264.5, -90f, 0f), // Interm Rouge
                new Location(w, -379.5, 102, -266.5, 90f, 0f),  // Interm Vert
                new Location(w, -392.5, 102, -253.5, 180f, 0f), // Interm Rouge-Vert Centre
                new Location(w, -392.5, 118, -157.5, 0f, 0f),   // Centre Rouge-Vert

                new Location(w, -557.5, 94, -163.5, 180f, 0f), // Pont Bleu
                new Location(w, -556.5, 94, -45.5, 0f, 0f),    // Pont Jaune
                new Location(w, -557.5, 102, -115.5, 0f, 0f),  // Interm Bleu
                new Location(w, -556.5, 102, -93.5, 180f, 0f), // Interm Jaune
                new Location(w, -544.5, 102, -102.5, 90f, 0f), // Interm Bleu-Jaune Centre
                new Location(w, -447.5, 120, -102.5, -90f, 0f) // Centre Bleu-Jaune
        ));
    }
}
