package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PKTeam;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.games.pvpkits.inventories.CSChoiceInv;
import fr.neyuux.minigames.games.pvpkits.inventories.DeadTeammateReviveInv;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.Arrays;

public class HealerKit extends Kit {

    public enum Choice {
        REGENERATION("§5§lR§d§légénération"),
        REANIMATION("§c§lR§6§léanimation");

        @Getter
        private final String displayName;

        Choice(String displayName) {
            this.displayName = displayName;
        }
    }

    @Getter
    private Choice choice;

    public HealerKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.HEALER;
    }

    @Override
    public String getActiveAbilityName() {
        return (choice != null) ? choice.getDisplayName() : getType().getDisplayName();
    }

    @Override
    public boolean shouldConsumeCSOnActivate() {
        return this.choice != Choice.REANIMATION;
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
                Enchantment.PROTECTION_ENVIRONMENTAL, 1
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
                        Enchantment.KNOCKBACK, 1,
                        Enchantment.DAMAGE_ALL, 1
                ),
                PvPKitsItemFactory.potion(
                        PotionType.REGEN, PotionEffectType.REGENERATION, 20 * 16, 1,
                        true, (short) 0, "§dRégénération §c2 §816s"
                ),
                PvPKitsItemFactory.potion(
                        PotionType.REGEN, PotionEffectType.REGENERATION, 20 * 33, 0,
                        true, (short) 0, "§dRégénération §f1 §833s"
                ),
                PvPKitsItemFactory.potion(
                        PotionType.INSTANT_HEAL, PotionEffectType.HEAL, 0, 0,
                        true, (short) 16453, "§dInstant health §f1"
                ),
                PvPKitsItemFactory.potion(
                        PotionType.INSTANT_HEAL, PotionEffectType.HEAL, 0, 1,
                        true, (short) 16421, "§dInstant health §c2"
                )
        );
    }

    @Override
    public void openCSChoiceMenu(Player player) {
        CSChoiceInv.open(
                player,
                getType().getDisplayName(),
                new CustomItemStack(Material.GOLDEN_APPLE)
                        .setDisplayName(Choice.REGENERATION.getDisplayName())
                        .setLore("§fAttribue §5§lR§dénération §fIII", "§fpendant 7 secondes à toute votre équipe.").build(),
                "§6§lCapacité spéciale de votre " + getType().getDisplayName(),
                Arrays.asList(
                        "§fChoisissez entre " + Choice.REGENERATION.getDisplayName(),
                        "§fou " + Choice.REANIMATION.getDisplayName() + "§f."
                ),
                new CustomItemStack(Material.NETHER_STAR)
                        .setDisplayName(Choice.REANIMATION.getDisplayName())
                        .setLore("§fPermet de ressusciter un membre mort", "§fde votre équipe au prochain clic.").build(),
                () -> {
                    this.choice = Choice.REGENERATION;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                },
                () -> {
                    this.choice = Choice.REANIMATION;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                }
        );
    }

    @Override
    public boolean activateCS(Player player) {
        PKTeam team = owner.getPKTeam();
        if (team == null || this.choice == null) return false;

        if (this.choice == Choice.REGENERATION) {
            PotionEffect regen = new PotionEffect(PotionEffectType.REGENERATION, 20 * 7, 2);
            for (PKPlayer ally : team.getAlivePlayers()) {
                Player allyPlayer = ally.getPlayer();
                if (allyPlayer == null || !allyPlayer.isOnline()) continue;
                allyPlayer.addPotionEffect(regen, true);
                allyPlayer.sendMessage(Plugin.getPrefix() + player.getDisplayName()
                        + " §dutilise " + Choice.REGENERATION.getDisplayName() + " §dsur vous !");
                allyPlayer.playSound(allyPlayer.getLocation(), Sound.DONKEY_IDLE, 1.0f, 1.0f);
                player.sendMessage(Plugin.getPrefix() + allyPlayer.getDisplayName() + " §dest en train de se faire §lHEAL §r§d!");
            }
            return true;
        }

        if (this.choice == Choice.REANIMATION) {
            if (team.getEliminatedOnlinePlayers().isEmpty()) {
                player.sendMessage(Plugin.getPrefix() + "§cAucun coéquipier mort à ressusciter pour le moment !");
                player.playSound(player.getLocation(), Sound.ITEM_BREAK, 1.0f, 1.0f);
                return false;
            }
            DeadTeammateReviveInv.open(player, game, owner, team);
            return true;
        }

        return false;
    }
}
