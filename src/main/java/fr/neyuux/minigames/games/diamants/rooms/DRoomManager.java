package fr.neyuux.minigames.games.diamants.rooms;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.Zone;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Getter
public class DRoomManager {

    private final DRoom entranceRoom;
    private final DRoom diamondsRoom;
    private final DRoom treasureRoom;
    private final Location podiumSpawn;
    private final Location podiumFirst;
    private final Location podiumSecond;
    private final Location podiumThird;
    private final Map<DangerCard.DangerCardType, DRoom> dangerRooms = new EnumMap<>(DangerCard.DangerCardType.class);

    public DRoomManager() {
        World world = Plugin.getInstance().getWorld();

        // Salle Podium (coordonnées temporaires)
        this.podiumSpawn = LocationUtils.of(world, 1017.0, 113.2, -352.0, 180, 0);
        this.podiumFirst = LocationUtils.of(world, 1017.0, 116.2, -360.0, 0, 0);
        this.podiumSecond = LocationUtils.of(world, 1019, 115.2, -360.0, 0, 0);
        this.podiumThird = LocationUtils.of(world, 1015.0, 114.2, -360.1, 0, 0);

        // Entrée du temple (cas spécial : pas d'échelle pour rentrer)
        this.entranceRoom = DRoom.builder()
                .id("entrance")
                .title("§6§lEntrée du Temple")
                .subtitle("§7Préparez-vous à descendre...")
                .arriveSound(Sound.DOOR_OPEN)
                .spawn(LocationUtils.of(world, 1039.66, 113.1, -323.0, -134, 6))
                .trapdoorZone(Zone.cuboid(world, 1043, 112, -331, 1047, 116, -327))
                .build();

        // Salle Diamants (coordonnées temporaires)
        this.diamondsRoom = DRoom.builder()
                .id("diamonds")
                .title("§b§lSalle aux Diamants")
                .subtitle("§7Partagez le butin !")
                .arriveSound(Sound.ORB_PICKUP)
                .soundPitch(1.2f)
                .spawn(LocationUtils.of(world, 795.452, 47.0, 19.2, -180, 90))
                .trapdoorZone(Zone.radius(LocationUtils.of(world, 805.5, 5, 24.5, 0, 90), 7))
                .ladderZone(Zone.radius(LocationUtils.of(world, 795.5, 12, 19.5, 0, 0), 5))
                .chestLocation(LocationUtils.of(world, 806, 12, 3, 0, 0))
                .build();

        // Salle Trésor (coordonnées temporaires)
        this.treasureRoom = DRoom.builder()
                .id("treasure")
                .title("§6§lSalle du Trésor")
                .subtitle("§eUne relique repose ici...")
                .arriveSound(Sound.CHEST_OPEN)
                .spawn(LocationUtils.of(world, 1221.3, 49.9, -319.5, 90, 90))
                .trapdoorZone(Zone.radius(LocationUtils.of(world, 1207, 23, -314.5, 0, 0), 5))
                .ladderZone(Zone.radius(LocationUtils.of(world, 1221.5, 23, -320.5, 0, 0), 6))
                .chestLocation(LocationUtils.of(world, 1214, 24, -306, 0, 0))
                .build();


        registerDangerRoom(DangerCard.DangerCardType.ARAIGNEE, "Araignée", Sound.FUSE,
                LocationUtils.of(world, 1443.5, 72, 118.155, 180, 90),
                Zone.radius(LocationUtils.of(world, 1456, 16, 113.5, 0, 0), 5), // zone trappes
                Zone.radius(LocationUtils.of(world, 1443.5, 15, 119.5, 0, 0), 5)  // zone échelle + barriers
        );
        registerDangerRoom(DangerCard.DangerCardType.DERZERK, "Derzerk", Sound.FUSE,
                LocationUtils.of(world, 998.5, 28.1, 328.923, -180, 70),
                Zone.radius(LocationUtils.of(world, 998.5, 17, 278, 0, 0), 8), // zone trappes
                Zone.radius(LocationUtils.of(world, 998.5, 17, 329.5, 0, 0), 8)  // zone échelle + barriers
        );
        registerDangerRoom(DangerCard.DangerCardType.POULET, "Poulet", Sound.FUSE,
                LocationUtils.of(world, 825.5, 45.2, -121.85, 180, 90),
                Zone.radius(LocationUtils.of(world, 835.5, 5, -117.5, 0, 0), 7), // zone trappes
                Zone.radius(LocationUtils.of(world, 825.5, 12, -122.5, 0, 0), 5)  // zone échelle + barriers
        );
        registerDangerRoom(DangerCard.DangerCardType.TNT_RUN, "TNT Run", Sound.FUSE,
                LocationUtils.of(world, 939.477, 28.2, -265.526, -90, 90),
                Zone.radius(LocationUtils.of(world, 945, 2, -265.5, 0, 0), 3), // zone trappes
                Zone.radius(LocationUtils.of(world, 939.5, 2, -266.5, 0, 0), 3)  // zone échelle + barriers
        );
        registerDangerRoom(DangerCard.DangerCardType.BACKROOM, "Backroom", Sound.FUSE,
                LocationUtils.of(world, 1443.5, 72, 118.155, 180, 90),
                Zone.radius(LocationUtils.of(world, 1456, 16, 113.5, 0, 0), 5), // zone trappes
                Zone.radius(LocationUtils.of(world, 1443.5, 15, 119.5, 0, 0), 5)  // zone échelle + barriers
        );
    }

    private void registerDangerRoom(DangerCard.DangerCardType type, String displayName, Sound sound,
                                    Location spawn, Zone trapdoorZone, Zone ladderZone) {
        dangerRooms.put(type, DRoom.builder()
                .id("danger_" + type.name().toLowerCase())
                .title("§c§lDanger : " + displayName)
                .subtitle("§7Vous y échappez de justesse...")
                .arriveSound(sound)
                .spawn(spawn)
                .trapdoorZone(trapdoorZone)
                .ladderZone(ladderZone)
                .build());
    }

    public DRoom getRoomForCard(Card card, boolean isFatalDanger) {
        if (card instanceof DiamondsCard) return diamondsRoom;
        if (card instanceof TreasureCard) return treasureRoom;
        if (card instanceof DangerCard) {
            return dangerRooms.get(((DangerCard) card).getCardType());
        }
        return entranceRoom;
    }

    public Map<String, Location> getTeleportLocations() {
        Map<String, Location> map = new LinkedHashMap<>();
        map.put("entrance", entranceRoom.getSpawn());
        map.put("diamonds", diamondsRoom.getSpawn());
        map.put("treasure", treasureRoom.getSpawn());
        map.put("podium", podiumSpawn);
        map.put("podium_1", podiumFirst);
        map.put("podium_2", podiumSecond);
        map.put("podium_3", podiumThird);

        for (Map.Entry<DangerCard.DangerCardType, DRoom> e : dangerRooms.entrySet()) {
            map.put("danger_" + e.getKey().name().toLowerCase(), e.getValue().getSpawn());
        }
        return map;
    }
}