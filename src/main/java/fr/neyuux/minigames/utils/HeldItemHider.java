package fr.neyuux.minigames.utils;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.ChannelPromise;
import net.minecraft.server.v1_8_R3.EntityPlayer;
import net.minecraft.server.v1_8_R3.ItemStack;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityEquipment;
import net.minecraft.server.v1_8_R3.PacketPlayOutNamedEntitySpawn;
import net.minecraft.server.v1_8_R3.PlayerConnection;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import fr.neyuux.minigames.Plugin;
import java.lang.reflect.Modifier;
import java.util.logging.Level;

/**
 * Masque l'item tenu en main (slot 0) de joueurs ciblés aux autres clients non-spectateurs via le pipeline Netty.
 */
public final class HeldItemHider {

    private static final String HANDLER_NAME = "mg_hide_held_item";
    private static final Set<Integer> HIDDEN_ENTITY_IDS = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> SPECTATOR_VIEWERS = ConcurrentHashMap.newKeySet();

    private static final Field EQUIP_ENTITY_ID;
    private static final Field EQUIP_SLOT;
    private static final Field SPAWN_ENTITY_ID;
    private static final Field SPAWN_ITEM;
    private static final Field[] SPAWN_FIELDS;

    static {
        Field equipEntityId = null;
        Field equipSlot = null;
        Field spawnEntityId = null;
        Field spawnItem = null;
        Field[] spawnFields = PacketPlayOutNamedEntitySpawn.class.getDeclaredFields();
        try {
            equipEntityId = PacketPlayOutEntityEquipment.class.getDeclaredField("a");
            equipEntityId.setAccessible(true);
            equipSlot = PacketPlayOutEntityEquipment.class.getDeclaredField("b");
            equipSlot.setAccessible(true);
            spawnEntityId = PacketPlayOutNamedEntitySpawn.class.getDeclaredField("a");
            spawnEntityId.setAccessible(true);
            spawnItem = PacketPlayOutNamedEntitySpawn.class.getDeclaredField("h");
            spawnItem.setAccessible(true);
            for (Field f : spawnFields) {
                f.setAccessible(true);
            }
        } catch (NoSuchFieldException e) {
            Plugin.getInstance().getLogger()
                    .log(Level.SEVERE, "[HeldItemHider] Impossible d'initialiser la réflexion NMS", e);
        }
        EQUIP_ENTITY_ID = equipEntityId;
        EQUIP_SLOT = equipSlot;
        SPAWN_ENTITY_ID = spawnEntityId;
        SPAWN_ITEM = spawnItem;
        SPAWN_FIELDS = spawnFields;
    }

    private HeldItemHider() {
    }

    public static void inject(Player player) {
        if (player == null) return;
        UUID viewerUuid = player.getUniqueId();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            SPECTATOR_VIEWERS.add(viewerUuid);
        } else {
            SPECTATOR_VIEWERS.remove(viewerUuid);
        }

        Channel channel = getChannel(player);
        if (channel == null || !channel.isOpen()) return;

        Runnable task = () -> {
            if (!channel.isOpen()) return;
            ChannelPipeline pipeline = channel.pipeline();
            if (pipeline.get(HANDLER_NAME) == null && pipeline.get("packet_handler") != null) {
                pipeline.addBefore("packet_handler", HANDLER_NAME, createHandler(viewerUuid));
            }
        };

