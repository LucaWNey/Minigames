package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.games.pvpkits.inventories.CSChoiceInv;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Arrays;
import java.util.Collections;

/**
 * Kit Militaire : uniquement 2 CS disponibles : {@link Choice#ARRAIN} (pluie de flèches)
 * et {@link Choice#BOWSPAM} (invulnérabilité mêlée + Speed II 20s).
 */
public class MilitaireKit extends Kit {

    public enum Choice {
        ARRAIN("§7§lArr§b§lain"),
        BOWSPAM("§c§lBow§nSPAM");

        @Getter
        private final String displayName;

        Choice(String displayName) {
            this.displayName = displayName;
        }
    }

    private static final Color GREEN_ARMOR = Color.fromBGR(0x335625);
    private static final Color BOWSPAM_ARMOR = Color.fromRGB(0x832E2E);

    @Getter
    private Choice choice;
    private int arrowRainTimer = -1;
    private int bowSpamTimer = -1;

    public MilitaireKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.MILITAIRE;
    }

    @Override
    public String getActiveAbilityName() {
        return (choice != null) ? choice.getDisplayName() : getType().getDisplayName();
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.setHelmet(PvPKitsItemFactory.armor(Material.LEATHER_HELMET, "§2Casque " + getType().getDisplayName(), GREEN_ARMOR, Enchantment.PROTECTION_ENVIRONMENTAL, 2));
        inv.setChestplate(PvPKitsItemFactory.armor(Material.CHAINMAIL_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null, Enchantment.PROTECTION_ENVIRONMENTAL, 5, Enchantment.PROTECTION_PROJECTILE, 4));
        inv.setLeggings(PvPKitsItemFactory.armor(Material.LEATHER_LEGGINGS, "§bPantalon " + getType().getDisplayName(), GREEN_ARMOR, Enchantment.PROTECTION_ENVIRONMENTAL, 2));
        inv.setBoots(PvPKitsItemFactory.armor(Material.LEATHER_BOOTS, "§aBottes " + getType().getDisplayName(), GREEN_ARMOR, Enchantment.PROTECTION_ENVIRONMENTAL, 2));

        inv.addItem(
                PvPKitsItemFactory.item(Material.IRON_SWORD, 1, (short) 0, "§4Épée " + getType().getDisplayName(), null, false, Enchantment.DAMAGE_ALL, 1),
                PvPKitsItemFactory.item(Material.BOW, 1, (short) 0, "§cArc " + getType().getDisplayName(), null, false, Enchantment.ARROW_DAMAGE, 1),
                PvPKitsItemFactory.item(
                        Material.BREAD, 15, (short) 0,
                        "§6§lPains " + getType().getDisplayName(),
                        Collections.singletonList("§dVous régénère §4§l0.5\u2764 §det donne §e1\u2764 d'absorption"),
                        true,
                        Enchantment.DURABILITY, 1
                ),
                PvPKitsItemFactory.item(Material.ARROW, 20, (short) 0, null, null, false)
        );
    }

    @Override
    public void openCSChoiceMenu(Player player) {
        CSChoiceInv.open(
                player,
                getType().getDisplayName(),
                new CustomItemStack(Material.ARROW)
                        .setDisplayName(Choice.ARRAIN.getDisplayName())
                        .setLore(
                                "§fFait pleuvoir des flèches autour",
                                "§fdes ennemis pendant 12 secondes.",
                                "§fChaque flèche touchée donne 5s de Speed II."
                        ).build(),
                "§6§lCapacité spéciale de votre " + getType().getDisplayName(),
                Arrays.asList(
                        "§fChoisissez entre " + Choice.ARRAIN.getDisplayName(),
                        "§fou " + Choice.BOWSPAM.getDisplayName() + "§f."
                ),
                new CustomItemStack(Material.GOLDEN_APPLE, 1, (byte) 1)
                        .setDisplayName(Choice.BOWSPAM.getDisplayName())
                        .setLore(
                                "§fRend impossible d'être frappé en mêlée",
                                "§fpendant 20 secondes + Speed II."
                        ).build(),
                () -> {
                    this.choice = Choice.ARRAIN;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                },
                () -> {
                    this.choice = Choice.BOWSPAM;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                }
        );
    }

    @Override
    public boolean activateCS(Player player) {
        if (this.choice == Choice.ARRAIN) {
            this.arrowRainTimer = 12;
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§f§lLes Flèches de " + player.getDisplayName() + " §f§lcommencent à pleuvoir !");
            return true;
        }
        if (this.choice == Choice.BOWSPAM) {
            this.bowSpamTimer = 20;
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 20, 1), true);
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (!online.equals(player)) {
                    online.playSound(player.getLocation(), Sound.ENDERDRAGON_GROWL, 0.8f, 1.0f);
                }
            }
            tintLeatherArmor(player, BOWSPAM_ARMOR);
            return true;
        }
        return false;
    }

    @Override
    public void onSecondTick(Player player) {
        if (player.hasPotionEffect(PotionEffectType.SATURATION)) {
            player.removePotionEffect(PotionEffectType.SATURATION);
        }
        player.setFoodLevel(19);

        if (this.arrowRainTimer >= 0) {
            spawnArrowWave(player);
            if (this.arrowRainTimer == 0) {
                this.arrowRainTimer = -1;
                Bukkit.broadcastMessage(Plugin.getPrefix() + "§f§lFin de l'" + Choice.ARRAIN.getDisplayName() + " §f§l!");
            } else {
                NMSUtils.sendActionBar(player, Plugin.getPrefix() + Choice.ARRAIN.getDisplayName()
                        + " §fdure encore §l" + this.arrowRainTimer + " §fsecondes.");
                this.arrowRainTimer--;
            }
        }

        if (this.bowSpamTimer >= 0) {
            if (this.bowSpamTimer == 0) {
                this.bowSpamTimer = -1;
                tintLeatherArmor(player, GREEN_ARMOR);
            } else {
                String unit = (this.bowSpamTimer == 1) ? "seconde" : "secondes";
                NMSUtils.sendActionBar(player, Plugin.getPrefix() + Choice.BOWSPAM.getDisplayName()
                        + " §fdure encore §l" + this.bowSpamTimer + " §f" + unit + ".");
                this.bowSpamTimer--;
            }
        }
    }

    private void spawnArrowWave(Player shooter) {
        for (PKPlayer target : game.getAlivePlayers()) {
            if (target.equals(owner) || target.isSameTeam(owner)) continue;
            Player tp = target.getPlayer();
            if (tp == null || !tp.isOnline()) continue;

            for (int i = 0; i < 3; i++) {
                double dx = (Plugin.RANDOM.nextInt(6) + Plugin.RANDOM.nextDouble()) * (Plugin.RANDOM.nextBoolean() ? 1 : -1);
                double dz = (Plugin.RANDOM.nextInt(6) + Plugin.RANDOM.nextDouble()) * (Plugin.RANDOM.nextBoolean() ? 1 : -1);
                Location loc = new Location(
                        tp.getWorld(),
                        tp.getLocation().getX() + dx,
                        tp.getEyeLocation().getBlockY() + 3.0,
                        tp.getLocation().getZ() + dz
                );
                Arrow arrow = (Arrow) tp.getWorld().spawnEntity(loc, EntityType.ARROW);
                arrow.setShooter(shooter);
                game.getArenaManager().trackEntity(arrow);
            }
        }
    }

    private void tintLeatherArmor(Player player, Color color) {
        PlayerInventory inv = player.getInventory();
        tintPiece(inv.getHelmet(), color);
        tintPiece(inv.getLeggings(), color);
        tintPiece(inv.getBoots(), color);
        player.updateInventory();
    }

    private void tintPiece(ItemStack piece, Color color) {
        if (piece != null && piece.getItemMeta() instanceof LeatherArmorMeta) {
            LeatherArmorMeta meta = (LeatherArmorMeta) piece.getItemMeta();
            meta.setColor(color);
            piece.setItemMeta(meta);
        }
    }

    @Override
    public void onConsume(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;
        if (item.getItemMeta().getDisplayName().equalsIgnoreCase("§6§lPains " + getType().getDisplayName())) {
            Player player = event.getPlayer();
            player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 1.0));
            ((CraftPlayer) player).getHandle().setAbsorptionHearts(2.0f);
        }
    }

    public boolean isArrowRainActive() {
        return this.arrowRainTimer >= 0;
    }

    public boolean isBowSpamActive() {
        return this.bowSpamTimer >= 0;
    }

    @Override
    public void cleanup() {
        this.arrowRainTimer = -1;
        this.bowSpamTimer = -1;
    }
}
