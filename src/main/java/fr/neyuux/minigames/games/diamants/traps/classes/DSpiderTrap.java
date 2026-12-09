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

    private static final int SPIDERS_PER_PLAYER = 3;
    private static final int MIN_SPIDERS = 6;
    private static final double SPAWN_RADIUS = 4.0;

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        int count = fatal
                ? Math.max(MIN_SPIDERS, victims.size() * SPIDERS_PER_PLAYER)
                : MIN_SPIDERS;

        center.getWorld().playSound(center, Sound.SPIDER_IDLE, 1.5f, fatal ? 0.7f : 1.0f);

        for (int i = 0; i < count; i++) {
            Location spawnLoc = LocationUtils.randomOffset(center, 1.5, SPAWN_RADIUS, 0.2);
            Class<? extends Spider> spiderClass = (i % 3 == 0) ? CaveSpider.class : Spider.class;

            MobBuilder<? extends Spider> builder = MobBuilder.of(spiderClass)
                    .name("§4§lAraignée du Temple", false)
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

        if (!fatal) return;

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
}