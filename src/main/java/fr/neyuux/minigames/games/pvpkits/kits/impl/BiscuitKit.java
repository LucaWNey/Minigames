package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Arrays;

public class BiscuitKit extends Kit {

    private static final String SUPER_BISCUIT_NAME = "§c§lSuper §6§lBiscuit";
    private static final String MEGA_BISCUIT_NAME = "§c§lM§f§lÉ§c§lG§f§lA §f§lBiscuit";

    public BiscuitKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.BISCUIT;
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.setHelmet(PvPKitsItemFactory.armor(
                Material.IRON_HELMET, "§2Casque " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));
        inv.setChestplate(PvPKitsItemFactory.armor(
                Material.IRON_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));
        inv.setLeggings(PvPKitsItemFactory.armor(
                Material.IRON_LEGGINGS, "§bPantalon " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 1
        ));
        inv.setBoots(PvPKitsItemFactory.armor(
                Material.IRON_BOOTS, "§aBottes " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));

        inv.addItem(
                PvPKitsItemFactory.item(
                        Material.IRON_SWORD, 1, (short) 0,
                        "§4Épée " + getType().getDisplayName(), null, false,
                        Enchantment.DAMAGE_ALL, 2
                ),
                PvPKitsItemFactory.item(
                        Material.STONE_PICKAXE, 1, (short) 0,
                        "§dPioche " + getType().getDisplayName(), null, false,
                        Enchantment.DIG_SPEED, 1
                ),
                PvPKitsItemFactory.item(
                        Material.GOLDEN_APPLE, 3, (short) 0,
                        "§ePomme en Or " + getType().getDisplayName(), null, false
                ),
                PvPKitsItemFactory.item(
                        Material.COOKIE, 5, (short) 0,
                        SUPER_BISCUIT_NAME,
                        Arrays.asList(
                                "§f\u2B07 Attribue les effets suivants \u2B07",
                                "§b§lS§fpeed §8§l1 §2§l14s",
                                "§8§lR§7ésistance §7§l1 §a9s"
                        ),
                        true,
                        Enchantment.DURABILITY, 1
                ),
                PvPKitsItemFactory.item(Material.IRON_BLOCK, 8, (short) 0, null, null, false),
                PvPKitsItemFactory.item(Material.COAL_BLOCK, 16, (short) 0, null, null, false)
        );
    }

    @Override
    public void onSecondTick(Player player) {
        if (player.hasPotionEffect(PotionEffectType.SATURATION)) {
            player.removePotionEffect(PotionEffectType.SATURATION);
        }
        player.setFoodLevel(19);
    }

    @Override
    public boolean activateCS(Player player) {
        ItemStack megaCookie = PvPKitsItemFactory.item(
                Material.COOKIE, 1, (short) 0,
                MEGA_BISCUIT_NAME,
                Arrays.asList(
                        "§f\u21D3 Attribue les effets suivants \u21D3",
                        "§4§lF§corce §2§l11s",
                        "§b§lS§fpeed §8§l2 §2§l14s",
                        "§0§lR§8ésistance §8§l1 §2§l9s",
                        "§6§lMiam Miam " + player.getDisplayName()
                ),
                true,
                Enchantment.DURABILITY, 1
        );
        player.getInventory().addItem(megaCookie);
        player.updateInventory();
        return true;
    }

    @Override
    public void onConsume(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;

        Player player = event.getPlayer();
        String name = item.getItemMeta().getDisplayName();
        if (SUPER_BISCUIT_NAME.equalsIgnoreCase(name)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 14, 0), true);
            player.addPotionEffect(new PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, 20 * 9, 0), true);
        } else if (MEGA_BISCUIT_NAME.equalsIgnoreCase(name)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.INCREASE_DAMAGE, 20 * 11, 0), true);
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 14, 1), true);
            player.addPotionEffect(new PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, 20 * 9, 0), true);
        }
    }
}
