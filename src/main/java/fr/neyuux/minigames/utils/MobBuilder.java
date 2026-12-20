package fr.neyuux.minigames.utils;

import org.bukkit.Location;
import org.bukkit.entity.Creature;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class MobBuilder<T extends LivingEntity> {

    private final Class<T> entityClass;
    private final List<Consumer<T>> modifiers = new ArrayList<>();

    private MobBuilder(Class<T> entityClass) {
        this.entityClass = entityClass;
    }

    public static <T extends LivingEntity> MobBuilder<T> of(Class<T> entityClass) {
        return new MobBuilder<>(entityClass);
    }

    public MobBuilder<T> name(String name, boolean visible) {
        modifiers.add(e -> {
            e.setCustomName(name);
            e.setCustomNameVisible(visible);
        });
        return this;
    }

    public MobBuilder<T> canPickupItems(boolean canPickup) {
        modifiers.add(e -> e.setCanPickupItems(canPickup));
        return this;
    }

    public MobBuilder<T> persistent() {
        modifiers.add(e -> e.setRemoveWhenFarAway(false));
        return this;
    }

    public MobBuilder<T> maxHealth(double health) {
        modifiers.add(e -> {
            e.setMaxHealth(health);
            e.setHealth(health);
        });
        return this;
    }

    public MobBuilder<T> effect(PotionEffectType type, int amplifier) {
        return effect(type, Integer.MAX_VALUE, amplifier);
    }

    public MobBuilder<T> effect(PotionEffectType type, int durationTicks, int amplifier) {
        modifiers.add(e -> e.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, false, false)));
        return this;
    }

    public MobBuilder<T> target(LivingEntity target) {
        if (target != null) {
            modifiers.add(e -> {
                if (e instanceof Creature) {
                    ((Creature) e).setTarget(target);
                }
            });
        }
        return this;
    }

    public T spawn(Location location) {
        if (location == null || location.getWorld() == null) return null;
        if (!location.getChunk().isLoaded()) {
            location.getChunk().load();
        }
        T entity = location.getWorld().spawn(location, entityClass);
        for (Consumer<T> modifier : modifiers) {
            modifier.accept(entity);
        }
        return entity;
    }
}