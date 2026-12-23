package fr.neyuux.minigames.items;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.Event;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.Potion;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.logging.Level;

public class CustomItemStack {

    public static final String NBT_ITEM_ID_KEY = "mg_custom_item_id";
    private static volatile Field skullProfileField;

    private ItemStack item;
    private boolean usable;
    private String customId;
    private BiConsumer<HumanEntity, Event> useAction;

    public CustomItemStack(Material m) {
        this.item = new ItemStack(m);
    }

    public CustomItemStack(Material m, int amount) {
        this.item = new ItemStack(m, amount);
    }

    public CustomItemStack(Material m, int amount, byte data) {
        this.item = new ItemStack(m, amount, data);
    }

    public CustomItemStack(Material m, int amount, String string) {
        this.item = new ItemStack(m, amount);
        this.setDisplayName(string);
    }

    public CustomItemStack(ItemStack i) {
        this.item = new ItemStack(i);
        this.customId = NMSUtils.getItemNbtString(this.item, NBT_ITEM_ID_KEY);
    }

    public CustomItemStack putAmount(int amount) {
        item.setAmount(amount);
        return this;
    }

    public CustomItemStack setDamage(int damage) {
        item.setDurability((short) damage);
        return this;
    }

    public CustomItemStack setDisplayName(String displayname) {
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(displayname);
        item.setItemMeta(meta);
        return this;
    }

    public CustomItemStack setSkullOwner(String owner) {
        String display = getDisplayName();
        SkullMeta im = (SkullMeta) item.getItemMeta();
        im.setDisplayName(display);
        im.setOwner(owner);
        item.setItemMeta(im);
        return this;
    }

    public CustomItemStack setLore(List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        meta.setLore(lore);
        item.setItemMeta(meta);
        return this;
    }

