package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PKTeam;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.utils.NMSUtils;
import net.minecraft.server.v1_8_R3.EnumParticle;
import net.minecraft.server.v1_8_R3.PacketPlayOutWorldParticles;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Kit Toad avec refonte complète de la CS « Nuage Toxique » :
 * pose un nuage de particules de rayon 4 blocs pendant 12s autour de Toad,
 * appliquant Wither II aux ennemis à l'intérieur (maintenu tant qu'ils y sont + 4s en sortant).
 */
public class ToadKit extends Kit {

    public static final double CLOUD_RADIUS = 4.0;
    public static final double CLOUD_RADIUS_SQUARED = CLOUD_RADIUS * CLOUD_RADIUS;
    public static final int CLOUD_DURATION_SECONDS = 12;
    public static final int WITHER_LINGER_TICKS = 20 * 4;
    private static final int CLOUD_PERIOD_TICKS = 5;
    private static final int TOTAL_CLOUD_TICKS = (CLOUD_DURATION_SECONDS * 20) / CLOUD_PERIOD_TICKS;
    private static final long HIT_NOTIFY_COOLDOWN_MS = 4500L;

    private BukkitTask cloudTask;
    private boolean passiveRegenApplied = false;
    private final Map<UUID, Long> lastCloudNotifyMs = new HashMap<>();

    public ToadKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.TOAD;
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        Color toadGreen = Color.fromBGR(0x335625);

        inv.setHelmet(PvPKitsItemFactory.armor(
                Material.LEATHER_HELMET, "§2Casque " + getType().getDisplayName(), toadGreen,
                Enchantment.DURABILITY, 1,
                Enchantment.THORNS, 6,
                Enchantment.PROTECTION_ENVIRONMENTAL, 6
        ));
        inv.setChestplate(PvPKitsItemFactory.armor(
                Material.IRON_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));
        inv.setLeggings(PvPKitsItemFactory.armor(
                Material.IRON_LEGGINGS, "§bPantalon " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));
        inv.setBoots(PvPKitsItemFactory.armor(
                Material.IRON_BOOTS, "§aBottes " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));

