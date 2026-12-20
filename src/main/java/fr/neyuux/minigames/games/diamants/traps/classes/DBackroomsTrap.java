package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import fr.neyuux.minigames.utils.PacketEnderman;
import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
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
    private static final long REVEAL_DELAY_TICKS = 30L;
    private static final long HIT_DELAY_TICKS = 12L;
    private static final double ATTACK_DAMAGE = 10.0;

    private PacketEnderman stalker;
    private UUID hiddenVictimUuid = null;
    private boolean ambushActive = false;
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

        this.stalker = new PacketEnderman(center, "§8§lL'Entité");

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (stalker == null || victims.isEmpty()) {
                    cancel();
                    return;
                }
                performAttackCycle(expedition, victims);
            }
        }.runTaskTimer(Plugin.getInstance(), START_DELAY_TICKS, ATTACK_INTERVAL_TICKS));
    }

    @Override
    public String getDeathMessage(DPlayer victim, Entity killer) {
        return victim.getTeamColor() + victim.getName() + " §ca été attrapé par §8§lL'Entité §c!";
    }

    @Override
    public void showTo(Player player) {
        if (this.stalker != null && this.ambushActive
                && player != null && !player.getUniqueId().equals(this.hiddenVictimUuid)) {
            this.stalker.showTo(player);
        }
    }

    private void performAttackCycle(Expedition expedition, List<DPlayer> victims) {
        List<DPlayer> alive = new ArrayList<>();
        Set<UUID> aliveUuids = new HashSet<>();
        for (DPlayer dp : victims) {
            Player p = dp.getPlayer();
            if (p != null && p.isOnline() && p.getGameMode() != GameMode.SPECTATOR) {
                alive.add(dp);
                aliveUuids.add(p.getUniqueId());
            }
        }
        if (alive.isEmpty()) return;

        DPlayer targetDp = alive.get(Plugin.RANDOM.nextInt(alive.size()));
        Player target = targetDp.getPlayer();
        if (target == null || !target.isOnline()) return;

        // Place l'Enderman dans le dos de la victime (sans mur)
        this.stalker.hideFromAll();
        this.stalker.setScreaming(false);
        this.stalker.setLocation(findAmbushLocation(target, false));
        this.hiddenVictimUuid = target.getUniqueId();
        this.ambushActive = true;

        // Révèle à ~50% des autres explorateurs en lice (jamais à la victime au début)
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
            this.stalker.showTo(viewer);
        }

        // Révèle aussi à tous les spectateurs en ligne pour qu'ils suivent la traque
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(target) && !aliveUuids.contains(online.getUniqueId())) {
                this.stalker.showTo(online);
            }
        }

        // Au dernier moment : l'Entité apparaît devant la victime en criant
        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (stalker == null || !target.isOnline() || !victims.contains(targetDp)) {
                    ambushActive = false;
                    hiddenVictimUuid = null;
                    if (stalker != null) {
                        stalker.hideFromAll();
                    }
                    return;
                }

                hiddenVictimUuid = null;
                stalker.setLocation(findAmbushLocation(target, true));
                stalker.setScreaming(true);
                stalker.showTo(target);
                target.getWorld().playSound(target.getLocation(), Sound.ENDERMAN_SCREAM, 1.2f, 0.6f);

                // Coup après l'apparition
                trackTask(new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (stalker == null) return;

                        if (target.isOnline() && victims.contains(targetDp)) {
                            stalker.swingArm();
                            target.getWorld().playSound(target.getLocation(), Sound.ENDERMAN_HIT, 1.2f, 0.8f);
                            if (target.getNoDamageTicks() > 0) {
                                target.setNoDamageTicks(0);
                            }
                            target.damage(ATTACK_DAMAGE);
                            if (expedition == null || expedition.getPhase() != Expedition.ExpeditionPhase.FATAL_TRAP) {
                                target.playEffect(EntityEffect.HURT);
                            }
                        }

                        ambushActive = false;
                        stalker.setScreaming(false);
                        stalker.hideFromAll();
                    }
                }.runTaskLater(Plugin.getInstance(), HIT_DELAY_TICKS));
            }
        }.runTaskLater(Plugin.getInstance(), REVEAL_DELAY_TICKS));
    }

    private Location findAmbushLocation(Player target, boolean mustBeInFront) {
        Location targetLoc = target.getLocation().clone();
        double yawRad = Math.toRadians(targetLoc.getYaw());
        Vector forward = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad));

        List<Vector> candidates = new ArrayList<>();
        if (mustBeInFront) {
            candidates.add(forward.clone().multiply(1.8));
            candidates.add(forward.clone().multiply(1.4));
            candidates.add(forward.clone().multiply(1.0));
            candidates.add(rotateY(forward, 45).multiply(1.4));
            candidates.add(rotateY(forward, -45).multiply(1.4));
            candidates.add(rotateY(forward, 90).multiply(1.4));
            candidates.add(rotateY(forward, -90).multiply(1.4));
        } else {
            candidates.add(forward.clone().multiply(-1.8));
            candidates.add(forward.clone().multiply(-1.3));
            candidates.add(rotateY(forward, 90).multiply(1.6));
            candidates.add(rotateY(forward, -90).multiply(1.6));
            candidates.add(forward.clone().multiply(1.8));
        }

        Location chosen = null;
        for (Vector offset : candidates) {
            Location candidate = targetLoc.clone().add(offset);
            if (isSpaceClear(candidate)) {
                chosen = candidate;
                break;
            }
        }

        if (chosen == null) {
            double fallbackDist = mustBeInFront ? 0.9 : -1.3;
            chosen = targetLoc.clone().add(forward.clone().multiply(fallbackDist));
        }

        Vector lookAtVictim = targetLoc.toVector().subtract(chosen.toVector()).setY(0);
        if (lookAtVictim.lengthSquared() > 0.0001) {
            chosen.setDirection(lookAtVictim);
        }
        return chosen;
    }

    private boolean isSpaceClear(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        return !loc.getBlock().getType().isSolid()
                && !loc.clone().add(0, 1, 0).getBlock().getType().isSolid()
                && !loc.clone().add(0, 2, 0).getBlock().getType().isSolid();
    }

    private Vector rotateY(Vector v, double degrees) {
        double rad = Math.toRadians(degrees);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vector(v.getX() * cos - v.getZ() * sin, 0, v.getX() * sin + v.getZ() * cos);
    }

    @Override
    protected void onCleanup() {
        this.ambushActive = false;
        this.hiddenVictimUuid = null;
        if (this.stalker != null) {
            this.stalker.destroy();
            this.stalker = null;
        }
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
    }
}