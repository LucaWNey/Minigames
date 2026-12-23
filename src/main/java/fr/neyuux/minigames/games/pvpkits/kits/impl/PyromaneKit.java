package fr.neyuux.minigames.games.pvpkits.kits.impl;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsArenaManager;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.games.pvpkits.inventories.CSChoiceInv;
import fr.neyuux.minigames.games.pvpkits.items.PvPKitsItemFactory;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.Potion;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class PyromaneKit extends Kit {

    public enum Choice {
        TOURBILLON_DE_LAVE("§6§lT§eourbillon de §6§lL§6ave"),
        INFLAMMATION_VAMPIRIQUE("§6§lI§enflammation §4§lV§5ampirique");

        @Getter
        private final String displayName;

        Choice(String displayName) {
            this.displayName = displayName;
        }
    }

    private static final int WHIRLWIND_DURATION_SECONDS = 12;

    @Getter
    private Choice choice;
    private final List<Block> placedBlocks = new ArrayList<>();
    private final List<Block> whirlwindBlocks = new ArrayList<>();
    private int whirlwindTimer = -1;

    public PyromaneKit(PvPKitsGame game, PKPlayer owner) {
        super(game, owner);
    }

    @Override
    public KitType getType() {
        return KitType.PYROMANE;
    }

    @Override
    public String getActiveAbilityName() {
        return (choice != null) ? choice.getDisplayName() : getType().getDisplayName();
    }

    @Override
    public void equip(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.setHelmet(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_HELMET, "§2Casque " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_FIRE, 2,
                Enchantment.PROTECTION_ENVIRONMENTAL, 1
        ));
        inv.setChestplate(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_CHESTPLATE, "§1Plastron " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 2,
                Enchantment.PROTECTION_FIRE, 2
        ));
        inv.setLeggings(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_LEGGINGS, "§bPantalon " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 4,
                Enchantment.PROTECTION_FIRE, 3
        ));
        inv.setBoots(PvPKitsItemFactory.armor(
                Material.CHAINMAIL_BOOTS, "§aBottes " + getType().getDisplayName(), null,
                Enchantment.PROTECTION_ENVIRONMENTAL, 4,
                Enchantment.PROTECTION_FIRE, 4,
                Enchantment.PROTECTION_PROJECTILE, 2
        ));

        inv.addItem(
                PvPKitsItemFactory.item(
                        Material.STONE_SWORD, 1, (short) 0,
                        "§4Épée " + getType().getDisplayName(), null, false,
                        Enchantment.FIRE_ASPECT, 1,
                        Enchantment.DAMAGE_ALL, 2
                ),
                PvPKitsItemFactory.item(
                        Material.BOW, 1, (short) 0,
                        "§cArc " + getType().getDisplayName(), null, false,
                        Enchantment.ARROW_FIRE, 1
                ),
                PvPKitsItemFactory.item(
                        Material.FLINT_AND_STEEL, 1, (short) 0,
                        "§6Briquet " + getType().getDisplayName(), null, false
                ),
                PvPKitsItemFactory.item(Material.ARROW, 16, (short) 0, null, null, false)
        );
    }

    @Override
    public void openCSChoiceMenu(Player player) {
        ItemStack left = new CustomItemStack(Material.BLAZE_ROD)
                .setDisplayName(Choice.TOURBILLON_DE_LAVE.getDisplayName())
                .setLore(
                        "§fFait apparaître de la lave autour",
                        "§fdu joueur. Du feu spawn aussi",
                        "§fdans les environs proches.",
                        "§fLe tout s'enlève 12s après activation."
                ).build();

        ItemStack right = new ItemStack(Material.POTION);
        Potion pot = new Potion(PotionType.FIRE_RESISTANCE);
        pot.setSplash(false);
        pot.apply(right);
        ItemMeta meta = right.getItemMeta();
        meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS);
        meta.setDisplayName(Choice.INFLAMMATION_VAMPIRIQUE.getDisplayName());
        meta.setLore(Arrays.asList(
                "§fMet la durabilité du briquet à §e10§f.",
                "§fSi le joueur prend des dégâts de feu,",
                "§fils sont convertis en régénération."
        ));
        right.setItemMeta(meta);

        CSChoiceInv.open(
                player,
                getType().getDisplayName(),
                left,
                "§6§lCapacité spéciale de votre " + getType().getDisplayName(),
                Arrays.asList(
                        "§fChoisissez entre " + Choice.TOURBILLON_DE_LAVE.getDisplayName(),
                        "§fou " + Choice.INFLAMMATION_VAMPIRIQUE.getDisplayName() + "§f."
                ),
                right,
                () -> {
                    this.choice = Choice.TOURBILLON_DE_LAVE;
                    owner.setCSState(CSState.READY);
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                },
                () -> {
                    this.choice = Choice.INFLAMMATION_VAMPIRIQUE;
                    owner.setCSState(CSState.USED);
                    owner.addCsUse();
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                    NMSUtils.sendActionBar(player, Plugin.getPrefix() + "La capacité " + this.choice.getDisplayName() + " §fa été choisie !");
                    nerfFlintAndSteel(player);
                    clearPlacedBlocks();
                }
        );
    }

    private void nerfFlintAndSteel(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && item.getType() == Material.FLINT_AND_STEEL) {
                ItemStack limited = new ItemStack(Material.FLINT_AND_STEEL, 1, (short) 54);
                ItemMeta meta = limited.getItemMeta();
                meta.setDisplayName("§6Briquet " + getType().getDisplayName());
                limited.setItemMeta(meta);
                inv.setItem(i, limited);
            }
        }
        player.updateInventory();
    }

    public void trackPlacedBlock(Block block) {
        if (block != null) {
            this.placedBlocks.add(block);
        }
    }

    private void clearPlacedBlocks() {
        for (Block b : this.placedBlocks) {
            if (b.getType() == Material.FIRE) {
                b.setType(Material.AIR);
            }
        }
        this.placedBlocks.clear();
    }

    @Override
    public boolean activateCS(Player player) {
        if (this.choice != Choice.TOURBILLON_DE_LAVE) {
            return false;
        }

        World world = player.getWorld();
        int bx = player.getLocation().getBlockX();
        int by = player.getLocation().getBlockY();
        int bz = player.getLocation().getBlockZ();
        player.teleport(new Location(world, bx + 0.5, by, bz + 0.5, player.getLocation().getYaw(), player.getLocation().getPitch()));

        clearWhirlwindBlocks();
        this.whirlwindTimer = WHIRLWIND_DURATION_SECONDS;

        int[][] lavaOffsets = {
                {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
                {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1},
                {0, 2, 0}
        };
        for (int[] off : lavaOffsets) {
            placeWhirlwindBlock(world, bx + off[0], by + off[1], bz + off[2], Material.STATIONARY_LAVA);
        }

        for (int r = 1; r <= 6; r++) {
            if (r >= 2) {
                placeWhirlwindBlock(world, bx + r, by, bz, Material.FIRE);
                placeWhirlwindBlock(world, bx - r, by, bz, Material.FIRE);
                placeWhirlwindBlock(world, bx, by, bz + r, Material.FIRE);
                placeWhirlwindBlock(world, bx, by, bz - r, Material.FIRE);
            }
            if (r <= 5) {
                placeWhirlwindBlock(world, bx + r, by, bz + r, Material.FIRE);
                placeWhirlwindBlock(world, bx - r, by, bz - r, Material.FIRE);
            }
        }

        Location baseLoc = player.getLocation();
        for (int deg = 0; deg < 360; deg += 10) {
            double rad = Math.toRadians(deg);
            Location fx = baseLoc.clone().add(Math.sin(rad) * 5.0, 0.0, Math.cos(rad) * 5.0);
            world.playEffect(fx, Effect.STEP_SOUND, 51);
        }
        player.playSound(player.getLocation(), Sound.LAVA, 1.0f, 1.0f);
        return true;
    }

    private void placeWhirlwindBlock(World world, int x, int y, int z, Material material) {
        Block target = world.getBlockAt(x, y, z);
        Block below = world.getBlockAt(x, y - 1, z);
        if (target.getType() == Material.AIR && below.getType() != Material.AIR) {
            PvPKitsArenaManager arena = game.getArenaManager();
            arena.recordPlayerPlacedBlock(target);
            target.setType(material, false);
            this.whirlwindBlocks.add(target);
        }
    }

    @Override
    public void onSecondTick(Player player) {
        if (this.whirlwindTimer > 0) {
            this.whirlwindTimer--;
            NMSUtils.sendActionBar(player, Plugin.getPrefix()
                    + "§fFin de " + Choice.TOURBILLON_DE_LAVE.getDisplayName() + " §fdans §6§l" + this.whirlwindTimer + "§fs !");
        } else if (this.whirlwindTimer == 0) {
            clearWhirlwindBlocks();
        }
    }

    @Override
    public void onTakeDamage(EntityDamageEvent event) {
        if (this.choice != Choice.INFLAMMATION_VAMPIRIQUE || !(event.getEntity() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getEntity();
        double divisor;
        switch (event.getCause()) {
            case FIRE:
                divisor = 20.0;
                break;
            case FIRE_TICK:
                divisor = 10.0;
                break;
            case LAVA:
                divisor = 9.0;
                break;
            default:
                return;
        }
        double heal = event.getDamage() / divisor;
        event.setCancelled(true);
        player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + heal));
        player.playSound(player.getLocation(), Sound.PISTON_EXTEND, 0.6f, 1.0f);
    }

    private void clearWhirlwindBlocks() {
        this.whirlwindTimer = -1;
        for (Block b : this.whirlwindBlocks) {
            if (b.getType() == Material.STATIONARY_LAVA || b.getType() == Material.LAVA || b.getType() == Material.FIRE) {
                b.setType(Material.AIR, false);
                game.getArenaManager().unmarkPlayerPlacedBlock(b);
            }
        }
        this.whirlwindBlocks.clear();
    }

    @Override
    public void cleanup() {
        clearWhirlwindBlocks();
        this.placedBlocks.clear();
    }
}
