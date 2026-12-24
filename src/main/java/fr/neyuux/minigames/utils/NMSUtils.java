package fr.neyuux.minigames.utils;

import fr.neyuux.minigames.Plugin;
import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftEntity;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftLivingEntity;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_8_R3.util.CraftChatMessage;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.logging.Level;

public final class NMSUtils {

    private static final Field TAB_FOOTER_FIELD;

    static {
        Field footerField = null;
        try {
            footerField = PacketPlayOutPlayerListHeaderFooter.class.getDeclaredField("b");
            footerField.setAccessible(true);
        } catch (NoSuchFieldException e) {
            Bukkit.getLogger().log(Level.SEVERE, "[NMSUtils] Champ footer introuvable", e);
        }
        TAB_FOOTER_FIELD = footerField;
    }

    private NMSUtils() {
    }

    public static void sendPacket(Player player, Packet<?> packet) {
        if (player == null || !player.isOnline() || packet == null) return;
        PlayerConnection conn = ((CraftPlayer) player).getHandle().playerConnection;
        if (conn != null) {
            conn.sendPacket(packet);
        }
    }

    public static void sendPacket(Collection<Player> players, Packet<?> packet) {
        for (Player player : players) {
            sendPacket(player, packet);
        }
    }

    /**
     * Cache une entité pour un joueur précis (utile pour Backroom).
     */
    public static void hideEntity(Player viewer, Entity target) {
        if (viewer == null || target == null) return;
        sendPacket(viewer, new PacketPlayOutEntityDestroy(target.getEntityId()));
    }

    /**
     * Réaffiche une LivingEntity précédemment cachée pour un joueur précis.
     */
    public static void showLivingEntity(Player viewer, LivingEntity target) {
        if (viewer == null || target == null) return;
        EntityLiving nmsEntity = ((CraftLivingEntity) target).getHandle();
        sendPacket(viewer, new PacketPlayOutSpawnEntityLiving(nmsEntity));
    }

    /**
     * Réaffiche un joueur caché dans la TabList sans le réafficher dans le monde.
     */
    public static void addToTabList(Player viewer, Player target) {
        if (viewer == null || !viewer.isOnline() || target == null) return;
        EntityPlayer nmsTarget = ((CraftPlayer) target).getHandle();
        sendPacket(viewer, new PacketPlayOutPlayerInfo(
                PacketPlayOutPlayerInfo.EnumPlayerInfoAction.ADD_PLAYER,
                nmsTarget
        ));
    }

    /**
     * Retire tous les joueurs visibles dans le même monde de la liste de tracking du viewer.
     */
    public static void untrackVisiblePlayersForViewer(Player viewer) {
        if (viewer == null || !viewer.isOnline()) return;
        EntityPlayer nmsViewer = ((CraftPlayer) viewer).getHandle();
        if (!(nmsViewer.world instanceof WorldServer)) return;

        EntityTracker tracker = ((WorldServer) nmsViewer.world).getTracker();
        for (Player target : viewer.getWorld().getPlayers()) {
            if (target.equals(viewer) || !viewer.canSee(target)) continue;
            EntityTrackerEntry entry = tracker.trackedEntities.get(((CraftPlayer) target).getHandle().getId());
            if (entry != null && entry.trackedPlayers.contains(nmsViewer)) {
                entry.clear(nmsViewer);
            }
        }
    }

    /**
     * Réévalue le tracking des joueurs visibles dans le même monde pour le viewer.
     */
    public static void updateVisiblePlayersForViewer(Player viewer) {
        if (viewer == null || !viewer.isOnline()) return;
        EntityPlayer nmsViewer = ((CraftPlayer) viewer).getHandle();
        if (!(nmsViewer.world instanceof WorldServer)) return;

        EntityTracker tracker = ((WorldServer) nmsViewer.world).getTracker();
        for (Player target : viewer.getWorld().getPlayers()) {
            if (target.equals(viewer) || !viewer.canSee(target)) continue;
            EntityTrackerEntry entry = tracker.trackedEntities.get(((CraftPlayer) target).getHandle().getId());
            if (entry != null) {
                entry.updatePlayer(nmsViewer);
            }
        }
    }

