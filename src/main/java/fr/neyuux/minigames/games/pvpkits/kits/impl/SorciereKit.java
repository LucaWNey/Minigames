package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.games.pvpkits.inventories.CSChoiceInv;
import fr.neyuux.minigames.games.pvpkits.inventories.TeamTargetSelectorInv;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.Potion;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Arrays;

public class SorciereKit extends Kit {

    public enum Choice {
        CORBEAU_NIQUEUR("§5§lC§c§lorbeau §5§lN§c§liqueur"),
        EMPOISONNEMENT("§2§lE§5mpoisonnement");

        @Getter
        private final String displayName;

        Choice(String displayName) {
            this.displayName = displayName;
        }
    }

    private static final int GENERATOR_COOLDOWN_SECONDS = 30;

    @Getter
    private Choice choice;
    private int generatorCooldown = -1;

    public SorciereKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.SORCIERE;
    }

    @Override
    public String getActiveAbilityName() {
        return (choice != null) ? choice.getDisplayName() : getType().getDisplayName();
    }

    @Override
    public boolean shouldConsumeCSOnActivate() {
        return this.choice != Choice.EMPOISONNEMENT;
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        Color purple = Color.fromBGR(0x84538b);

        inv.setHelmet(PvPKitsItemFactory.armor(
                Material.LEATHER_HELMET, "§2Casque " + getType().getDisplayName(), purple,
                Enchantment.PROTECTION_ENVIRONMENTAL, 3
        ));
        inv.setChestplate(PvPKitsItemFactory.armor(
                Material.DIAMOND_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));
        inv.setLeggings(PvPKitsItemFactory.armor(
                Material.LEATHER_LEGGINGS, "§bPantalon " + getType().getDisplayName(), purple,
                Enchantment.PROTECTION_ENVIRONMENTAL, 5
        ));
        inv.setBoots(PvPKitsItemFactory.armor(
                Material.DIAMOND_BOOTS, "§aBottes " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2
        ));

        inv.addItem(
                PvPKitsItemFactory.item(
                        Material.WOOD_SWORD, 1, (short) 0,
                        "§4Épée " + getType().getDisplayName(), null, false,
                        Enchantment.DAMAGE_ALL, 4
                ),
                PvPKitsItemFactory.item(
                        Material.DISPENSER, 1, (short) 0,
                        "§6Générateur de §c§lPotions " + getType().getDisplayName(),
                        Arrays.asList(
                                "§aDonne une potion de §4dégâts instantanés",
                                "§aau joueur.",
                                "§e§l30 sec §cde cooldown.",
                                "§7§oAffiché au niveau des levels"
                        ),
                        true,
                        Enchantment.DURABILITY, 1
                ),
                PvPKitsItemFactory.potion(PotionType.WEAKNESS, PotionEffectType.WEAKNESS, 400, 0, true, (short) 0, "§8Weakness §820s"),
                PvPKitsItemFactory.potion(PotionType.SLOWNESS, PotionEffectType.SLOW, 400, 0, true, (short) 0, "§7Slowness §820s"),
                PvPKitsItemFactory.potion(PotionType.INSTANT_DAMAGE, PotionEffectType.HARM, 0, 0, true, (short) 16398, "§4Instant damage §f1"),
                PvPKitsItemFactory.potion(PotionType.INSTANT_DAMAGE, PotionEffectType.HARM, 0, 1, true, (short) 16460, "§4Instant damage §c2")
        );
    }

    @Override
    public void onPreparationComplete(Player player) {
        startGeneratorCooldown(player);
    }

    private void startGeneratorCooldown(Player player) {
        this.generatorCooldown = GENERATOR_COOLDOWN_SECONDS;
        player.setLevel(GENERATOR_COOLDOWN_SECONDS);
        player.setExp(1.0f);
    }

    @Override
    public void onSecondTick(Player player) {
        if (this.generatorCooldown > 0) {
            this.generatorCooldown--;
            player.setLevel(this.generatorCooldown);
            player.setExp(Math.max(0.0f, Math.min(1.0f, (float) this.generatorCooldown / GENERATOR_COOLDOWN_SECONDS)));
        } else if (this.generatorCooldown == 0) {
            this.generatorCooldown = -1;
            player.setLevel(0);
            player.setExp(0.0f);
        }
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.DISPENSER) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        if (this.generatorCooldown > 0) {
            NMSUtils.sendActionBar(player, Plugin.getPrefix() + "§cGénérateur prêt dans §e" + this.generatorCooldown + "s§c.");
            return;
        }

        Potion pot = new Potion(PotionType.INSTANT_DAMAGE, 1);
        pot.setSplash(true);
        ItemStack splash = pot.toItemStack(1);
        ItemMeta meta = splash.getItemMeta();
        meta.setDisplayName("§4Instant damage §f1");
        splash.setItemMeta(meta);

        player.getInventory().addItem(splash);
        player.updateInventory();
        player.playSound(player.getLocation(), Sound.ITEM_PICKUP, 1.0f, 1.0f);
        startGeneratorCooldown(player);
    }

    @Override
    public void openCSChoiceMenu(Player player) {
        CSChoiceInv.open(
                player,
                getType().getDisplayName(),
                new CustomItemStack(Material.POISONOUS_POTATO)
                        .setDisplayName(Choice.CORBEAU_NIQUEUR.getDisplayName())
                        .setLore("§fInflige §4§l3\u2764 §fd'un seul coup à tous les ennemis.", "§fNe peut pas tuer.").build(),
                "§6§lCapacité spéciale de votre " + getType().getDisplayName(),
                Arrays.asList(
                        "§fChoisissez entre " + Choice.CORBEAU_NIQUEUR.getDisplayName(),
                        "§fou " + Choice.EMPOISONNEMENT.getDisplayName() + "§f."
                ),
                new CustomItemStack(Material.RAW_FISH)
                        .setDisplayName(Choice.EMPOISONNEMENT.getDisplayName())
                        .setLore("§fRetire §4§l2\u2764 permanents §fet donne", "§2Poison 10s §fà un ennemi choisi.").build(),
                () -> {
                    this.choice = Choice.CORBEAU_NIQUEUR;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                },
                () -> {
                    this.choice = Choice.EMPOISONNEMENT;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                }
        );
    }

    @Override
    public boolean activateCS(Player player) {
        if (this.choice == null) return false;

        if (this.choice == Choice.CORBEAU_NIQUEUR) {
            NumberFormat format = NumberFormat.getInstance();
            format.setRoundingMode(RoundingMode.DOWN);
            format.setMaximumFractionDigits(1);

            for (PKPlayer target : game.getAlivePlayers()) {
                if (target.isSameTeam(owner) || target.equals(owner)) continue;
                Player targetPlayer = target.getPlayer();
                if (targetPlayer == null || !targetPlayer.isOnline()) continue;

                double nextHp = Math.max(0.5, targetPlayer.getHealth() - 6.0);
                targetPlayer.setHealth(nextHp);
                targetPlayer.sendMessage(Plugin.getPrefix() + player.getDisplayName()
                        + " §ca utilisé " + Choice.CORBEAU_NIQUEUR.getDisplayName() + " §csur vous !");
                targetPlayer.playSound(targetPlayer.getLocation(), Sound.SPLASH, 1.0f, 1.0f);
                player.sendMessage(Plugin.getPrefix() + targetPlayer.getDisplayName()
                        + " §cest maintenant à §4§l" + format.format(nextHp / 2.0) + " \u2764");
            }
            return true;
        }

        if (this.choice == Choice.EMPOISONNEMENT) {
            TeamTargetSelectorInv.openTeamMenu(
                    player,
                    game,
                    owner.getPKTeam(),
                    "§fTeam du §cjoueur",
                    target -> "§fFait perdre §42\u2764 permanents §fet donne §2Poison 10s§f.",
                    target -> {
                        Player targetPlayer = target.getPlayer();
                        if (targetPlayer == null || !targetPlayer.isOnline()) return;

                        double newMax = Math.max(2.0, targetPlayer.getMaxHealth() - 4.0);
                        targetPlayer.setMaxHealth(newMax);
                        targetPlayer.setHealth(Math.min(targetPlayer.getHealth(), newMax));
                        targetPlayer.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 20 * 10, 0), true);
                        target.recordAttributedHit(owner.getPlayerUuid(), "poison de sorcière");

                        targetPlayer.sendMessage(Plugin.getPrefix() + player.getDisplayName()
                                + " §ca utilisé " + Choice.EMPOISONNEMENT.getDisplayName()
                                + " §csur vous ! Vous perdez §42\u2764 permanents §cet obtenez §2Poison 10s§c.");
                        player.sendMessage(Plugin.getPrefix() + targetPlayer.getDisplayName() + " §aa été §2§lEmpoisonné §a!");
                        targetPlayer.playSound(targetPlayer.getLocation(), Sound.VILLAGER_HIT, 1.0f, 1.0f);
                        player.playSound(player.getLocation(), Sound.VILLAGER_YES, 1.0f, 1.0f);
                        owner.setCSState(CSState.USED);
                        owner.addCsUse();
                    }
            );
            return true;
        }

        return false;
    }
}