    public CustomItemStack setLoreLine(int line, String text) {
        ItemMeta meta = item.getItemMeta();
        List<String> lore = meta.getLore();
        if (lore == null) lore = new ArrayList<>();
        if (line >= 0 && line < lore.size()) {
            lore.set(line, text);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return this;
    }

    public CustomItemStack addLore(String text) {
        ItemMeta meta = item.getItemMeta();
        List<String> lore = meta.getLore();
        if (lore == null) lore = new ArrayList<>();
        lore.add(text);
        meta.setLore(lore);
        item.setItemMeta(meta);
        return this;
    }

    public CustomItemStack setType(Material type) {
        item.setType(type);
        return this;
    }

    public CustomItemStack addItemFlags(ItemFlag... flags) {
        ItemMeta meta = item.getItemMeta();
        meta.addItemFlags(flags);
        item.setItemMeta(meta);
        return this;
    }

    public CustomItemStack removeItemFlags(ItemFlag... flags) {
        ItemMeta meta = item.getItemMeta();
        meta.removeItemFlags(flags);
        item.setItemMeta(meta);
        return this;
    }

    public CustomItemStack setEnchantments(Map<Enchantment, Integer> enchantments) {
        item.addUnsafeEnchantments(enchantments);
        return this;
    }

    public CustomItemStack addEnchantmentV(Enchantment ench, int lvl) {
        item.addUnsafeEnchantment(ench, lvl);
        return this;
    }

    public CustomItemStack addGlowEffect() {
        return this.addEnchantmentV(Enchantment.DURABILITY, 1).addItemFlags(ItemFlag.HIDE_ENCHANTS);
    }

    public CustomItemStack setUnbreakable(boolean unbreakable) {
        ItemMeta meta = item.getItemMeta();
        meta.spigot().setUnbreakable(unbreakable);
        item.setItemMeta(meta);
        return this;
    }

    public CustomItemStack setCustomId(String customId) {
        this.customId = customId;
        return this;
    }

    public String getCustomId() {
        return this.customId;
    }

    public CustomItemStack setNbtTag(String key, String value) {
        this.item = NMSUtils.setItemNbtString(this.item, key, value);
        return this;
    }

    public CustomItemStack setUsable() {
        this.usable = true;
        if (this.customId == null && getClass() != CustomItemStack.class) {
            this.customId = getClass().getName();
        }
        return this;
    }

    public CustomItemStack setUsable(String customId) {
        this.customId = customId;
        this.usable = true;
        return this;
    }

    public CustomItemStack setUsable(String customId, BiConsumer<HumanEntity, Event> action) {
        this.customId = customId;
        this.useAction = action;
        this.usable = true;
        return this;
    }

    /**
     * Set the head texture. Works on skulls only.
     *
     * @param texture The hash of the texture.
     * @return Le {@link CustomItemStack} actuel
     * @author MaygoDev
     */
    public CustomItemStack setTexture(String texture) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), null);
        PropertyMap propertyMap = profile.getProperties();
        propertyMap.put("textures", new Property("textures", texture));
        SkullMeta skullMeta = (SkullMeta) item.getItemMeta();
        try {
            if (skullProfileField == null) {
                Field fProfile = skullMeta.getClass().getDeclaredField("profile");
                fProfile.setAccessible(true);
                skullProfileField = fProfile;
            }
            skullProfileField.set(skullMeta, profile);
            item.setItemMeta(skullMeta);
            return this;
        } catch (Exception e) {
            Bukkit.getLogger().log(Level.SEVERE, "[CustomItemStack] Impossible d'appliquer la texture de tête", e);
        }
        return this;
    }

    public boolean isUnbreakable() {
        return item.hasItemMeta() && item.getItemMeta().spigot().isUnbreakable();
    }

    public String getDisplayName() {
        return item.hasItemMeta() ? item.getItemMeta().getDisplayName() : null;
    }

    public List<String> getLore() {
        return item.hasItemMeta() ? item.getItemMeta().getLore() : null;
    }

    public CustomItemStack setLore(String... lore) {
        return this.setLore(Arrays.asList(lore));
    }

    @Override
    public CustomItemStack clone() {
        return new CustomItemStack(item)
                .setCustomId(this.customId);
    }

    public void use(HumanEntity player, Event event) {
        if (event instanceof InventoryClickEvent)
            ((InventoryClickEvent) event).setCancelled(true);
    }

    @SuppressWarnings("deprecation")
    public boolean isCustomSimilar(ItemStack stack) {
        if (stack == null) return false;
        if (this.customId != null) {
            String otherId = NMSUtils.getItemNbtString(stack, NBT_ITEM_ID_KEY);
            return this.customId.equals(otherId);
        }
        if (stack == item) return true;
        if (item.getTypeId() != stack.getTypeId() || item.getDurability() != stack.getDurability()) return false;
        if (item.hasItemMeta() != stack.hasItemMeta()) return false;
        if (!item.hasItemMeta()) return true;

        ItemMeta m1 = item.getItemMeta();
        ItemMeta m2 = stack.getItemMeta();
        return Objects.equals(m1.getDisplayName(), m2.getDisplayName())
                && Objects.equals(m1.getLore(), m2.getLore());
    }

    public ItemStack build() {
        if (this.usable) {
            if (this.customId == null || this.customId.isEmpty()) {
                this.customId = (getClass() != CustomItemStack.class)
                        ? getClass().getName()
                        : "custom_" + Objects.hash(item.getType(), item.getDurability(), getDisplayName(), getLore());
            }
            this.item = NMSUtils.setItemNbtString(this.item, NBT_ITEM_ID_KEY, this.customId);
            CustomItemListener.registerHandler(this.customId, this.useAction != null ? this.useAction : this::use);
        } else if (this.customId != null && !this.customId.isEmpty()) {
            this.item = NMSUtils.setItemNbtString(this.item, NBT_ITEM_ID_KEY, this.customId);
        }

        return this.item;
    }

    public CustomItemStack setLeatherColor(@Nullable Color color) {
        if (color != null) {
            ItemMeta meta = item.getItemMeta();
            if (meta instanceof LeatherArmorMeta) {
                ((LeatherArmorMeta) meta).setColor(color);
                item.setItemMeta(meta);
            }
        }
        return this;
    }

    public CustomItemStack addUnsafeEnchants(Object... enchantsAndLevels) {
        ItemMeta meta = item.getItemMeta();
        boolean changed = false;
        for (int i = 0; i + 1 < enchantsAndLevels.length; i += 2) {
            if (enchantsAndLevels[i] instanceof Enchantment && enchantsAndLevels[i + 1] instanceof Integer) {
                meta.addEnchant((Enchantment) enchantsAndLevels[i], (Integer) enchantsAndLevels[i + 1], true);
                changed = true;
            }
        }
        if (changed) {
            item.setItemMeta(meta);
        }
        return this;
    }

    public CustomItemStack setPotionEffect(
            PotionType type,
            PotionEffectType effectType,
            int durationTicks,
            int amplifier,
            boolean splash
    ) {
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof PotionMeta) {
            PotionMeta potionMeta = (PotionMeta) meta;
            potionMeta.clearCustomEffects();
            potionMeta.addCustomEffect(new PotionEffect(effectType, durationTicks, amplifier, true, true), true);
            item.setItemMeta(potionMeta);
            Potion potion = new Potion(type);
            potion.setSplash(splash);
            potion.apply(item);
        }
        return this;
    }

    public static ItemStack armor(
            Material material,
            @Nullable String name,
            @Nullable Color leatherColor,
            Object... enchantsAndLevels
    ) {
        CustomItemStack cis = new CustomItemStack(material);
        if (name != null) {
            cis.setDisplayName(name);
        }
        cis.addUnsafeEnchants(enchantsAndLevels);
        if (!cis.item.containsEnchantment(Enchantment.DURABILITY)) {
            cis.setUnbreakable(true);
        }
        cis.setLeatherColor(leatherColor);
        return cis.build();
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
        CustomItemStack cis = new CustomItemStack(material, amount).setDamage(durability);
        if (name != null) {
            cis.setDisplayName(name);
        }
        if (lore != null) {
            cis.setLore(lore);
        }
        cis.addUnsafeEnchants(enchantsAndLevels);
        if (!cis.item.containsEnchantment(Enchantment.DURABILITY)) {
            cis.setUnbreakable(true);
        }
        if (hideEnchants) {
            cis.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        return cis.build();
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
        return new CustomItemStack(item(Material.POTION, 1, durability, name, null, false))
                .setPotionEffect(type, effectType, durationTicks, amplifier, splash)
                .build();
    }

    public static int getSlot(Inventory inv, CustomItemStack customItemStack) {
        int slot = -1;
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item == null) continue;
            if (customItemStack.isCustomSimilar(item))
                slot = i;
        }
        return slot;
    }

    public static int getSlot(Inventory inv, String customId) {
        if (inv == null || customId == null) return -1;
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && customId.equals(NMSUtils.getItemNbtString(item, NBT_ITEM_ID_KEY))) {
                return i;
            }
        }
        return -1;
    }
}