        inv.addItem(
                PvPKitsItemFactory.item(
                        Material.DIAMOND_SWORD, 1, (short) 0,
                        "§4Épée " + getType().getDisplayName(), null, false,
                        Enchantment.DAMAGE_ALL, 1
                ),
                PvPKitsItemFactory.potion(
                        PotionType.POISON, PotionEffectType.POISON, 20 * 33, 0,
                        true, (short) 0, "§2Poison §833s"
                ),
                PvPKitsItemFactory.potion(
                        PotionType.WEAKNESS, PotionEffectType.WITHER, 20 * 20, 0,
                        true, (short) 0, "§8Wither §820s"
                ),
                PvPKitsItemFactory.armor(
                        Material.LEATHER_HELMET, "§2Casque " + getType().getDisplayName(), toadGreen,
                        Enchantment.DURABILITY, 1,
                        Enchantment.THORNS, 6,
                        Enchantment.PROTECTION_ENVIRONMENTAL, 6
                )
        );
    }

    @Override
    public void onSecondTick(Player player) {
        PKTeam team = owner.getPKTeam();
        boolean nearAlly = false;
        if (team != null && team.getAlivePlayers().size() >= 2) {
            Location myLoc = player.getLocation();
            for (PKPlayer ally : team.getAlivePlayers()) {
                if (ally.equals(owner)) continue;
                Player allyPlayer = ally.getPlayer();
                if (allyPlayer == null || !allyPlayer.getWorld().equals(myLoc.getWorld())) continue;
                if (allyPlayer.getLocation().distanceSquared(myLoc) <= 9.0) {
                    nearAlly = true;
                    break;
                }
            }
        }

        if (nearAlly) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0, true, false), true);
            passiveRegenApplied = true;
        } else if (passiveRegenApplied) {
            PotionEffect current = findEffect(player, PotionEffectType.REGENERATION);
            if (current != null && current.getAmplifier() == 0 && current.getDuration() <= 60) {
                player.removePotionEffect(PotionEffectType.REGENERATION);
            }
            passiveRegenApplied = false;
        }
    }

    @Override
    public boolean activateCS(Player player) {
        cleanupCloud();
        final Location center = player.getLocation().clone();
        final World world = center.getWorld();
        if (world == null) return false;

        this.lastCloudNotifyMs.clear();
        world.playSound(center, Sound.HORSE_BREATHE, 2.0f, 0.7f);

        this.cloudTask = new BukkitRunnable() {
            private int tickCount = 0;

            @Override
            public void run() {
                if (!game.isRunning() || tickCount >= TOTAL_CLOUD_TICKS) {
                    cleanupCloud();
                    return;
                }

                spawnCloudParticles(center);
                applyCloudEffect(center);

                if (tickCount % 4 == 0) {
                    int remaining = CLOUD_DURATION_SECONDS - (tickCount / 4);
                    if (player.isOnline()) {
                        NMSUtils.sendActionBar(player, Plugin.getPrefix()
                                + "§fFin de " + getType().getSpecialAbilityName() + " §fdans §a§l" + remaining + "§fs !");
                    }
                }
                tickCount++;
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, CLOUD_PERIOD_TICKS);

        return true;
    }

    private void spawnCloudParticles(Location center) {
        World world = center.getWorld();
        if (world == null) return;

        for (int i = 0; i < 36; i++) {
            double angle = Plugin.RANDOM.nextDouble() * Math.PI * 2.0;
            double r = Math.sqrt(Plugin.RANDOM.nextDouble()) * CLOUD_RADIUS;
            double x = center.getX() + Math.cos(angle) * r;
            double z = center.getZ() + Math.sin(angle) * r;
            double y = center.getY() + 0.15 + Plugin.RANDOM.nextDouble() * 2.4;

            PacketPlayOutWorldParticles spellPacket = new PacketPlayOutWorldParticles(
                    EnumParticle.SPELL_MOB, true,
                    (float) x, (float) y, (float) z,
                    0.22f, 0.75f, 0.18f, 1.0f, 0
            );
            for (Player viewer : world.getPlayers()) {
                if (viewer.getLocation().distanceSquared(center) <= 48.0 * 48.0) {
                    NMSUtils.sendPacket(viewer, spellPacket);
                }
            }

            if (i % 3 == 0) {
                PacketPlayOutWorldParticles smokePacket = new PacketPlayOutWorldParticles(
                        EnumParticle.SMOKE_NORMAL, true,
                        (float) x, (float) y, (float) z,
                        0.15f, 0.15f, 0.15f, 0.01f, 2
                );
                for (Player viewer : world.getPlayers()) {
                    if (viewer.getLocation().distanceSquared(center) <= 48.0 * 48.0) {
                        NMSUtils.sendPacket(viewer, smokePacket);
                    }
                }
            }
        }
    }

    private void applyCloudEffect(Location center) {
        long now = System.currentTimeMillis();
        for (PKPlayer target : game.getAlivePlayers()) {
            if (target.isSameTeam(owner) || target.equals(owner)) continue;

            Player targetPlayer = target.getPlayer();
            if (targetPlayer == null || !targetPlayer.getWorld().equals(center.getWorld())) continue;

            Location loc = targetPlayer.getLocation();
            if (isInsideCloud(loc.getX() - center.getX(), loc.getY() - center.getY(), loc.getZ() - center.getZ(), CLOUD_RADIUS)) {
                targetPlayer.addPotionEffect(
                        new PotionEffect(PotionEffectType.WITHER, WITHER_LINGER_TICKS, 1, true, true),
                        true
                );
                target.recordAttributedHit(owner.getPlayerUuid(), "nuage toxique");

                Long lastNotify = lastCloudNotifyMs.get(target.getPlayerUuid());
                if (lastNotify == null || now - lastNotify > HIT_NOTIFY_COOLDOWN_MS) {
                    lastCloudNotifyMs.put(target.getPlayerUuid(), now);
                    Player ownerPlayer = owner.getPlayer();
                    if (ownerPlayer != null && ownerPlayer.isOnline()) {
                        ownerPlayer.sendMessage(Plugin.getPrefix() + targetPlayer.getDisplayName() + " §2est dans votre nuage toxique !");
                        ownerPlayer.playSound(ownerPlayer.getLocation(), Sound.DRINK, 1.0f, 1.0f);
                    }
                    targetPlayer.playSound(targetPlayer.getLocation(), Sound.HORSE_BREATHE, 1.0f, 1.0f);
                }
            }
        }
    }

    /**
     * Test géométrique pur d'appartenance à la sphère du nuage toxique (testable unitairement).
     */
    public static boolean isInsideCloud(double dx, double dy, double dz, double radius) {
        return (dx * dx + dy * dy + dz * dz) <= (radius * radius);
    }

    private PotionEffect findEffect(Player player, PotionEffectType type) {
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect.getType().equals(type)) {
                return effect;
            }
        }
        return null;
    }

    private void cleanupCloud() {
        if (this.cloudTask != null) {
            this.cloudTask.cancel();
            this.cloudTask = null;
        }
        this.lastCloudNotifyMs.clear();
    }

    @Override
    public void cleanup() {
        cleanupCloud();
    }
}
