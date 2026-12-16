package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.MobBuilder;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.CaveSpider;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Spider;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.List;

public class DSpiderTrap extends DAbstractFatalTrap {

    private static final int INITIAL_SPIDER_COUNT = 30;
    private static final int SPIDERS_PER_WAVE = 4;
    private static final long SPAWN_INTERVAL_TICKS = 30L; // Toutes les 1.5s

    private static final int ROOM_X1 = 1377, ROOM_Z1 = -2;
    private static final int ROOM_X2 = 1506, ROOM_Z2 = 142;
    private static final int ROOM_MAX_Y = 37;

    private static final String[] SPIDER_NAMES = {
            "§4§lAraignée gros",
            "§c§lAraignée gueur",
            "§4§lAnthony",
            "§c§lAnothygger",
            "§4§lMygale",
            "§c§lMygalegger",
            "§4§lTarentule qui t'encule",
            "§c§lTarentule bulle",
            "§e§lLoxosceles rufescens",
            "§a§lTriceratops",
            "§d§lMandyy"
    };

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        // Vague initiale
        for (int i = 0; i < INITIAL_SPIDER_COUNT; i++) {
            spawnSpider(center, victims, fatal, i);
        }

        if (!fatal) return;

        replaceLaddersWithIronBars(room);

        // Apparition continue pendant la calamité
        trackTask(new BukkitRunnable() {
            private int spawnedIndex = INITIAL_SPIDER_COUNT;

            @Override
            public void run() {
                if (victims.isEmpty()) {
                    cancel();
                    return;
                }

                for (int i = 0; i < SPIDERS_PER_WAVE; i++) {
                    spawnSpider(center, victims, true, spawnedIndex++);
                }
            }
        }.runTaskTimer(Plugin.getInstance(), SPAWN_INTERVAL_TICKS, SPAWN_INTERVAL_TICKS));

        // Ciblage continu
        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (victims.isEmpty()) {
                    cancel();
                    return;
                }

                for (Entity entity : spawnedEntities) {
                    if (!(entity instanceof Spider) || entity.isDead()) continue;

                    Spider spider = (Spider) entity;
                    Player nearest = LocationUtils.getNearestPlayer(spider.getLocation(), victims);
                    if (nearest != null) {
                        spider.setTarget(nearest);
                    }
                }
            }
        }.runTaskTimer(Plugin.getInstance(), 10L, 10L));
    }

    @Override
    public String getDeathMessage(DPlayer victim, Entity killer) {
        if (killer != null && killer.getCustomName() != null) {
            return victim.getTeamColor() + victim.getName() + " §ca été dévoré par " + killer.getCustomName() + " §c!";
        }
        return victim.getTeamColor() + victim.getName() + " §ca été dévoré par une araignée !";
    }

    private void spawnSpider(Location center, List<DPlayer> victims, boolean fatal, int index) {
        Location spawnLoc = LocationUtils.randomSafeLocation(
                center.getWorld(), ROOM_X1, ROOM_Z1, ROOM_X2, ROOM_Z2, 4, ROOM_MAX_Y
        );
        if (spawnLoc == null) return;

        Class<? extends Spider> spiderClass = (index % 3 == 0) ? CaveSpider.class : Spider.class;

        String randomName = SPIDER_NAMES[Plugin.RANDOM.nextInt(SPIDER_NAMES.length)];

        MobBuilder<? extends Spider> builder = MobBuilder.of(spiderClass)
                .name(randomName, false)
                .canPickupItems(false)
                .persistent();

        if (fatal) {
            builder.effect(PotionEffectType.SPEED, 1)
                    .effect(PotionEffectType.INCREASE_DAMAGE, 2)
                    .effect(PotionEffectType.DAMAGE_RESISTANCE, 1)
                    .target(LocationUtils.getNearestPlayer(spawnLoc, victims));
        }

        trackEntity(builder.spawn(spawnLoc));
    }
}