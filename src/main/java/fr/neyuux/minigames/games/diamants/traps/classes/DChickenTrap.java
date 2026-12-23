package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.MobBuilder;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.pathfinders.PathfinderGoalFollowTarget;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class DChickenTrap extends DAbstractFatalTrap {

    private static final int INITIAL_CHICKEN_COUNT = 20;
    private static final int CHICKENS_PER_WAVE = 4;
    private static final long SPAWN_INTERVAL_TICKS = 25L; // Toutes les 1.25s

    private static final double CHASE_SPEED = 4D;
    private static final double TRIGGER_DISTANCE_SQ = 3D;
    private static final double EXPLOSION_RADIUS = 3.5D;
    private static final double EXPLOSION_DAMAGE = 7.0D;
    private static final long PRIME_TICKS = 15L;

    private static final int ROOM_X1 = 869, ROOM_Z1 = -102;
    private static final int ROOM_X2 = 772, ROOM_Z2 = -158;

    private final Set<UUID> primedChickens = new HashSet<>();

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        // Vague initiale
        for (int i = 0; i < INITIAL_CHICKEN_COUNT; i++) {
            spawnChicken(center, victims, fatal);
        }

        if (!fatal) return;

        replaceLaddersWithIronBars(room);

        // Apparition continue pendant la calamité
        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (victims.isEmpty()) {
                    cancel();
                    return;
                }

                for (int i = 0; i < CHICKENS_PER_WAVE; i++) {
                    spawnChicken(center, victims, true);
                }
            }
        }.runTaskTimer(Plugin.getInstance(), SPAWN_INTERVAL_TICKS, SPAWN_INTERVAL_TICKS));

        // Détection d'explosion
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

    @Override
    public String getDeathMessage(DPlayer victim, Entity killer) {
        return victim.getTeamColor() + victim.getName() + " §ca explosé §e§lPouler§c.";
    }

    private void spawnChicken(Location center, List<DPlayer> victims, boolean fatal) {
        Location spawnLoc = LocationUtils.randomSafeLocation(
                center.getWorld(), ROOM_X1, ROOM_Z1, ROOM_X2, ROOM_Z2, 9, 40
        );
        if (spawnLoc == null) return;

        Chicken chicken = MobBuilder.of(Chicken.class)
                .name("§e§lPouler", false)
                .canPickupItems(false)
                .persistent()
                .spawn(spawnLoc);

        if (chicken == null) return;

        if (fatal) {
            injectFollowGoal(chicken, victims);
        }

        trackEntity(chicken);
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
                        0.0F, false, false
                );

                double radiusSq = EXPLOSION_RADIUS * EXPLOSION_RADIUS;

                for (Entity nearby : explodeLoc.getWorld().getNearbyEntities(explodeLoc, EXPLOSION_RADIUS, EXPLOSION_RADIUS, EXPLOSION_RADIUS)) {
                    if (!(nearby instanceof Player)) continue;
                    Player target = (Player) nearby;
                    if (target.getLocation().distanceSquared(explodeLoc) > radiusSq) continue;

                    target.damage(EXPLOSION_DAMAGE);
                    Vector kb = target.getLocation().toVector().subtract(explodeLoc.toVector()).setY(0.4).normalize().multiply(0.6);
                    target.setVelocity(kb);
                }
            }
        }.runTaskLater(Plugin.getInstance(), PRIME_TICKS));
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