    /**
     * Force la resynchronisation des entités joueurs visibles pour un viewer après téléportation.
     */
    public static void refreshViewerAfterTeleport(Player viewer) {
        if (viewer == null || !viewer.isOnline()) return;
        untrackVisiblePlayersForViewer(viewer);

        Plugin plugin = Plugin.getInstance();
        if (plugin == null || !plugin.isEnabled()) return;

        Bukkit.getScheduler().runTaskLater(plugin, () -> updateVisiblePlayersForViewer(viewer), 2L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> updateVisiblePlayersForViewer(viewer), 10L);
    }

    /**
     * Force la resynchronisation des entités joueurs pour tous les viewers connectés après téléportation.
     */
    public static void refreshAllViewersAfterTeleport() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            untrackVisiblePlayersForViewer(p);
        }

        Plugin plugin = Plugin.getInstance();
        if (plugin == null || !plugin.isEnabled()) return;

        Runnable refreshAll = () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                updateVisiblePlayersForViewer(p);
            }
        };
        Bukkit.getScheduler().runTaskLater(plugin, refreshAll, 2L);
        Bukkit.getScheduler().runTaskLater(plugin, refreshAll, 10L);
    }

    /**
     * Force la resynchronisation d'un joueur cible auprès de tous les viewers qui peuvent le voir.
     */
    public static void refreshTargetForAllViewers(Player target) {
        if (target == null || !target.isOnline()) return;
        EntityPlayer nmsTarget = ((CraftPlayer) target).getHandle();
        if (!(nmsTarget.world instanceof WorldServer)) return;

        EntityTracker tracker = ((WorldServer) nmsTarget.world).getTracker();
        EntityTrackerEntry entry = tracker.trackedEntities.get(nmsTarget.getId());
        if (entry == null) return;

        for (Player viewer : target.getWorld().getPlayers()) {
            if (viewer.equals(target) || !viewer.canSee(target)) continue;
            EntityPlayer nmsViewer = ((CraftPlayer) viewer).getHandle();
            if (entry.trackedPlayers.contains(nmsViewer)) {
                entry.clear(nmsViewer);
            }
        }

        Plugin plugin = Plugin.getInstance();
        if (plugin == null || !plugin.isEnabled()) return;

        Runnable updateTarget = () -> {
            if (!target.isOnline()) return;
            EntityPlayer currentNmsTarget = ((CraftPlayer) target).getHandle();
            if (!(currentNmsTarget.world instanceof WorldServer)) return;
            EntityTrackerEntry currentEntry = ((WorldServer) currentNmsTarget.world).getTracker()
                    .trackedEntities.get(currentNmsTarget.getId());
            if (currentEntry == null) return;

            for (Player viewer : target.getWorld().getPlayers()) {
                if (viewer.equals(target) || !viewer.isOnline() || !viewer.canSee(target)) continue;
                currentEntry.updatePlayer(((CraftPlayer) viewer).getHandle());
            }
        };
        Bukkit.getScheduler().runTaskLater(plugin, updateTarget, 2L);
        Bukkit.getScheduler().runTaskLater(plugin, updateTarget, 10L);
    }

    /**
     * Ajoute un PathfinderGoal à n'importe quel mob (EntityInsentient).
     */
    public static void addGoal(LivingEntity entity, int priority, PathfinderGoal goal) {
        net.minecraft.server.v1_8_R3.Entity nms = ((CraftEntity) entity).getHandle();
        if (nms instanceof EntityInsentient) {
            ((EntityInsentient) nms).goalSelector.a(priority, goal);
        }
    }

    /**
     * Stoppe immédiatement la navigation en cours d'un mob.
     */
    public static void stopNavigation(LivingEntity entity) {
        net.minecraft.server.v1_8_R3.Entity nms = ((CraftEntity) entity).getHandle();
        if (nms instanceof EntityInsentient) {
            ((EntityInsentient) nms).getNavigation().n();
        }
    }

    public static EntityInsentient asInsentient(LivingEntity entity) {
        net.minecraft.server.v1_8_R3.Entity nms = ((CraftEntity) entity).getHandle();
        return (nms instanceof EntityInsentient) ? (EntityInsentient) nms : null;
    }

    public static void broadcastPacket(Packet<?> packet) {
        if (packet == null) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            sendPacket(player, packet);
        }
    }

    public static byte toAngleByte(float angle) {
        return (byte) ((int) (angle * 256.0F / 360.0F));
    }

    public static void sendActionBar(Player player, String message) {
        if (player == null || !player.isOnline()) return;
        IChatBaseComponent component = new ChatComponentText(message != null ? message : "");
        sendPacket(player, new PacketPlayOutChat(component, (byte) 2));
    }

    public static void sendTitle(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (player == null || !player.isOnline()) return;

        sendPacket(player, new PacketPlayOutTitle(fadeIn, stay, fadeOut));
        if (subtitle != null) {
            sendPacket(player, new PacketPlayOutTitle(
                    PacketPlayOutTitle.EnumTitleAction.SUBTITLE,
                    new ChatComponentText(subtitle)
            ));
        }
        if (title != null) {
            sendPacket(player, new PacketPlayOutTitle(
                    PacketPlayOutTitle.EnumTitleAction.TITLE,
                    new ChatComponentText(title)
            ));
        } else if (subtitle != null) {
            sendPacket(player, new PacketPlayOutTitle(
                    PacketPlayOutTitle.EnumTitleAction.TITLE,
                    new ChatComponentText("")
            ));
        }
    }

    public static void setTabList(Player player, String header, String footer) {
        if (player == null || !player.isOnline()) return;

        PacketPlayOutPlayerListHeaderFooter packet = new PacketPlayOutPlayerListHeaderFooter(
                toTabComponent(header)
        );
        if (TAB_FOOTER_FIELD != null) {
            try {
                TAB_FOOTER_FIELD.set(packet, toTabComponent(footer));
            } catch (IllegalAccessException e) {
                Bukkit.getLogger().log(Level.SEVERE, "[NMSUtils] Impossible de définir le footer du tablist", e);
            }
        }
        sendPacket(player, packet);
    }

    private static IChatBaseComponent toTabComponent(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return new ChatComponentText("");
        }
        IChatBaseComponent[] components = CraftChatMessage.fromString(text, true);
        return (components.length > 0 && components[0] != null) ? components[0] : new ChatComponentText(text);
    }

    public static void setNoAI(LivingEntity entity, boolean noAI) {
        if (entity == null) return;
        net.minecraft.server.v1_8_R3.Entity nms = ((CraftEntity) entity).getHandle();
        if (nms instanceof EntityInsentient) {
            ((EntityInsentient) nms).k(noAI);
            return;
        }
        NBTTagCompound tag = new NBTTagCompound();
        nms.c(tag);
        tag.setInt("NoAI", noAI ? 1 : 0);
        nms.f(tag);
    }

    public static org.bukkit.inventory.ItemStack setItemNbtString(org.bukkit.inventory.ItemStack item, String key, String value) {
        if (item == null || item.getType() == Material.AIR || key == null) return item;
        ItemStack nms = CraftItemStack.asNMSCopy(item);
        if (nms == null) return item;

        NBTTagCompound tag = nms.hasTag() ? nms.getTag() : new NBTTagCompound();
        if (value == null) {
            tag.remove(key);
        } else {
            tag.setString(key, value);
        }
        nms.setTag(tag);
        return CraftItemStack.asBukkitCopy(nms);
    }

    public static String getItemNbtString(org.bukkit.inventory.ItemStack item, String key) {
        if (item == null || item.getType() == Material.AIR || key == null) return null;
        ItemStack nms = CraftItemStack.asNMSCopy(item);
        if (nms == null || !nms.hasTag()) return null;

        NBTTagCompound tag = nms.getTag();
        return tag.hasKey(key) ? tag.getString(key) : null;
    }

    /**
     * Définit le nom affiché dans la TabList via NMS
     * Passer null réinitialise le nom par défaut
     */
    public static void setTabListName(Player target, @Nullable String displayName) {
        if (target == null || !target.isOnline()) return;

        EntityPlayer nmsTarget = ((CraftPlayer) target).getHandle();
        nmsTarget.listName = (displayName != null) ? new ChatComponentText(displayName) : null;

        broadcastPacket(new PacketPlayOutPlayerInfo(
                PacketPlayOutPlayerInfo.EnumPlayerInfoAction.UPDATE_DISPLAY_NAME,
                nmsTarget
        ));
    }
}