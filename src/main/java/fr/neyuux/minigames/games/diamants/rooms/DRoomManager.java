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
    private final Map<DangerCard.DangerCardType, DRoom> safeDangerRooms = new EnumMap<>(DangerCard.DangerCardType.class);
    private final Map<DangerCard.DangerCardType, DRoom> fatalDangerRooms = new EnumMap<>(DangerCard.DangerCardType.class);

    public DRoomManager() {
        World world = Plugin.getInstance().getWorld();

        // Salle Podium (coordonnées temporaires)
        this.podiumSpawn = LocationUtils.of(world, 0.5, 65, -50.5, 0, 0);
        this.podiumFirst = LocationUtils.of(world, 0.5, 67, -42.5, 180, 0);
        this.podiumSecond = LocationUtils.of(world, -2.5, 66, -42.5, 180, 0);
        this.podiumThird = LocationUtils.of(world, 3.5, 65.5, -42.5, 180, 0);

        // Entrée du temple (cas spécial : pas d'échelle pour rentrer)
        this.entranceRoom = DRoom.builder()
                .id("entrance")
                .title("§6§lEntrée du Temple")
                .subtitle("§7Préparez-vous à descendre...")
                .arriveSound(Sound.DOOR_OPEN)
                .spawn(LocationUtils.of(world, 0.5, 65, 0.5, 0, 0))
                .trapdoorZone(Zone.radius(LocationUtils.of(world, 0.5, 65, 5.5, 0, 0), 2.5))
                .build();

        // Salle Diamants (coordonnées temporaires)
        this.diamondsRoom = DRoom.builder()
                .id("diamonds")
                .title("§b§lSalle aux Diamants")
                .subtitle("§7Partagez le butin !")
                .arriveSound(Sound.ORB_PICKUP)
                .soundPitch(1.2f)
                .spawn(LocationUtils.of(world, 50.5, 65, 0.5, 0, 0))
                .trapdoorZone(Zone.radius(LocationUtils.of(world, 50.5, 65, 5.5, 0, 0), 2.5))
                .ladderZone(Zone.radius(LocationUtils.of(world, 50.5, 65, -4.5, 0, 0), 2.5))
                .chestLocation(LocationUtils.of(world, 52, 65, 0, 0, 0))
                .build();

        // Salle Trésor (coordonnées temporaires)
        this.treasureRoom = DRoom.builder()
                .id("treasure")
                .title("§6§lSalle du Trésor")
                .subtitle("§eUne relique repose ici...")
                .arriveSound(Sound.CHEST_OPEN)
                .spawn(LocationUtils.of(world, 100.5, 65, 0.5, 0, 0))
                .trapdoorZone(Zone.radius(LocationUtils.of(world, 100.5, 65, 5.5, 0, 0), 2.5))
                .ladderZone(Zone.radius(LocationUtils.of(world, 100.5, 65, -4.5, 0, 0), 2.5))
                .chestLocation(LocationUtils.of(world, 100, 65, 2, 0, 0))
                .build();

        // Salles de Dangers (1 normale + 1 éliminatoire par type)
        registerDangerRooms(world, DangerCard.DangerCardType.ARAIGNEE, "Araignée", Sound.SPIDER_IDLE, 150);
        registerDangerRooms(world, DangerCard.DangerCardType.DERZEK, "Derzek", Sound.ENDERDRAGON_GROWL, 200);
        registerDangerRooms(world, DangerCard.DangerCardType.POULET, "Poulet", Sound.CHICKEN_HURT, 250);
        registerDangerRooms(world, DangerCard.DangerCardType.TNT_RUN, "TNT Run", Sound.FUSE, 300);
        registerDangerRooms(world, DangerCard.DangerCardType.BACKROOM, "Backroom", Sound.AMBIENCE_CAVE, 350);
    }

    private void registerDangerRooms(World world, DangerCard.DangerCardType type, String displayName, Sound sound, double baseX) {
        // 1re rencontre : salle non mortelle
        safeDangerRooms.put(type, DRoom.builder()
                .id("danger_safe_" + type.name().toLowerCase())
                .title("§e§lDanger : " + displayName)
                .subtitle("§7Vous y échappez de justesse...")
                .arriveSound(sound)
                .spawn(LocationUtils.of(world, baseX + 0.5, 65, 0.5, 0, 0))
                .trapdoorZone(Zone.radius(LocationUtils.of(world, baseX + 0.5, 65, 5.5, 0, 0), 2.5))
                .ladderZone(Zone.radius(LocationUtils.of(world, baseX + 0.5, 65, -4.5, 0, 0), 2.5))
                .fatal(false)
                .build());

        // 2e rencontre : salle éliminatoire (dégâts autorisés, pas de choix possible)
        fatalDangerRooms.put(type, DRoom.builder()
                .id("danger_fatal_" + type.name().toLowerCase())
                .title("§c§lCALAMITÉ : " + displayName)
                .subtitle("§4Fuyez... si vous le pouvez !")
                .arriveSound(sound)
                .soundPitch(0.7f)
                .spawn(LocationUtils.of(world, baseX + 0.5, 65, 50.5, 0, 0))
                .fatal(true)
                .build());
    }

    public DRoom getRoomForCard(Card card, boolean isFatalDanger) {
        if (card instanceof DiamondsCard) {
            return diamondsRoom;
        }
        if (card instanceof TreasureCard) {
            return treasureRoom;
        }
        if (card instanceof DangerCard) {
            DangerCard.DangerCardType type = ((DangerCard) card).getType();
            return isFatalDanger ? fatalDangerRooms.get(type) : safeDangerRooms.get(type);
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

        for (Map.Entry<DangerCard.DangerCardType, DRoom> e : safeDangerRooms.entrySet()) {
            map.put("safe_" + e.getKey().name().toLowerCase(), e.getValue().getSpawn());
        }
        for (Map.Entry<DangerCard.DangerCardType, DRoom> e : fatalDangerRooms.entrySet()) {
            map.put("fatal_" + e.getKey().name().toLowerCase(), e.getValue().getSpawn());
        }
        return map;
    }
}