        if (channel.eventLoop().inEventLoop()) {
            task.run();
        } else {
            channel.eventLoop().execute(task);
        }
    }

    public static void injectAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            inject(player);
        }
    }

    public static void uninject(Player player) {
        if (player == null) return;
        SPECTATOR_VIEWERS.remove(player.getUniqueId());

        Channel channel = getChannel(player);
        if (channel == null || !channel.isOpen()) return;

        Runnable task = () -> {
            if (!channel.isOpen()) return;
            ChannelPipeline pipeline = channel.pipeline();
            if (pipeline.get(HANDLER_NAME) != null) {
                pipeline.remove(HANDLER_NAME);
            }
        };

        if (channel.eventLoop().inEventLoop()) {
            task.run();
        } else {
            channel.eventLoop().execute(task);
        }
    }

    public static void uninjectAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            uninject(player);
        }
        SPECTATOR_VIEWERS.clear();
    }

    public static void setSpectatorViewer(Player viewer, boolean spectator) {
        if (viewer == null) return;
        UUID uuid = viewer.getUniqueId();
        if (spectator) {
            if (SPECTATOR_VIEWERS.add(uuid)) {
                sendAllHiddenRealItemsTo(viewer);
            }
        } else {
            if (SPECTATOR_VIEWERS.remove(uuid)) {
                sendAllHiddenNullItemsTo(viewer);
            }
        }
    }

    public static void hide(Player target) {
        if (target == null || !target.isOnline()) return;
        int entityId = target.getEntityId();
        HIDDEN_ENTITY_IDS.add(entityId);

        PacketPlayOutEntityEquipment packet = new PacketPlayOutEntityEquipment(entityId, 0, null);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(target) && !isSpectatorViewer(viewer)) {
                NMSUtils.sendPacket(viewer, packet);
            }
        }
    }

    public static void show(Player target) {
        if (target == null) return;
        if (HIDDEN_ENTITY_IDS.remove(target.getEntityId()) && target.isOnline()) {
            sendRealHeldItem(target);
        }
    }

    public static void clear() {
        if (HIDDEN_ENTITY_IDS.isEmpty()) return;
        Set<Integer> previouslyHidden = new HashSet<>(HIDDEN_ENTITY_IDS);
        HIDDEN_ENTITY_IDS.clear();

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (previouslyHidden.contains(target.getEntityId())) {
                sendRealHeldItem(target);
            }
        }
    }

    private static boolean isSpectatorViewer(Player viewer) {
        return viewer == null
                || viewer.getGameMode() == GameMode.SPECTATOR
                || SPECTATOR_VIEWERS.contains(viewer.getUniqueId());
    }

    private static ItemStack getNmsHeldItem(Player target) {
        org.bukkit.inventory.ItemStack hand = target.getItemInHand();
        return (hand == null || hand.getType() == Material.AIR)
                ? null
                : CraftItemStack.asNMSCopy(hand);
    }

    private static void sendRealHeldItem(Player target) {
        PacketPlayOutEntityEquipment packet = new PacketPlayOutEntityEquipment(
                target.getEntityId(), 0, getNmsHeldItem(target)
        );
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(target) && !isSpectatorViewer(viewer)) {
                NMSUtils.sendPacket(viewer, packet);
            }
        }
    }

    private static void sendAllHiddenRealItemsTo(Player viewer) {
        if (viewer == null || !viewer.isOnline() || HIDDEN_ENTITY_IDS.isEmpty()) return;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (!target.equals(viewer) && HIDDEN_ENTITY_IDS.contains(target.getEntityId())) {
                NMSUtils.sendPacket(viewer, new PacketPlayOutEntityEquipment(
                        target.getEntityId(), 0, getNmsHeldItem(target)
                ));
            }
        }
    }

    private static void sendAllHiddenNullItemsTo(Player viewer) {
        if (viewer == null || !viewer.isOnline() || HIDDEN_ENTITY_IDS.isEmpty()) return;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (!target.equals(viewer) && HIDDEN_ENTITY_IDS.contains(target.getEntityId())) {
                NMSUtils.sendPacket(viewer, new PacketPlayOutEntityEquipment(
                        target.getEntityId(), 0, null
                ));
            }
        }
    }

    private static Channel getChannel(Player player) {
        if (player == null || !player.isOnline()) return null;
        EntityPlayer handle = ((CraftPlayer) player).getHandle();
        PlayerConnection connection = handle.playerConnection;
        if (connection == null || connection.networkManager == null) return null;
        return connection.networkManager.channel;
    }

    private static ChannelOutboundHandlerAdapter createHandler(UUID viewerUuid) {
        return new ChannelOutboundHandlerAdapter() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                if (!HIDDEN_ENTITY_IDS.isEmpty() && !SPECTATOR_VIEWERS.contains(viewerUuid)) {
                    if (msg instanceof PacketPlayOutEntityEquipment
                            && EQUIP_ENTITY_ID != null && EQUIP_SLOT != null) {
                        int entityId = EQUIP_ENTITY_ID.getInt(msg);
                        int slot = EQUIP_SLOT.getInt(msg);
                        if (slot == 0 && HIDDEN_ENTITY_IDS.contains(entityId)) {
                            super.write(ctx, new PacketPlayOutEntityEquipment(entityId, 0, null), promise);
                            return;
                        }
                    } else if (msg instanceof PacketPlayOutNamedEntitySpawn
                            && SPAWN_ENTITY_ID != null && SPAWN_ITEM != null) {
                        int entityId = SPAWN_ENTITY_ID.getInt(msg);
                        if (HIDDEN_ENTITY_IDS.contains(entityId)) {
                            PacketPlayOutNamedEntitySpawn clone = cloneSpawnWithoutHeldItem((PacketPlayOutNamedEntitySpawn) msg);
                            super.write(ctx, clone, promise);
                            return;
                        }
                    }
                }
                super.write(ctx, msg, promise);
            }
        };
    }

    private static PacketPlayOutNamedEntitySpawn cloneSpawnWithoutHeldItem(PacketPlayOutNamedEntitySpawn original)
            throws IllegalAccessException {
        PacketPlayOutNamedEntitySpawn copy = new PacketPlayOutNamedEntitySpawn();
        for (Field field : SPAWN_FIELDS) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if (field == SPAWN_ITEM) {
                field.setInt(copy, 0);
            } else {
                field.set(copy, field.get(original));
            }
        }
        return copy;
    }
}
