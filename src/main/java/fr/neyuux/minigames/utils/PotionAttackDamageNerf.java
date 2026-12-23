package fr.neyuux.minigames.utils;

import net.minecraft.server.v1_8_R3.AttributeModifier;
import net.minecraft.server.v1_8_R3.GenericAttributes;
import net.minecraft.server.v1_8_R3.MinecraftKey;
import net.minecraft.server.v1_8_R3.MobEffectAttackDamage;
import net.minecraft.server.v1_8_R3.MobEffectList;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.v1_8_R3.potion.CraftPotionEffectType;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Patch NMS v1_8_R3 permettant d'ajuster dynamiquement le bonus de dégâts de l'effet Force
 * (exprimé en pourcentage bonus par niveau : 130% en vanilla 1.8).
 * Compatible Java 8 à Java 21 (PandaSpigot) via {@link Unsafe}.
 */
public final class PotionAttackDamageNerf extends MobEffectAttackDamage {

    public static final double VANILLA_BONUS_PERCENT = 130.0D;
    private static final int STRENGTH_ID = 5;
    private static final String STRENGTH_UUID = "648D7064-6A60-4F59-8ABE-C2C23A6DD7A9";

    private static volatile boolean installed = false;
    private static volatile double bonusPercentPerLevel = VANILLA_BONUS_PERCENT;

    public PotionAttackDamageNerf(int id, MinecraftKey key, boolean isBadEffect, int color) {
        super(id, key, isBadEffect, color);
    }

    @Override
    public double a(int amplifier, AttributeModifier modifier) {
        if (this.id == STRENGTH_ID) {
            return computeBonusMultiplier(amplifier, bonusPercentPerLevel);
        }
        return super.a(amplifier, modifier);
    }

    /**
     * Calcule le multiplicateur de bonus de dégâts pour un amplificateur Bukkit/NMS (0 = Force I).
     */
    public static double computeBonusMultiplier(int amplifier, double bonusPercent) {
        double safePercent = Math.max(0.0D, bonusPercent);
        return (safePercent / 100.0D) * (amplifier + 1);
    }

    public static double getBonusPercentPerLevel() {
        return bonusPercentPerLevel;
    }

    public static boolean isInstalled() {
        return installed;
    }

    /**
     * Installe le patch une seule fois au démarrage du plugin.
     */
    @SuppressWarnings("unchecked")
    public static void install(Logger logger) throws ReflectiveOperationException {
        if (installed) return;

        Field acceptingNewField = PotionEffectType.class.getDeclaredField("acceptingNew");
        acceptingNewField.setAccessible(true);
        Field byIdField = PotionEffectType.class.getDeclaredField("byId");
        byIdField.setAccessible(true);
        Field byNameField = PotionEffectType.class.getDeclaredField("byName");
        byNameField.setAccessible(true);

        boolean previousAcceptingNew = acceptingNewField.getBoolean(null);
        acceptingNewField.setBoolean(null, true);
        try {
            PotionEffectType[] byId = (PotionEffectType[]) byIdField.get(null);
            Map<String, PotionEffectType> byName = (Map<String, PotionEffectType>) byNameField.get(null);

            byName.remove("increase_damage");
            byId[STRENGTH_ID] = null;

            MobEffectList customStrength = new PotionAttackDamageNerf(
                    STRENGTH_ID,
                    new MinecraftKey("strength"),
                    false,
                    9643043
            ).c("potion.damageBoost").a(GenericAttributes.ATTACK_DAMAGE, STRENGTH_UUID, 2.5D, 2);

            setStaticFinalField(MobEffectList.class.getDeclaredField("INCREASE_DAMAGE"), customStrength);
            PotionEffectType.registerPotionEffectType(new CraftPotionEffectType(customStrength));
            installed = true;
            if (logger != null) {
                logger.info("[NMS] Patch dynamique de la Force installé (défaut : +" + VANILLA_BONUS_PERCENT + "% par niveau).");
            }
        } finally {
            acceptingNewField.setBoolean(null, previousAcceptingNew);
        }
    }

    /**
     * Définit le bonus de dégâts en pourcentage par niveau (ex: 25.0 => +25% Force I, +50% Force II)
     * et rafraîchit immédiatement les effets de Force actifs sur les joueurs connectés.
     */
    public static void setBonusPercentPerLevel(double percent) {
        bonusPercentPerLevel = Math.max(0.0D, Math.min(260.0D, percent));
        if (!installed) return;

        for (Player player : Bukkit.getOnlinePlayers()) {
            refreshActiveStrength(player);
        }
    }

    /**
     * Restaure la valeur vanilla 1.8 (+130% par niveau).
     */
    public static void reset() {
        setBonusPercentPerLevel(VANILLA_BONUS_PERCENT);
    }

    private static void refreshActiveStrength(Player player) {
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect.getType().equals(PotionEffectType.INCREASE_DAMAGE)) {
                PotionEffect copy = new PotionEffect(
                        PotionEffectType.INCREASE_DAMAGE,
                        effect.getDuration(),
                        effect.getAmplifier(),
                        effect.isAmbient(),
                        effect.hasParticles()
                );
                player.removePotionEffect(PotionEffectType.INCREASE_DAMAGE);
                player.addPotionEffect(copy, true);
                break;
            }
        }
    }

    private static void setStaticFinalField(Field field, Object value) throws ReflectiveOperationException {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        Object base = unsafe.staticFieldBase(field);
        long offset = unsafe.staticFieldOffset(field);
        unsafe.putObject(base, offset, value);
    }
}
