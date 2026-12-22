package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.NPC;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class DDerzekTrap extends DAbstractFatalTrap {

    private static final long CAGE_BREAK_DELAY_TICKS = 50L;
    private static final double MOVE_SPEED = 0.6D;
    private static final double SPEED_MULTIPLIER_PER_SECOND = 1.01;
    private static final double ATTACK_RANGE_SQ = 7.2;
    private static final double ATTACK_DAMAGE = 10.0;
    private static final int ATTACK_COOLDOWN_TICKS = 10;
    private static final double HITBOX_RADIUS = 0.35;

    private static final String SKIN_VALUE = "ewogICJ0aW1lc3RhbXAiIDogMTc5Njg0NDkyNTQ0NCwKICAicHJvZmlsZUlkIiA6ICJkNzVkMWYxZTNjZDQ0MTI4OGI0YTQ0MTA1MzlhMDBmOCIsCiAgInByb2ZpbGVOYW1lIiA6ICJEZXJ6ZWtfIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlL2M4ZGM5MmRlMzM5ODRjMjE5NmY2N2QyYjI2NjgwYjJhZjA3OTcxNjE3NDRhM2ZhMjExNTZmZThhNjU3ZTYyNjUiLAogICAgICAibWV0YWRhdGEiIDogewogICAgICAgICJtb2RlbCIgOiAic2xpbSIKICAgICAgfQogICAgfSwKICAgICJDQVBFIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS9jYjQwYTkyZTMyYjU3ZmQ3MzJhMDBmYzMyNWU3YWZiMDBhN2NhNzQ5MzZhZDUwZDhlODYwMTUyZTQ4MmNmYmRlIgogICAgfQogIH0KfQ==";
    private static final String SKIN_SIGNATURE = "nbVPSL9V19q50wQtW2z3FRuqQWNxWN7TRPbkOomCJsO1W5W+osOLC+UhWuPcp36DcopXNUn2ksNVYZUsa9z5MxYAPJXvFXYkzvJMykYQiEyubpEzyJeTABZ1C8lXIt9dVuco7IRyaHsEKU/bl5KrjCBINDMzmX+1VwdpyzFpFW0Tce/zrMd+4iqPeSjVw6Ss4h5d1wj/twsRbCMZg096NxjhKOk5rDoNK2IaDxcbzNPp48cegIfhB/TwzDCVrjOzRuUKw5nCTtiFshj6eY/Mk5UJ6EJf28q3WqzYAjKoiLCiRiSmIOJ63Hm0OtXm6y7XwhQni8itYH3S4uek0glysvepCBbYjKOTMuTGDRAoIm8RfS86jElyTCnNAB+64i1rPWE5Wnr2vbyurok4CZt9272VjK/YAzhpDC7xIRWcKf3jTaukdJA8GIkb/y/Nl775W345MIWH7vKq8VQAGKwM5JJK41TqWctFejs+8ZVDf3ySQQIoATZpUCnFZ11arl4jX8T1F69I8K97nEXR+D9CfGH4O6GlmPYpsrPSUZxRuVcsF2i9SW4v0EN9sX9LAm9ERKcaAAW6WVW8Niq7+PWsbcPVQU8d5G0U2cnvDfKa9Y1pRCc1Xc0+nKdwzzE0gQGtP8KBBNVTNaWdKrbzoDlMq0Bn9oZjUhALITbWcMGPWFw=";

    private NPC derzekNpc;

    private final Set<UUID> givenRods = new HashSet<>();
    private long lastHitTime = 0L;

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {

        Location cageCenter = LocationUtils.of(room.getSpawn().getWorld(), 998.5, 18.0, 292.5, 0, 0);

        this.derzekNpc = new NPC("Derzerk_", cageCenter)
                .setEquipment(NPC.SLOT_HAND, enchanted(Material.DIAMOND_SWORD, Enchantment.DAMAGE_ALL, 5))
                .setEquipment(NPC.SLOT_BOOTS, enchanted(Material.DIAMOND_BOOTS, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setEquipment(NPC.SLOT_LEGGINGS, enchanted(Material.DIAMOND_LEGGINGS, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setEquipment(NPC.SLOT_CHESTPLATE, enchanted(Material.DIAMOND_CHESTPLATE, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setEquipment(NPC.SLOT_HELMET, enchanted(Material.DIAMOND_HELMET, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setSkin(SKIN_VALUE, SKIN_SIGNATURE);

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (derzekNpc != null) {
                    derzekNpc.spawn();
                }
            }
        }.runTaskLater(Plugin.getInstance(), 2L));

        if (!fatal) return;

        replaceLaddersWithIronBars(room);

        for (DPlayer dp : victims) {
            Player p = dp.getPlayer();
            if (p != null && p.isOnline()) {
                p.getInventory().setItem(0, new CustomItemStack(Material.FISHING_ROD, 1)
                        .setDisplayName("§b§lCanne à Pêche")
                        .setUnbreakable(true)
                        .build());
                p.updateInventory();
                this.givenRods.add(p.getUniqueId());
            }
        }

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                breakCage(cageCenter);
                startChaseLoop(victims);
                startHookDetectionLoop(victims);
            }
        }.runTaskLater(Plugin.getInstance(), CAGE_BREAK_DELAY_TICKS));
    }

    @Override
    public String getDeathMessage(DPlayer victim, Entity killer) {
        String color = victim.getTeamColor() != null ? victim.getTeamColor() : "§f";
        return color + victim.getName() + " §ca été découpé par §bDerzerk_ §c!";
    }

    @Override
    public void showTo(Player player) {
        if (this.derzekNpc != null) {
            this.derzekNpc.showTo(player);
        }
    }

    private ItemStack enchanted(Material material, Enchantment enchant, int level) {
        ItemStack item = new ItemStack(material);
        item.addUnsafeEnchantment(enchant, level);
        return item;
    }

    private void breakCage(Location center) {
        center.getWorld().playSound(center, Sound.ZOMBIE_WOODBREAK, 1.5f, 0.8f);
        center.getWorld().playSound(center, Sound.ENDERDRAGON_GROWL, 1.2f, 1.0f);

        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= 3; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Block block = center.clone().add(dx, dy, dz).getBlock();
                    if (isCageMaterial(block.getType())) {
                        saveBlock(block);
                        block.getWorld().playEffect(block.getLocation(), Effect.STEP_SOUND, block.getType());
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    private void startHookDetectionLoop(List<DPlayer> victims) {
        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (derzekNpc == null) {
                    cancel();
                    return;
                }

                Location center = derzekNpc.getLocation().clone().add(0, 1.0, 0);
                for (Entity nearby : center.getWorld().getNearbyEntities(center, 1.3, 1.5, 1.3)) {
                    if (nearby instanceof FishHook) {
                        FishHook hook = (FishHook) nearby;
                        if (hook.getShooter() instanceof Player) {
                            Player shooter = (Player) hook.getShooter();
                            boolean isVictim = victims.stream().anyMatch(dp -> dp.getPlayerUuid().equals(shooter.getUniqueId()));
                            if (isVictim && hitByPlayer(shooter, 1.8)) {
                                hook.remove();
                            }
                            break;
                        }
                    }
                }
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, 1L));
    }

    private boolean isCageMaterial(Material type) {
        return type == Material.IRON_FENCE
                || type == Material.GLASS
                || type == Material.STAINED_GLASS
                || type == Material.THIN_GLASS
                || type == Material.STAINED_GLASS_PANE;
    }

    private void startChaseLoop(List<DPlayer> victims) {
        trackTask(new BukkitRunnable() {
            private int ticksSinceLastAttack = ATTACK_COOLDOWN_TICKS;
            private int elapsedTicks = 0;
            private double currentSpeed = MOVE_SPEED;
            private int detourTicks = 0;
            private double detourAngle = 0;

            @Override
            public void run() {
                if (derzekNpc == null || victims.isEmpty()) {
                    cancel();
                    return;
                }

                ticksSinceLastAttack += 2;
                elapsedTicks += 2;
                if (elapsedTicks % 20 == 0) {
                    currentSpeed *= SPEED_MULTIPLIER_PER_SECOND;
                }

                Location npcLoc = derzekNpc.getLocation();
                Player target = LocationUtils.getNearestPlayer(npcLoc, victims);
                if (target == null) return;

                Location targetLoc = target.getLocation();
                double dx = targetLoc.getX() - npcLoc.getX();
                double dy = targetLoc.getY() - npcLoc.getY();
                double dz = targetLoc.getZ() - npcLoc.getZ();
                double distSq = dx * dx + dy * dy + dz * dz;

                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
                npcLoc.setYaw(yaw);
                npcLoc.setPitch(pitch);

                if (distSq > 1.5 && (dx * dx + dz * dz) > 0.0001) {
                    Vector baseDir = new Vector(dx, 0, dz).normalize();
                    Location next = null;

                    if (detourTicks > 0) {
                        detourTicks--;
                        next = tryMove(npcLoc, rotateY(baseDir, detourAngle), currentSpeed);
                        if (next == null) detourTicks = 0;
                    }

                    if (next == null) {
                        next = tryMove(npcLoc, baseDir, currentSpeed);
                    }

                    if (next == null) {
                        double[] angles = {45, -45, 90, -90, 135, -135};
                        for (double deg : angles) {
                            next = tryMove(npcLoc, rotateY(baseDir, deg), currentSpeed);
                            if (next != null) {
                                detourAngle = deg;
                                detourTicks = 6;
                                break;
                            }
                        }
                    }

                    if (next != null) {
                        npcLoc.setX(next.getX());
                        npcLoc.setY(next.getY());
                        npcLoc.setZ(next.getZ());
                    }
                }

                derzekNpc.teleport(npcLoc);

                if (distSq <= ATTACK_RANGE_SQ && ticksSinceLastAttack >= ATTACK_COOLDOWN_TICKS) {
                    ticksSinceLastAttack = 0;
                    derzekNpc.swingArm();
                    target.damage(ATTACK_DAMAGE);
                    if (target.isOnline() && target.getGameMode() != GameMode.SPECTATOR) {
                        Vector diff = target.getLocation().toVector().subtract(npcLoc.toVector());
                        Vector kb = (diff.lengthSquared() > 0.0001)
                                ? diff.normalize().multiply(0.85).setY(0.38)
                                : new Vector(0, 0.38, 0);
                        target.setVelocity(kb);
                    }
                }
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, 2L));
    }

    private Vector rotateY(Vector v, double degrees) {
        double rad = Math.toRadians(degrees);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vector(v.getX() * cos - v.getZ() * sin, 0, v.getX() * sin + v.getZ() * cos);
    }

    private Location tryMove(Location origin, Vector unitDir) {
        return tryMove(origin, unitDir, MOVE_SPEED);
    }

    private Location tryMove(Location origin, Vector unitDir, double speed) {
        Location next = origin.clone().add(unitDir.clone().multiply(speed));

        boolean feetBlocked = isAreaBlocked(next, 0.1);
        boolean bodyBlocked = isAreaBlocked(next, 1.0);
        boolean headBlocked = isAreaBlocked(next, 1.75);

        if (!feetBlocked && !bodyBlocked && !headBlocked) {
            if (!isAreaBlocked(next, -0.15)) {
                next.add(0, -0.5, 0);
                if (isAreaBlocked(next, 0.0)) {
                    next.setY(Math.floor(next.getY()) + 1.0);
                }
            }
            return next;
        }

        if (feetBlocked && !bodyBlocked && !headBlocked && !isAreaBlocked(next, 2.0)) {
            next.setY(Math.floor(next.getY()) + 1.0);
            return next;
        }

        return null;
    }

    public void handlePlayerPunch(Player attacker) {
        if (this.derzekNpc == null) return;

        Location eye = attacker.getEyeLocation();
        Location npcCenter = this.derzekNpc.getLocation().clone().add(0, 1.0, 0);
        if (!eye.getWorld().equals(npcCenter.getWorld())) return;

        Vector toNpc = npcCenter.toVector().subtract(eye.toVector());
        if (toNpc.lengthSquared() > 16.0) return; // Portée max : 4 blocs

        // Vérifie que le joueur vise bien Derzek
        if (eye.getDirection().normalize().dot(toNpc.normalize()) >= 0.85) {
            hitByPlayer(attacker, 5);
        }
    }

    private boolean hitByPlayer(Player attacker, double strength) {
        if (this.derzekNpc == null) return false;
        long now = System.currentTimeMillis();
        if (now - this.lastHitTime < 350L) return false;
        this.lastHitTime = now;

        Location npcLoc = this.derzekNpc.getLocation();
        Vector pushDir = npcLoc.toVector().subtract(attacker.getLocation().toVector()).setY(0);
        if (pushDir.lengthSquared() < 0.0001) return false;
        pushDir.normalize();

        Location pushed = npcLoc.clone();
        int steps = Math.max(1, (int) Math.round(strength / MOVE_SPEED));
        for (int i = 0; i < steps; i++) {
            Location next = tryMove(pushed, pushDir);
            if (next == null) break;
            pushed.setX(next.getX());
            pushed.setY(next.getY());
            pushed.setZ(next.getZ());
        }

        this.derzekNpc.teleport(pushed);
        this.derzekNpc.playHurtAnimation();
        return true;
    }

    private boolean isAreaBlocked(Location loc, double yOffset) {
        double y = loc.getY() + yOffset;
        for (double dx : new double[]{-HITBOX_RADIUS, HITBOX_RADIUS}) {
            for (double dz : new double[]{-HITBOX_RADIUS, HITBOX_RADIUS}) {
                Block block = loc.getWorld().getBlockAt(
                        (int) Math.floor(loc.getX() + dx),
                        (int) Math.floor(y),
                        (int) Math.floor(loc.getZ() + dz)
                );
                if (block.getType().isSolid()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected void onCleanup() {
        if (this.derzekNpc != null) {
            this.derzekNpc.destroy();
            this.derzekNpc = null;
        }
        for (UUID uuid : this.givenRods) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                ItemStack[] contents = p.getInventory().getContents();
                for (int i = 0; i < contents.length; i++) {
                    ItemStack item = contents[i];
                    if (item != null && item.getType() == Material.FISHING_ROD) {
                        p.getInventory().setItem(i, null);
                    }
                }
                p.updateInventory();
            }
        }
        this.givenRods.clear();
    }
}