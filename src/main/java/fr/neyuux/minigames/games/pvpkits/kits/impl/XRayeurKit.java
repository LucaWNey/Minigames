package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PKTeam;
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
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class XRayeurKit extends Kit {

    public enum Choice {
        TELEPORT("§b§lT§e§le§b§ll§e§le§b§lp§e§lo§b§lr§e§lt"),
        TP_AURA("§b§lT§e§lP §4Aura");

        @Getter
        private final String displayName;

        Choice(String displayName) {
            this.displayName = displayName;
        }
    }

    @Getter
    private Choice choice;
    private int remainingTps = 3;

    public XRayeurKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.XRAYEUR;
    }

    @Override
    public String getActiveAbilityName() {
        return (choice != null) ? choice.getDisplayName() : getType().getDisplayName();
    }

    @Override
    public boolean shouldConsumeCSOnActivate() {
        return false;
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.setHelmet(PvPKitsItemFactory.armor(Material.DIAMOND_HELMET, "§2Casque " + getType().getDisplayName(), null));
        inv.setChestplate(PvPKitsItemFactory.armor(Material.DIAMOND_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null));
        inv.setLeggings(PvPKitsItemFactory.armor(Material.DIAMOND_LEGGINGS, "§bPantalon " + getType().getDisplayName(), null));
        inv.setBoots(PvPKitsItemFactory.armor(Material.DIAMOND_BOOTS, "§aBottes " + getType().getDisplayName(), null));

        inv.addItem(
                PvPKitsItemFactory.item(Material.DIAMOND_SWORD, 1, (short) 0, "§4Épée " + getType().getDisplayName(), null, false),
                PvPKitsItemFactory.item(Material.DIAMOND_PICKAXE, 1, (short) 0, "§dPioche " + getType().getDisplayName(), null, false, Enchantment.DIG_SPEED, 3),
                PvPKitsItemFactory.item(Material.GOLDEN_APPLE, 5, (short) 0, "§ePomme en Or " + getType().getDisplayName(), null, false),
                PvPKitsItemFactory.item(Material.DIAMOND_BLOCK, 16, (short) 0, null, null, false),
                PvPKitsItemFactory.item(Material.GOLD_BLOCK, 32, (short) 0, null, null, false)
        );
        applyPassives(player);
    }

    @Override
    public void applyPassives(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, Integer.MAX_VALUE, 0, false, false), true);
        player.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, Integer.MAX_VALUE, 0, false, false), true);
    }

    @Override
    public void openCSChoiceMenu(Player player) {
        CSChoiceInv.open(
                player,
                getType().getDisplayName(),
                new CustomItemStack(Material.ENDER_PEARL)
                        .setDisplayName(Choice.TELEPORT.getDisplayName())
                        .setLore("§fTéléporte tous les membres de votre équipe", "§fà un joueur ennemi précis.").build(),
                "§6§lCapacité spéciale de votre " + getType().getDisplayName(),
                Arrays.asList(
                        "§fChoisissez entre " + Choice.TELEPORT.getDisplayName(),
                        "§fou " + Choice.TP_AURA.getDisplayName() + "§f."
                ),
                new CustomItemStack(Material.ENDER_PORTAL_FRAME)
                        .setDisplayName(Choice.TP_AURA.getDisplayName())
                        .setLore("§fVous téléporte aléatoirement à un ennemi.", "§c3 utilisations maximum.").build(),
                () -> {
                    this.choice = Choice.TELEPORT;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                },
                () -> {
                    this.choice = Choice.TP_AURA;
                    owner.setCSState(CSState.READY);
                    player.setLevel(this.remainingTps);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                }
        );
    }

    @Override
    public boolean activateCS(Player player) {
        if (this.choice == null) return false;

        if (this.choice == Choice.TELEPORT) {
            TeamTargetSelectorInv.openTeamMenu(
                    player,
                    game,
                    owner.getPKTeam(),
                    "§fÉquipe de la §btéléportation",
                    target -> "§fTéléporte toute votre équipe à " + target.getName() + "§f.",
                    target -> {
                        Player targetPlayer = target.getPlayer();
                        if (targetPlayer == null || !targetPlayer.isOnline()) return;
                        startTeamTeleport(player, targetPlayer);
                        owner.setCSState(CSState.USED);
                        owner.addCsUse();
                        player.sendMessage(Plugin.getPrefix() + "§fCapacité Spéciale \"" + Choice.TELEPORT.getDisplayName() + "§f\" §cUTILISÉE");
                    }
            );
            return true;
        }

        if (this.choice == Choice.TP_AURA) {
            if (this.remainingTps <= 0) {
                player.sendMessage(Plugin.getPrefix() + "§cVous avez déjà utilisé toutes vos téléportations !");
                player.playSound(player.getLocation(), Sound.ANVIL_BREAK, 1.0f, 1.0f);
                return false;
            }

            List<PKPlayer> candidates = new ArrayList<>();
            for (PKPlayer pkp : game.getAlivePlayers()) {
                if (!pkp.equals(owner) && !pkp.isSameTeam(owner) && pkp.isOnline()) {
                    candidates.add(pkp);
                }
            }
            if (candidates.isEmpty()) {
                player.sendMessage(Plugin.getPrefix() + "§cAucun ennemi disponible pour la téléportation.");
                return false;
            }

            Player target = candidates.get(Plugin.RANDOM.nextInt(candidates.size())).getPlayer();
            if (target == null) return false;

            player.teleport(target);
            player.sendMessage(Plugin.getPrefix() + "§fVous avez été §btéléporté §fà " + target.getDisplayName());
            target.sendMessage(Plugin.getPrefix() + player.getDisplayName() + " §fs'est §btéléporté §fà vous !");
            target.playSound(target.getLocation(), Sound.NOTE_BASS, 1.0f, 1.0f);

            this.remainingTps--;
            owner.addCsUse();
            player.setLevel(this.remainingTps);
            player.sendMessage(Plugin.getPrefix() + "§cTéléportations restantes : §e" + this.remainingTps);
            if (this.remainingTps == 0) {
                player.sendMessage(Plugin.getPrefix() + "§cVous avez utilisé toutes vos téléportations !");
                owner.setCSState(CSState.USED);
            } else {
                owner.setCSState(CSState.READY);
            }
            return true;
        }

        return false;
    }

    private void startTeamTeleport(Player activator, Player target) {
        PKTeam team = owner.getPKTeam();
        if (team == null) return;

        target.sendMessage(Plugin.getPrefix() + activator.getDisplayName() + " §ba utilisé " + Choice.TELEPORT.getDisplayName() + " §bsur vous.");
        target.playSound(target.getLocation(), Sound.GHAST_SCREAM, 1.0f, 1.3f);

        List<PKPlayer> allies = new ArrayList<>(team.getAlivePlayers());
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!game.isRunning() || allies.isEmpty() || !target.isOnline()) {
                    cancel();
                    return;
                }
                PKPlayer next = allies.remove(0);
                Player allyPlayer = next.getPlayer();
                if (allyPlayer != null && allyPlayer.isOnline()) {
                    allyPlayer.teleport(target);
                    allyPlayer.sendMessage(Plugin.getPrefix() + activator.getDisplayName() + " §bvous a téléporté à " + target.getDisplayName());
                    allyPlayer.playSound(target.getLocation(), Sound.ENDERMAN_TELEPORT, 1.0f, 1.0f);
                }
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, 10L);
    }
}
