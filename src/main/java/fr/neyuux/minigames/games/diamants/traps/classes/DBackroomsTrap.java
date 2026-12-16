package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.MobBuilder;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public class DBackroomsTrap extends DAbstractFatalTrap {

    private static final long START_DELAY_TICKS = 130L;
    private static final long ATTACK_INTERVAL_TICKS = 100L;
    private static final long REVEAL_DELAY_TICKS = 20L;
    private static final long HIT_DELAY_TICKS = 12L;
    private static final double ATTACK_DAMAGE = 10.0;

    private Enderman stalker;
    private final Set<UUID> affectedPlayers = new HashSet<>();

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        for (DPlayer dp : victims) {
            Player player = dp.getPlayer();
            if (player != null && player.isOnline()) {
                this.affectedPlayers.add(player.getUniqueId());
                if (player.hasPotionEffect(PotionEffectType.NIGHT_VISION)) {
                    player.removePotionEffect(PotionEffectType.NIGHT_VISION);
                }
                player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, Integer.MAX_VALUE, 1, false, false), true);
                trackEffect(player, PotionEffectType.BLINDNESS);
            }
        }

        center.getWorld().playSound(center, Sound.AMBIENCE_CAVE, 1.5f, 0.7f);

        if (!fatal) return;

        replaceLaddersWithIronBars(room);

        Location hideSpot = LocationUtils.randomOffset(center, 6.0, 9.0, 0.2);
        this.stalker = MobBuilder.of(Enderman.class)
                .name("§8§lL'Entité", false)
                .canPickupItems(false)
                .persistent()
                .spawn(hideSpot);

        if (this.stalker == null) return;
        NMSUtils.setNoAI(this.stalker, true);
        trackEntity(this.stalker);
        hideFromAll();

        //  recache 1 tick après le spawn serveur
        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                hideFromAll();
            }
        }.runTaskLater(Plugin.getInstance(), 1L));

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (stalker == null || stalker.isDead() || victims.isEmpty()) {
                    cancel();
                    return;
                }
                performAttackCycle(center, victims);
            }
        }.runTaskTimer(Plugin.getInstance(), START_DELAY_TICKS, ATTACK_INTERVAL_TICKS));
    }

    @Override
    public String getDeathMessage(DPlayer victim, Entity killer) {
        return victim.getTeamColor() + victim.getName() + " §ca été attrapé par §8§lL'Entité §c!";
    }

    private void performAttackCycle(Location roomCenter, List<DPlayer> victims) {
        List<DPlayer> alive = new ArrayList<>(victims);
        if (alive.isEmpty()) return;

        DPlayer targetDp = alive.get(Plugin.RANDOM.nextInt(alive.size()));
        Player target = targetDp.getPlayer();
        if (target == null || !target.isOnline()) return;

        // Place l'Enderman devant ou derrière la victime
        Location ambushLoc = getAmbushLocation(target);
        this.stalker.teleport(ambushLoc);

        // Cache pour tous, puis révèle à ~50% des autres joueurs (jamais à la victime au début)
        hideFromAll();
        List<Player> others = new ArrayList<>();
        for (DPlayer dp : alive) {
            Player p = dp.getPlayer();
            if (p != null && p.isOnline() && !p.equals(target)) {
                others.add(p);
            }
        }

        int visibleCount = (others.size() + 1) / 2;
        for (int i = 0; i < visibleCount && !others.isEmpty(); i++) {
            Player viewer = others.remove(Plugin.RANDOM.nextInt(others.size()));
            NMSUtils.showLivingEntity(viewer, this.stalker);
        }

        // Au dernier moment : la victime voit l'Enderman
        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (stalker == null || stalker.isDead() || !target.isOnline() || !victims.contains(targetDp)) {
                    return;
                }

                // Recale légèrement devant/derrière si la victime a bougé
                stalker.teleport(getAmbushLocation(target));
                NMSUtils.showLivingEntity(target, stalker);
                target.playSound(target.getLocation(), Sound.ENDERMAN_SCREAM, 1.2f, 0.6f);

                // Coup 0.4s après l'apparition
                trackTask(new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (stalker == null || stalker.isDead()) return;

                        if (target.isOnline() && victims.contains(targetDp)) {
                            target.damage(ATTACK_DAMAGE);
                            target.playSound(target.getLocation(), Sound.ENDERMAN_HIT, 1.2f, 0.8f);
                        }

                        // Disparaît et se téléporte loin jusqu'au prochain cycle
                        hideFromAll();
                        stalker.teleport(LocationUtils.randomOffset(roomCenter, 6.0, 9.0, 0.2));
                    }
                }.runTaskLater(Plugin.getInstance(), HIT_DELAY_TICKS));
            }
        }.runTaskLater(Plugin.getInstance(), REVEAL_DELAY_TICKS));
    }

    private Location getAmbushLocation(Player target) {
        Location loc = target.getLocation().clone();
        Vector dir = loc.getDirection().setY(0);

        if (dir.lengthSquared() < 0.0001) {
            double yawRad = Math.toRadians(loc.getYaw());
            dir = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad));
        } else {
            dir.normalize();
        }

        double distance = Plugin.RANDOM.nextBoolean() ? 1.8 : -1.8;
        Location ambush = loc.add(dir.multiply(distance));

        Vector lookAtVictim = target.getLocation().toVector().subtract(ambush.toVector());
        if (lookAtVictim.lengthSquared() > 0.0001) {
            ambush.setDirection(lookAtVictim);
        }
        return ambush;
    }

    private void hideFromAll() {
        if (this.stalker == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            NMSUtils.hideEntity(p, this.stalker);
        }
    }

    @Override
    protected void onCleanup() {
        Set<UUID> toRestore = new HashSet<>(this.affectedPlayers);
        for (Player online : Bukkit.getOnlinePlayers()) {
            toRestore.add(online.getUniqueId());
        }
        for (UUID uuid : toRestore) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false), true);
            }
        }
        this.affectedPlayers.clear();
        this.stalker = null;
    }
}