package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.PvPKitsLocations;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class MacronKit extends Kit {

    public static final String GILET_JAUNE_TAG = "§eGilet Jaune";
    public static final String CRS_TAG = "§9§lCRS";
    private static final int GILETS_JAUNES_DURATION_SECONDS = 17;

    @Getter
    private final Set<Zombie> ownedZombies = new HashSet<>();
    private final List<Zombie> giletsJaunes = new ArrayList<>();
    private int giletsJaunesTimer = -1;

    public MacronKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.MACRON;
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.setHelmet(PvPKitsItemFactory.armor(
                Material.GOLD_HELMET, "§2Casque " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 3
        ));
        inv.setChestplate(PvPKitsItemFactory.armor(
                Material.GOLD_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 3
        ));
        inv.setLeggings(PvPKitsItemFactory.armor(
                Material.GOLD_LEGGINGS, "§bPantalon " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 4
        ));
        inv.setBoots(PvPKitsItemFactory.armor(
                Material.GOLD_BOOTS, "§aBottes " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));

        inv.addItem(
                PvPKitsItemFactory.item(
                        Material.GOLD_SWORD, 1, (short) 0,
                        "§4Épée " + getType().getDisplayName(), null, false,
                        Enchantment.DAMAGE_ALL, 3
                ),
                PvPKitsItemFactory.item(
                        Material.MONSTER_EGG, 2, (short) 94,
                        CRS_TAG, null, true,
                        Enchantment.DURABILITY, 1
                ),
                PvPKitsItemFactory.potion(
                        PotionType.SPEED, PotionEffectType.SPEED, 20 * 60, 0,
                        false, (short) 0, "§bSpeed §860s"
                )
        );
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        Block clicked = event.getClickedBlock();
        if (item == null || clicked == null) return;
        if (item.getType() != Material.MONSTER_EGG && item.getType() != Material.MONSTER_EGGS) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        Location spawnLoc = clicked.getLocation().add(0.5, 1.0, 0.5);
        spawnCrs(player, spawnLoc);

        if (item.getAmount() <= 1) {
            player.getInventory().setItemInHand(null);
        } else {
            item.setAmount(item.getAmount() - 1);
        }
        player.updateInventory();
    }

    private void spawnCrs(Player player, Location loc) {
        World world = loc.getWorld();
        if (world == null) return;

        Zombie zombie = (Zombie) world.spawnEntity(loc, EntityType.ZOMBIE);
        EntityEquipment eq = zombie.getEquipment();
        Color navy = Color.fromBGR(0x0c0e32);
        eq.setHelmet(PvPKitsItemFactory.armor(Material.LEATHER_HELMET, null, navy));
        eq.setChestplate(PvPKitsItemFactory.armor(Material.IRON_CHESTPLATE, null, null, Enchantment.PROTECTION_ENVIRONMENTAL, 4));
        eq.setLeggings(PvPKitsItemFactory.armor(Material.LEATHER_LEGGINGS, null, navy));
        eq.setBoots(PvPKitsItemFactory.armor(Material.LEATHER_BOOTS, null, navy));
        eq.setItemInHand(PvPKitsItemFactory.item(
                Material.STICK, 1, (short) 0, null, null, false,
                Enchantment.DAMAGE_ALL, 4,
                Enchantment.KNOCKBACK, 1
        ));

        String teamColor = (owner.getPKTeam() != null) ? owner.getPKTeam().getPreset().getPrimaryColor() : "§f";
        zombie.setCustomName(CRS_TAG + " " + teamColor + player.getName());
        zombie.setCustomNameVisible(true);
        this.ownedZombies.add(zombie);
        game.getArenaManager().trackEntity(zombie);
    }

    @Override
    public boolean activateCS(Player player) {
        List<PKPlayer> alive = game.getAlivePlayers();
        if (alive.isEmpty()) return false;

        for (Location base : PvPKitsLocations.getGiletsJaunesSpawns()) {
            boolean spreadOnX = (base.getYaw() == 0f || base.getYaw() == 180f || base.getYaw() == -180f);
            spawnGiletJaune(player, base, alive);
            if (spreadOnX) {
                spawnGiletJaune(player, base.clone().add(1, 0, 0), alive);
                spawnGiletJaune(player, base.clone().add(-1, 0, 0), alive);
            } else {
                spawnGiletJaune(player, base.clone().add(0, 0, 1), alive);
                spawnGiletJaune(player, base.clone().add(0, 0, -1), alive);
            }
        }

        this.giletsJaunesTimer = GILETS_JAUNES_DURATION_SECONDS;
        Bukkit.broadcastMessage(Plugin.getPrefix() + "Les §e§nGilets Jaunes §fde " + player.getDisplayName() + " §fbloquent les ponts !");
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(player)) {
                online.playSound(online.getLocation(), Sound.IRONGOLEM_DEATH, 0.8f, 1.0f);
            }
        }
        return true;
    }

    private void spawnGiletJaune(Player player, Location loc, List<PKPlayer> alive) {
        World world = loc.getWorld();
        if (world == null) return;
        if (!loc.getChunk().isLoaded()) {
            loc.getChunk().load();
        }

        Zombie zombie = (Zombie) world.spawnEntity(loc, EntityType.ZOMBIE);
        EntityEquipment eq = zombie.getEquipment();
        eq.setChestplate(PvPKitsItemFactory.armor(
                Material.GOLD_CHESTPLATE, null, null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 6,
                Enchantment.PROTECTION_PROJECTILE, 6
        ));

        PKPlayer headSource = alive.get(Plugin.RANDOM.nextInt(alive.size()));
        ItemStack skull = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
        SkullMeta skullMeta = (SkullMeta) skull.getItemMeta();
        skullMeta.setOwner(headSource.getName());
        skull.setItemMeta(skullMeta);
        eq.setHelmet(skull);

        zombie.addPotionEffect(new PotionEffect(PotionEffectType.INCREASE_DAMAGE, Integer.MAX_VALUE, 0));
        zombie.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, Integer.MAX_VALUE, 1));
        zombie.setCustomName(GILET_JAUNE_TAG + " " + player.getDisplayName());
        zombie.setCustomNameVisible(true);

        this.ownedZombies.add(zombie);
        this.giletsJaunes.add(zombie);
        game.getArenaManager().trackEntity(zombie);
        NMSUtils.sendActionBar(player, Plugin.getPrefix() + zombie.getCustomName() + " §eest apparu !");
    }

    @Override
    public void onSecondTick(Player player) {
        // Passif : Régénération I si aucun ennemi vivant à moins de 30 blocs
        boolean enemyNearby = false;
        Location myLoc = player.getLocation();
        for (PKPlayer target : game.getAlivePlayers()) {
            if (target.equals(owner) || target.isSameTeam(owner)) continue;
            Player targetPlayer = target.getPlayer();
            if (targetPlayer == null || !targetPlayer.getWorld().equals(myLoc.getWorld())) continue;
            if (targetPlayer.getLocation().distanceSquared(myLoc) <= 30.0 * 30.0) {
                enemyNearby = true;
                break;
            }
        }
        if (!enemyNearby) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0, true, false), true);
        }

        // Retarget des zombies possédés uniquement sur des ennemis vivants
        Iterator<Zombie> it = this.ownedZombies.iterator();
        while (it.hasNext()) {
            Zombie z = it.next();
            if (z == null || !z.isValid() || z.isDead()) {
                it.remove();
                continue;
            }
            Player nearest = findNearestEnemy(z.getLocation(), 72.0);
            z.setTarget(nearest);
        }

        if (this.giletsJaunesTimer > 0) {
            this.giletsJaunesTimer--;
        } else if (this.giletsJaunesTimer == 0) {
            this.giletsJaunesTimer = -1;
            clearGiletsJaunes();
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§fLes §e§nGilets Jaunes §fde " + player.getDisplayName() + " §fsont morts !");
        }
    }

    private Player findNearestEnemy(Location origin, double range) {
        double bestDistSq = range * range;
        Player best = null;
        for (PKPlayer target : game.getAlivePlayers()) {
            if (target.equals(owner) || target.isSameTeam(owner)) continue;
            Player tp = target.getPlayer();
            if (tp == null || !tp.getWorld().equals(origin.getWorld())) continue;
            double dSq = tp.getLocation().distanceSquared(origin);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = tp;
            }
        }
        return best;
    }

    public boolean ownsZombie(Zombie zombie) {
        return zombie != null && this.ownedZombies.contains(zombie);
    }

    private void clearGiletsJaunes() {
        for (Zombie z : this.giletsJaunes) {
            if (z != null && z.isValid()) {
                z.remove();
            }
            this.ownedZombies.remove(z);
        }
        this.giletsJaunes.clear();
    }

    @Override
    public void cleanup() {
        clearGiletsJaunes();
        for (Zombie z : this.ownedZombies) {
            if (z != null && z.isValid()) {
                z.remove();
            }
        }
        this.ownedZombies.clear();
        this.giletsJaunesTimer = -1;
    }
}
