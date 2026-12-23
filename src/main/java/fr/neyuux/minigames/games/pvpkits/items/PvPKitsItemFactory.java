package fr.neyuux.minigames.games.pvpkits.items;

import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.Potion;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Fabrique centralisée d'items de kit (armures teintées, enchantements unsafe, potions 1.8).
 */
public final class PvPKitsItemFactory {

    private PvPKitsItemFactory() {
    }

    public static ItemStack armor(
            Material material,
            String name,
            @Nullable Color leatherColor,
            Object... enchantsAndLevels
    ) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (name != null) {
            meta.setDisplayName(name);
        }
        applyEnchants(meta, enchantsAndLevels);
        if (!meta.hasEnchant(Enchantment.DURABILITY)) {
            meta.spigot().setUnbreakable(true);
        }
        if (leatherColor != null && meta instanceof LeatherArmorMeta) {
            ((LeatherArmorMeta) meta).setColor(leatherColor);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public static ItemStack item(
            Material material,
            int amount,
            short durability,
            @Nullable String name,
            @Nullable List<String> lore,
            boolean hideEnchants,
            Object... enchantsAndLevels
    ) {
        ItemStack stack = new ItemStack(material, amount, durability);
        ItemMeta meta = stack.getItemMeta();
        if (name != null) {
            meta.setDisplayName(name);
        }
        if (lore != null) {
            meta.setLore(lore);
        }
        applyEnchants(meta, enchantsAndLevels);
        if (!meta.hasEnchant(Enchantment.DURABILITY)) {
            meta.spigot().setUnbreakable(true);
        }
        if (hideEnchants) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public static ItemStack potion(
            PotionType type,
            PotionEffectType effectType,
            int durationTicks,
            int amplifier,
            boolean splash,
            short durability,
            String name
    ) {
        ItemStack stack = item(Material.POTION, 1, durability, name, null, false);
        Potion potion = new Potion(type);
        potion.setSplash(splash);
        PotionMeta meta = (PotionMeta) stack.getItemMeta();
        meta.clearCustomEffects();
        meta.addCustomEffect(new PotionEffect(effectType, durationTicks, amplifier, true, true), true);
        stack.setItemMeta(meta);
        potion.apply(stack);
        return stack;
    }

    public static CustomItemStack taggedCustomItem(
            Material material,
            int amount,
            String name,
            @Nullable List<String> lore,
            String nbtKey,
            String nbtValue,
            boolean glow
    ) {
        CustomItemStack cis = new CustomItemStack(material, amount).setDisplayName(name);
        if (lore != null) {
            cis.setLore(lore);
        }
        if (glow) {
            cis.addGlowEffect();
        }
        if (nbtKey != null && nbtValue != null) {
            cis.setNbtTag(nbtKey, nbtValue);
        }
        return cis;
    }

    private static void applyEnchants(ItemMeta meta, Object... enchantsAndLevels) {
        for (int i = 0; i + 1 < enchantsAndLevels.length; i += 2) {
            if (enchantsAndLevels[i] instanceof Enchantment && enchantsAndLevels[i + 1] instanceof Integer) {
                meta.addEnchant((Enchantment) enchantsAndLevels[i], (Integer) enchantsAndLevels[i + 1], true);
            }
        }
    }
}
