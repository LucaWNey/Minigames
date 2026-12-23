package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.inventories.LGStuffSelectorInv;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitRunnable;

import javax.annotation.Nullable;

public class LoupGarouKit extends Kit {

    public enum StuffChoice {
        CHIEN,
        LOUP
    }

    @Getter
    @Nullable
    private StuffChoice stuffChoice;

    private int totalTimer = -1;
    private int invisTimer = -1;
    private int gmlTimer = -1;
    private int boostHpTimer = -1;
    private int infectTimer = -1;
    private int amnesiacTimer = -1;

    public LoupGarouKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.LG;
    }

    @Override
    public void equip(Player player) {
        player.setMaxHealth(15.0);
        player.setHealth(15.0);

        if (this.stuffChoice != null) {
            giveStuff(player, this.stuffChoice);
        } else {
            // Ouvre le menu Chien / Loup automatiquement après le TP initial (aucune attribution forcée).
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (game.isRunning() && owner.isAliveInGame() && stuffChoice == null && player.isOnline()) {
                        LGStuffSelectorInv.open(player, LoupGarouKit.this);
                    }
                }
            }.runTaskLater(Plugin.getInstance(), 2L);
        }
    }

    public void selectStuff(Player player, StuffChoice choice) {
        if (this.stuffChoice != null) return;
        this.stuffChoice = choice;
        giveStuff(player, choice);
        if (choice == StuffChoice.CHIEN) {
            player.playSound(player.getLocation(), Sound.WOLF_WHINE, 1.0f, 1.0f);
        } else {
            player.playSound(player.getLocation(), Sound.WOLF_HOWL, 1.0f, 1.0f);
        }
        player.updateInventory();
    }

    public void openStuffSelector(Player player) {
        if (this.stuffChoice == null) {
            LGStuffSelectorInv.open(player, this);
        }
    }

    private void giveStuff(Player player, StuffChoice choice) {
        PlayerInventory inv = player.getInventory();
        String label = getType().getDisplayName();
        if (choice == StuffChoice.CHIEN) {
            inv.setHelmet(PvPKitsItemFactory.armor(Material.IRON_HELMET, "§2Casque " + label, null, Enchantment.PROTECTION_ENVIRONMENTAL, 2));
            inv.setChestplate(PvPKitsItemFactory.armor(Material.DIAMOND_CHESTPLATE, "§1Plastron " + label, null, Enchantment.PROTECTION_ENVIRONMENTAL, 1));
            inv.setLeggings(PvPKitsItemFactory.armor(Material.IRON_LEGGINGS, "§bPantalon " + label, null, Enchantment.PROTECTION_ENVIRONMENTAL, 2));
            inv.setBoots(PvPKitsItemFactory.armor(Material.DIAMOND_BOOTS, "§aBottes " + label, null, Enchantment.PROTECTION_ENVIRONMENTAL, 1));
            inv.addItem(
                    PvPKitsItemFactory.item(Material.IRON_SWORD, 1, (short) 0, "§4Épée " + label, null, false),
                    PvPKitsItemFactory.item(Material.GOLDEN_APPLE, 3, (short) 0, "§e§lG§eolden §e§lA§epple", null, false),
                    PvPKitsItemFactory.potion(PotionType.FIRE_RESISTANCE, PotionEffectType.DAMAGE_RESISTANCE, 20 * 20, 0, false, (short) 0, "§7Résistance §820s")
            );
        } else {
            inv.setHelmet(PvPKitsItemFactory.armor(Material.IRON_HELMET, "§2Casque " + label, null, Enchantment.PROTECTION_ENVIRONMENTAL, 1));
            inv.setChestplate(PvPKitsItemFactory.armor(Material.DIAMOND_CHESTPLATE, "§1Plastron " + label, null, Enchantment.PROTECTION_ENVIRONMENTAL, 1));
            inv.setLeggings(PvPKitsItemFactory.armor(Material.IRON_LEGGINGS, "§bPantalon " + label, null, Enchantment.PROTECTION_ENVIRONMENTAL, 1));
            inv.setBoots(PvPKitsItemFactory.armor(Material.IRON_BOOTS, "§aBottes " + label, null));
            inv.addItem(
                    PvPKitsItemFactory.item(Material.DIAMOND_SWORD, 1, (short) 0, "§4Épée " + label, null, false, Enchantment.DAMAGE_ALL, 1),
                    PvPKitsItemFactory.item(Material.GOLDEN_APPLE, 2, (short) 0, "§e§lG§eolden §e§lA§epple", null, false),
                    PvPKitsItemFactory.potion(PotionType.STRENGTH, PotionEffectType.INCREASE_DAMAGE, 20 * 30, 0, false, (short) 0, "§4Force §830s")
            );
        }
    }

    @Override
    public boolean activateCS(Player player) {
        if (this.stuffChoice == null) {
            LGStuffSelectorInv.open(player, this);
            return false;
        }

        this.totalTimer = 30;
        this.amnesiacTimer = 30;
        this.boostHpTimer = 20;
        this.gmlTimer = 15;
        this.infectTimer = 30;
        this.invisTimer = 5;

        player.setMaxHealth(30.0);
        player.setHealth(Math.min(30.0, player.getHealth() + 10.0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 19, 0), true);
        player.addPotionEffect(new PotionEffect(PotionEffectType.INCREASE_DAMAGE, 20 * 15, 0), true);

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(player)) {
                viewer.hidePlayer(player);
            }
        }

        String teamColor = (owner.getPKTeam() != null) ? owner.getPKTeam().getPreset().getPrimaryColor() : "§f";
        String transformedName = "§8[§r" + getType().getSpecialAbilityName() + "§8]§r " + teamColor + player.getName();
        player.setDisplayName(transformedName);
        NMSUtils.setTabListName(player, transformedName);
        player.getWorld().strikeLightningEffect(player.getLocation());

        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(player.getLocation(), Sound.WOLF_GROWL, 1.0f, 1.0f);
            online.sendMessage(Plugin.getPrefix() + player.getDisplayName()
                    + " §e§lSE TRANSFORME EN VILAIN GRAND-PÈRE DES LOUPS-GAROUS BLANCS AMNÉSIQUES ANONYMES !");
        }
        return true;
    }

    @Override
    public void onSecondTick(Player player) {
        if (this.totalTimer == -1) return;

        if (this.invisTimer == 0) {
            reveal(player, true);
        }
        if (this.gmlTimer > 0 && !player.hasPotionEffect(PotionEffectType.INCREASE_DAMAGE)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.INCREASE_DAMAGE, 20 * this.gmlTimer, 0), true);
        }
        if (this.boostHpTimer == 0) {
            double ratio = Math.max(0.0, Math.min(1.0, player.getHealth() / 30.0));
            player.setMaxHealth(15.0);
            player.setHealth(Math.max(1.0, Math.min(15.0, ratio * 15.0)));
            this.boostHpTimer = -1;
        }

        if (this.totalTimer == 0) {
            endTransformation(player);
            return;
        }

        NMSUtils.sendActionBar(player, Plugin.getPrefix()
                + getType().getSpecialAbilityName() + " §fterminé dans §l" + this.totalTimer + "s§f.");

        this.totalTimer--;
        if (this.amnesiacTimer > 0) this.amnesiacTimer--;
        if (this.boostHpTimer > 0) this.boostHpTimer--;
        if (this.gmlTimer > 0) this.gmlTimer--;
        if (this.infectTimer > 0) this.infectTimer--;
        if (this.invisTimer > 0) this.invisTimer--;
    }

    public boolean isInvisibleActive() {
        return this.invisTimer > 0;
    }

    public boolean isGmlActive() {
        return this.gmlTimer > 0;
    }

    public boolean isInfectActive() {
        return this.infectTimer > 0;
    }

    public boolean isAmnesiacActive() {
        return this.amnesiacTimer > 0;
    }

    public void consumeInfect() {
        this.infectTimer = -1;
    }

    public void reveal(Player player, boolean notify) {
        if (this.invisTimer == -1) return;
        this.invisTimer = -1;
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            viewer.showPlayer(player);
        }
        if (notify && player.isOnline()) {
            NMSUtils.sendActionBar(player, Plugin.getPrefix() + "§bVous êtes de nouveau visible !");
        }
    }

    private void endTransformation(Player player) {
        reveal(player, false);
        this.totalTimer = -1;
        this.amnesiacTimer = -1;
        this.boostHpTimer = -1;
        this.gmlTimer = -1;
        this.infectTimer = -1;
        owner.refreshDisplayName();
    }

    @Override
    public void cleanup() {
        Player player = owner.getPlayer();
        if (player != null) {
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                viewer.showPlayer(player);
            }
            if (player.getMaxHealth() != 20.0) {
                player.setMaxHealth(20.0);
            }
        }
        this.totalTimer = -1;
        this.invisTimer = -1;
        this.gmlTimer = -1;
        this.boostHpTimer = -1;
        this.infectTimer = -1;
        this.amnesiacTimer = -1;
    }
}
