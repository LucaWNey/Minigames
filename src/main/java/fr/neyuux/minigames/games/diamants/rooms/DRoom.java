package fr.neyuux.minigames.games.diamants.rooms;

import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.Zone;
import lombok.Builder;
import lombok.Getter;
import lombok.Singular;
import org.bukkit.Location;
import org.bukkit.Sound;

import javax.annotation.Nullable;
import java.util.List;

@Getter
@Builder
public class DRoom {

    private final String id;
    private final String title;
    private final String subtitle;

    @Nullable
    private final Sound arriveSound;

    @Builder.Default
    private final float soundPitch = 1.0f;

    private final Location spawn;

    @Nullable
    private final Zone trapdoorZone;

    @Nullable
    private final Zone ladderZone;

    @Singular
    private final List<Location> chestLocations;

    /**
     * Si true les dégâts sont autorisés dans cette salle
     */
    @Builder.Default
    private final boolean fatal = false;

    public boolean isInTrapdoorZone(Location loc) {
        return trapdoorZone != null && trapdoorZone.contains(loc);
    }

    public boolean isInLadderZone(Location loc) {
        return ladderZone != null && ladderZone.contains(loc);
    }

    public boolean isChestLocation(Location blockLoc) {
        if (blockLoc == null || chestLocations == null) return false;
        return chestLocations.stream().anyMatch(chestLoc -> LocationUtils.isSameBlock(chestLoc, blockLoc));
    }
}