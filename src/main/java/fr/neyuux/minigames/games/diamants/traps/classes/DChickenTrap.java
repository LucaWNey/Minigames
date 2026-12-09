package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.MobBuilder;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.pathfinders.PathfinderGoalFollowTarget;
import net.minecraft.server.v1_8_R3.EntityChicken;
import net.minecraft.server.v1_8_R3.PathfinderGoal;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftChicken;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class DChickenTrap extends DAbstractFatalTrap {

    private static final int CHICKENS_PER_PLAYER = 4;
    private static final int MIN_CHICKENS = 8;
    private static final double SPAWN_RADIUS = 4.5;
    private static final double CHASE_SPEED = 0.75D;
    private static final double TRIGGER_DISTANCE_SQ = 1.2D;

    private final Set<UUID> primedChickens = new HashSet<>();

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        int count = fatal
                ? Math.max(MIN_CHICKENS, victims.size() * CHICKENS_PER_PLAYER)
                : MIN_CHICKENS;

        center.getWorld().playSound(center, Sound.CHICKEN_IDLE, 1.5f, fatal ? 0.8f : 1.0f);

        for (int i = 0; i < count; i++) {
            Location spawnLoc = LocationUtils.randomOffset(center, 1.5, SPAWN_RADIUS, 0.2);

            Chicken chicken = MobBuilder.of(Chicken.class)
                    .name("§e§lPoulet Explosif", false)
                    .canPickupItems(false)
                    .persistent()
                    .spawn(spawnLoc);

            if (chicken == null) continue;

            if (fatal) {
                injectFollowGoal(chicken, victims);
            }

            trackEntity(chicken);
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
                    if (!(entity instanceof Chicken) || entity.isDead()) continue;
                    if (primedChickens.contains(entity.getUniqueId())) continue;

                    Chicken chicken = (Chicken) entity;
                    Player nearest = LocationUtils.getNearestPlayer(chicken.getLocation(), victims);
                    if (nearest != null && nearest.getLocation().distanceSquared(chicken.getLocation()) <= TRIGGER_DISTANCE_SQ) {
                        primeChicken(chicken);
                    }
                }
            }
        }.runTaskTimer(Plugin.getInstance(), 5L, 2L));
    }

    private void primeChicken(Chicken chicken) {
        this.primedChickens.add(chicken.getUniqueId());

        Location loc = chicken.getLocation();
        loc.getWorld().playSound(loc, Sound.CHICKEN_HURT, 1.2f, 1.6f);
        loc.getWorld().playSound(loc, Sound.FUSE, 1.0f, 1.2f);

        NMSUtils.stopNavigation(chicken);

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (chicken.isDead()) return;

                Location explodeLoc = chicken.getLocation();
                chicken.remove();
                explodeLoc.getWorld().createExplosion(
                        explodeLoc.getX(), explodeLoc.getY(), explodeLoc.getZ(),
                        3.0F, false, false
                );
            }
        }.runTaskLater(Plugin.getInstance(), 20L));
    }

    private void injectFollowGoal(Chicken chicken, List<DPlayer> victims) {
        NMSUtils.addGoal(
                chicken,
                1,
                new PathfinderGoalFollowTarget(
                        NMSUtils.asInsentient(chicken),
                        () -> LocationUtils.getNearestPlayer(chicken.getLocation(), victims),
                        () -> primedChickens.contains(chicken.getUniqueId()),
                        CHASE_SPEED
                )
        );
    }

    @Override
    protected void onCleanup() {
        this.primedChickens.clear();
    }
}