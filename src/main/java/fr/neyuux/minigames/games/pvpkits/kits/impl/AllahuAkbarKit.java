package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public class AllahuAkbarKit extends Kit {

    private static final int TNT_RAIN_DURATION_SECONDS = 20;

    private final Set<TNTPrimed> ownedTnt = new HashSet<>();
    private int tntRainTimer = -1;

    public AllahuAkbarKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.ALLAHU_AKBAR;
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.setHelmet(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_HELMET, "§2Casque " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 4,
                Enchantment.PROTECTION_EXPLOSIONS, 4
        ));
        inv.setChestplate(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 1,
                Enchantment.PROTECTION_EXPLOSIONS, 2
        ));
        inv.setLeggings(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_LEGGINGS, "§bPantalon " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 1,
                Enchantment.PROTECTION_EXPLOSIONS, 2
        ));
        inv.setBoots(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_BOOTS, "§aBottes " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 3,
                Enchantment.PROTECTION_EXPLOSIONS, 4
        ));

        inv.addItem(
                PvPKitsItemFactory.item(
                        Material.GOLD_SWORD, 1, (short) 0,
                        "§4Épée " + getType().getDisplayName(), null, false,
                        Enchantment.KNOCKBACK, 2,
                        Enchantment.DAMAGE_ALL, 3
                ),
                PvPKitsItemFactory.item(Material.FLINT_AND_STEEL, 1, (short) 0, "§6Briquet " + getType().getDisplayName(), null, false),
                PvPKitsItemFactory.item(Material.TNT, 8, (short) 0, null, null, false),
                PvPKitsItemFactory.item(Material.DIRT, 16, (short) 0, null, null, false)
        );
    }

    @Override
    public boolean activateCS(Player player) {
        this.tntRainTimer = TNT_RAIN_DURATION_SECONDS;
        Bukkit.broadcastMessage(Plugin.getPrefix() + "§e§lLes TNT de " + player.getDisplayName() + " §e§lcommencent à pleuvoir !");
        return true;
    }

    @Override
    public void onSecondTick(Player player) {
        if (this.tntRainTimer < 0) return;

        spawnTntWave(player.getWorld());

        if (this.tntRainTimer == 0) {
            this.tntRainTimer = -1;
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§e§lFin de la " + getType().getSpecialAbilityName() + " §e§l!");
        } else {
            NMSUtils.sendActionBar(player, Plugin.getPrefix() + getType().getSpecialAbilityName()
                    + " §edure encore §l" + this.tntRainTimer + " §esecondes.");
            this.tntRainTimer--;
        }
    }

    private void spawnTntWave(World world) {
        if (world == null) return;
        for (int i = 0; i < 10; i++) {
            int x = -(Plugin.RANDOM.nextInt(386) + 1) - 200;
            int z = -(Plugin.RANDOM.nextInt(296) + 1) + 3;
            int highestY = world.getHighestBlockYAt(x, z);
            int attempts = 0;
            while (highestY < 46 && attempts < 15) {
                x = -(Plugin.RANDOM.nextInt(386) + 1) - 200;
                z = -(Plugin.RANDOM.nextInt(296) + 1) + 3;
                highestY = world.getHighestBlockYAt(x, z);
                attempts++;
            }
            if (highestY < 46) highestY = 95;

            Location spawn = new Location(world, x + 0.5, highestY + 5, z + 0.5);
            if (!spawn.getChunk().isLoaded()) {
                spawn.getChunk().load();
            }
            TNTPrimed tnt = (TNTPrimed) world.spawnEntity(spawn, EntityType.PRIMED_TNT);
            tnt.setFuseTicks(40);
            this.ownedTnt.add(tnt);
            game.getArenaManager().trackEntity(tnt);
        }
    }

    public boolean ownsTnt(TNTPrimed tnt) {
        cleanupDeadTnt();
        return tnt != null && this.ownedTnt.contains(tnt);
    }

    private void cleanupDeadTnt() {
        Iterator<TNTPrimed> it = this.ownedTnt.iterator();
        while (it.hasNext()) {
            TNTPrimed tnt = it.next();
            if (tnt == null || !tnt.isValid() || tnt.isDead()) {
                it.remove();
            }
        }
    }

    @Override
    public void cleanup() {
        this.tntRainTimer = -1;
        for (TNTPrimed tnt : this.ownedTnt) {
            if (tnt != null && tnt.isValid()) {
                tnt.remove();
            }
        }
        this.ownedTnt.clear();
    }
}
