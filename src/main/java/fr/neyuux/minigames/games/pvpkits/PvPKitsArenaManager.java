package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.Plugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Zombie;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Gère le spawn aléatoire sécurisé sur les îles, le suivi des blocs modifiés,
 * le suivi des entités invoquées et le rollback complet de l'arène {@code "PvPKits"}.
 */
public class PvPKitsArenaManager {

    private static final int ISLAND_SPAWN_RADIUS = 10;
    private static final int ISLAND_SPAWN_MAX_ATTEMPTS = 40;
    private static final int ISLAND_SPAWN_VERTICAL_SEARCH = 6;

    private final Map<BlockKey, BlockState> originalStates = new HashMap<>();
    private final Deque<BlockKey> modifiedOrder = new ArrayDeque<>();
    private final Set<BlockKey> playerPlacedBlocks = new HashSet<>();
    private final Set<Entity> trackedEntities = new HashSet<>();

    /**
     * Recherche une position aléatoire sûre (bloc solide non liquide + 2 blocs d'air au-dessus)
     * autour du {@code spawnIle} de l'équipe, avec repli sur le spawn exact.
     */
    public Location findRandomSafeIslandSpawn(PKTeamPreset preset) {
        Location center = preset.getIslandSpawnLocation();
        World world = center.getWorld();
        if (world == null) {
            return center;
        }

        int baseX = center.getBlockX();
        int baseY = center.getBlockY();
        int baseZ = center.getBlockZ();

        for (int attempt = 0; attempt < ISLAND_SPAWN_MAX_ATTEMPTS; attempt++) {
            int dx = Plugin.RANDOM.nextInt(ISLAND_SPAWN_RADIUS * 2 + 1) - ISLAND_SPAWN_RADIUS;
            int dz = Plugin.RANDOM.nextInt(ISLAND_SPAWN_RADIUS * 2 + 1) - ISLAND_SPAWN_RADIUS;
            if (dx * dx + dz * dz > ISLAND_SPAWN_RADIUS * ISLAND_SPAWN_RADIUS) {
                continue;
            }

            int x = baseX + dx;
            int z = baseZ + dz;
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                world.loadChunk(x >> 4, z >> 4);
            }

            for (int dy = ISLAND_SPAWN_VERTICAL_SEARCH; dy >= -ISLAND_SPAWN_VERTICAL_SEARCH; dy--) {
                int y = baseY + dy;
                if (y <= 5 || y >= world.getMaxHeight() - 3) continue;

                Block ground = world.getBlockAt(x, y - 1, z);
                Block feet = world.getBlockAt(x, y, z);
                Block head = world.getBlockAt(x, y + 1, z);

                if (isSafeGround(ground.getType()) && isPassable(feet.getType()) && isPassable(head.getType())) {
                    return new Location(world, x + 0.5, y, z + 0.5, center.getYaw(), center.getPitch());
                }
            }
        }

        return center;
    }

    private boolean isSafeGround(Material mat) {
        return mat != null
                && mat.isSolid()
                && mat != Material.AIR
                && mat != Material.LAVA
                && mat != Material.STATIONARY_LAVA
                && mat != Material.WATER
                && mat != Material.STATIONARY_WATER
                && mat != Material.FIRE
                && mat != Material.CACTUS
                && mat != Material.TNT;
    }

    private boolean isPassable(Material mat) {
        return mat == Material.AIR || mat == Material.LONG_GRASS || mat == Material.DEAD_BUSH;
    }

    /**
     * Sauvegarde l'état original d'un bloc avant modification si non déjà enregistré.
     */
    public void snapshotBlockIfAbsent(Block block) {
        if (block == null) return;
        BlockKey key = BlockKey.of(block);
        if (!this.originalStates.containsKey(key)) {
            this.originalStates.put(key, block.getState());
            this.modifiedOrder.addLast(key);
        }
    }

    /**
     * Marque un bloc comme posé par un joueur ou une capacité (donc cassable/brûlable).
     */
    public void recordPlayerPlacedBlock(Block block) {
        if (block == null) return;
        snapshotBlockIfAbsent(block);
        this.playerPlacedBlocks.add(BlockKey.of(block));
    }

    public boolean isPlayerPlacedBlock(Block block) {
        return block != null && this.playerPlacedBlocks.contains(BlockKey.of(block));
    }

    public void unmarkPlayerPlacedBlock(Block block) {
        if (block == null) return;
        this.playerPlacedBlocks.remove(BlockKey.of(block));
    }

    public void trackEntity(Entity entity) {
        if (entity != null) {
            this.trackedEntities.add(entity);
        }
    }

    /**
     * Restaure intégralement tous les blocs modifiés dans l'ordre inverse et supprime
     * toutes les entités temporaires générées pendant la partie.
     */
    public void restoreArena() {
        while (!this.modifiedOrder.isEmpty()) {
            BlockKey key = this.modifiedOrder.removeLast();
            BlockState state = this.originalStates.get(key);
            if (state != null) {
                state.update(true, false);
            }
        }
        this.originalStates.clear();
        this.playerPlacedBlocks.clear();

        for (Entity entity : this.trackedEntities) {
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
        this.trackedEntities.clear();

        World world = PvPKitsLocations.getWorld();
        if (world != null) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Arrow
                        || entity instanceof Zombie
                        || entity instanceof TNTPrimed
                        || entity instanceof Item) {
                    entity.remove();
                }
            }
        }
    }

    private static final class BlockKey {
        private final String worldName;
        private final int x;
        private final int y;
        private final int z;

        private BlockKey(String worldName, int x, int y, int z) {
            this.worldName = worldName;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        static BlockKey of(Block block) {
            return new BlockKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BlockKey)) return false;
            BlockKey that = (BlockKey) o;
            return x == that.x && y == that.y && z == that.z && Objects.equals(worldName, that.worldName);
        }

        @Override
        public int hashCode() {
            return Objects.hash(worldName, x, y, z);
        }
    }
}
