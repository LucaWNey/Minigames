package fr.neyuux.minigames.games.diamants.traps.classes;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.DAbstractFatalTrap;
import fr.neyuux.minigames.utils.LocationUtils;
import fr.neyuux.minigames.utils.NPC;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.List;

public class DDerzekTrap extends DAbstractFatalTrap {

    private static final long CAGE_BREAK_DELAY_TICKS = 40L;
    private static final double MOVE_SPEED = 0.36;
    private static final double ATTACK_RANGE_SQ = 6.25;
    private static final double ATTACK_DAMAGE = 9.0;
    private static final int ATTACK_COOLDOWN_TICKS = 10;

    private static final String SKIN_VALUE = "ewogICJ0aW1lc3RhbXAiIDogMTc5Njg0NDkyNTQ0NCwKICAicHJvZmlsZUlkIiA6ICJkNzVkMWYxZTNjZDQ0MTI4OGI0YTQ0MTA1MzlhMDBmOCIsCiAgInByb2ZpbGVOYW1lIiA6ICJEZXJ6ZWtfIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlL2M4ZGM5MmRlMzM5ODRjMjE5NmY2N2QyYjI2NjgwYjJhZjA3OTcxNjE3NDRhM2ZhMjExNTZmZThhNjU3ZTYyNjUiLAogICAgICAibWV0YWRhdGEiIDogewogICAgICAgICJtb2RlbCIgOiAic2xpbSIKICAgICAgfQogICAgfSwKICAgICJDQVBFIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS9jYjQwYTkyZTMyYjU3ZmQ3MzJhMDBmYzMyNWU3YWZiMDBhN2NhNzQ5MzZhZDUwZDhlODYwMTUyZTQ4MmNmYmRlIgogICAgfQogIH0KfQ==";
    private static final String SKIN_SIGNATURE = "nbVPSL9V19q50wQtW2z3FRuqQWNxWN7TRPbkOomCJsO1W5W+osOLC+UhWuPcp36DcopXNUn2ksNVYZUsa9z5MxYAPJXvFXYkzvJMykYQiEyubpEzyJeTABZ1C8lXIt9dVuco7IRyaHsEKU/bl5KrjCBINDMzmX+1VwdpyzFpFW0Tce/zrMd+4iqPeSjVw6Ss4h5d1wj/twsRbCMZg096NxjhKOk5rDoNK2IaDxcbzNPp48cegIfhB/TwzDCVrjOzRuUKw5nCTtiFshj6eY/Mk5UJ6EJf28q3WqzYAjKoiLCiRiSmIOJ63Hm0OtXm6y7XwhQni8itYH3S4uek0glysvepCBbYjKOTMuTGDRAoIm8RfS86jElyTCnNAB+64i1rPWE5Wnr2vbyurok4CZt9272VjK/YAzhpDC7xIRWcKf3jTaukdJA8GIkb/y/Nl775W345MIWH7vKq8VQAGKwM5JJK41TqWctFejs+8ZVDf3ySQQIoATZpUCnFZ11arl4jX8T1F69I8K97nEXR+D9CfGH4O6GlmPYpsrPSUZxRuVcsF2i9SW4v0EN9sX9LAm9ERKcaAAW6WVW8Niq7+PWsbcPVQU8d5G0U2cnvDfKa9Y1pRCc1Xc0+nKdwzzE0gQGtP8KBBNVTNaWdKrbzoDlMq0Bn9oZjUhALITbWcMGPWFw=";

    private NPC derzekNpc;

    @Override
    public void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        Location center = room.getSpawn();
        if (center == null || center.getWorld() == null) return;

        Location cageCenter = center.clone().add(0, 0, 5);
        cageCenter.setYaw(180f);
        cageCenter.setPitch(0f);

        this.derzekNpc = new NPC("Derzek_", cageCenter)
                .setEquipment(NPC.SLOT_HAND, enchanted(Material.DIAMOND_SWORD, Enchantment.DAMAGE_ALL, 5))
                .setEquipment(NPC.SLOT_BOOTS, enchanted(Material.DIAMOND_BOOTS, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setEquipment(NPC.SLOT_LEGGINGS, enchanted(Material.DIAMOND_LEGGINGS, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setEquipment(NPC.SLOT_CHESTPLATE, enchanted(Material.DIAMOND_CHESTPLATE, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setEquipment(NPC.SLOT_HELMET, enchanted(Material.DIAMOND_HELMET, Enchantment.PROTECTION_ENVIRONMENTAL, 4))
                .setSkin(SKIN_VALUE, SKIN_SIGNATURE)
                .spawn();

        if (!fatal) return;

        trackTask(new BukkitRunnable() {
            @Override
            public void run() {
                breakCage(cageCenter);
                startChaseLoop(victims);
            }
        }.runTaskLater(Plugin.getInstance(), CAGE_BREAK_DELAY_TICKS));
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

            @Override
            public void run() {
                if (derzekNpc == null || victims.isEmpty()) {
                    cancel();
                    return;
                }

                ticksSinceLastAttack += 2;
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
                    Vector step = new Vector(dx, 0, dz).normalize().multiply(MOVE_SPEED);
                    Location next = npcLoc.clone().add(step);

                    boolean feetBlocked = next.getBlock().getType().isSolid();
                    boolean headBlocked = next.clone().add(0, 1, 0).getBlock().getType().isSolid();

                    if (feetBlocked && !headBlocked) {
                        // Marche d'1 bloc : il monte
                        next.add(0, 1, 0);
                        npcLoc.setX(next.getX());
                        npcLoc.setY(next.getY());
                        npcLoc.setZ(next.getZ());
                    } else if (!feetBlocked && !headBlocked) {
                        // Passage libre : gravité simple si dans le vide
                        if (!next.clone().add(0, -0.5, 0).getBlock().getType().isSolid()) {
                            next.add(0, -0.5, 0);
                        }
                        npcLoc.setX(next.getX());
                        npcLoc.setY(next.getY());
                        npcLoc.setZ(next.getZ());
                    }
                    // Sinon (mur de 2+ blocs) : on ne met pas à jour X/Y/Z
                }

                derzekNpc.teleport(npcLoc);

                if (distSq <= ATTACK_RANGE_SQ && ticksSinceLastAttack >= ATTACK_COOLDOWN_TICKS) {
                    ticksSinceLastAttack = 0;
                    derzekNpc.swingArm();
                    target.damage(ATTACK_DAMAGE);
                    Vector kb = target.getLocation().toVector().subtract(npcLoc.toVector()).normalize().multiply(0.45).setY(0.25);
                    target.setVelocity(kb);
                }
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, 2L));
    }

    @Override
    protected void onCleanup() {
        if (this.derzekNpc != null) {
            this.derzekNpc.destroy();
            this.derzekNpc = null;
        }
    }
}