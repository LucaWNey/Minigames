package fr.neyuux.minigames.games.diamants.traps;

import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public abstract class DAbstractFatalTrap implements DFatalTrap {

    protected final List<Entity> spawnedEntities = new ArrayList<>();
    protected final List<BukkitTask> activeTasks = new ArrayList<>();
    protected final Map<Location, BlockState> savedBlocks = new LinkedHashMap<>();
    protected final Map<UUID, Set<PotionEffectType>> appliedEffects = new HashMap<>();

    protected <T extends Entity> T trackEntity(T entity) {
        if (entity != null) {
            this.spawnedEntities.add(entity);
        }
        return entity;
    }

    protected BukkitTask trackTask(BukkitTask task) {
        if (task != null) {
            this.activeTasks.add(task);
        }
        return task;
    }

    protected void saveBlock(Block block) {
        if (block != null) {
            this.savedBlocks.putIfAbsent(block.getLocation(), block.getState());
        }
    }

    protected void trackEffect(Player player, PotionEffectType type) {
        if (player != null && type != null) {
            this.appliedEffects.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>()).add(type);
        }
    }

    @Override
    public final void cleanup() {
        for (BukkitTask task : this.activeTasks) {
            if (task != null) task.cancel();
        }
        this.activeTasks.clear();

        for (Entity entity : this.spawnedEntities) {
            if (entity != null && !entity.isDead()) {
                entity.remove();
            }
        }
        this.spawnedEntities.clear();

        for (BlockState state : this.savedBlocks.values()) {
            state.update(true, false);
        }
        this.savedBlocks.clear();

        for (Map.Entry<UUID, Set<PotionEffectType>> entry : this.appliedEffects.entrySet()) {
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p != null) {
                for (PotionEffectType type : entry.getValue()) {
                    p.removePotionEffect(type);
                }
            }
        }
        this.appliedEffects.clear();

        onCleanup();
    }

    protected void replaceLaddersWithIronBars(DRoom room) {
        if (room == null || room.getLadderZone() == null) return;

        room.getLadderZone().forEachBlock(block -> {
            Block current = block;
            while (current.getType() == Material.LADDER) {
                saveBlock(current);
                current.setType(Material.IRON_FENCE, false);
                current = current.getRelative(BlockFace.UP);
            }
        });
    }


    protected void onCleanup() {
    }
}