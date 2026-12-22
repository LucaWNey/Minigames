package fr.neyuux.minigames.utils;

import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;
import java.util.Iterator;

/**
 * Enderman purement piloté par paquets NMS (jamais ajouté au WorldServer),
 * immunisé contre les chunks non chargés, la difficulté Peaceful et l'EntityTracker.
 */
public class PacketEnderman {

    private final EntityEnderman handle;
    private Location location;
    private final Set<UUID> viewers = new HashSet<>();

    public PacketEnderman(Location initialLocation, @Nullable String customName) {
        this.location = initialLocation.clone();
        WorldServer world = ((CraftWorld) this.location.getWorld()).getHandle();
        this.handle = new EntityEnderman(world);
        if (customName != null) {
            this.handle.setCustomName(customName);
            this.handle.setCustomNameVisible(false);
        }
        this.handle.onGround = true;
        this.handle.a(false);
        applyLocation(this.location);
    }

    private void applyLocation(Location loc) {
        this.handle.setLocation(loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
        this.handle.aK = loc.getYaw();
        this.handle.aI = loc.getYaw();
        this.handle.onGround = true;
    }

    public void setLocation(Location loc) {
        if (loc == null) return;
        this.location = loc.clone();
        applyLocation(this.location);

        PacketPlayOutEntityTeleport teleportPacket = new PacketPlayOutEntityTeleport(this.handle);
        PacketPlayOutEntityHeadRotation headPacket = new PacketPlayOutEntityHeadRotation(
                this.handle, NMSUtils.toAngleByte(this.location.getYaw())
        );
        sendToViewers(teleportPacket, headPacket);
    }

    public void setScreaming(boolean screaming) {
        this.handle.a(screaming);
        PacketPlayOutEntityMetadata metadataPacket = new PacketPlayOutEntityMetadata(
                this.handle.getId(), this.handle.getDataWatcher(), true
        );
        sendToViewers(metadataPacket);
    }

    private static final Set<PacketEnderman> ACTIVE_INSTANCES = Collections.newSetFromMap(
            new ConcurrentHashMap<>()
    );

    public static void onPlayerQuit(UUID uuid) {
        if (uuid == null) return;
        for (PacketEnderman instance : ACTIVE_INSTANCES) {
            instance.viewers.remove(uuid);
        }
    }

    public void showTo(Player viewer) {
        if (viewer == null || !viewer.isOnline()) return;

        ACTIVE_INSTANCES.add(this);
        if (this.viewers.add(viewer.getUniqueId())) {
            NMSUtils.sendPacket(viewer, new PacketPlayOutSpawnEntityLiving(this.handle));
        } else {
            NMSUtils.sendPacket(viewer, new PacketPlayOutEntityTeleport(this.handle));
        }
        NMSUtils.sendPacket(viewer, new PacketPlayOutEntityMetadata(
                this.handle.getId(), this.handle.getDataWatcher(), true
        ));
        NMSUtils.sendPacket(viewer, new PacketPlayOutEntityHeadRotation(
                this.handle, NMSUtils.toAngleByte(this.location.getYaw())
        ));
    }

    public void swingArm() {
        sendToViewers(new PacketPlayOutAnimation(this.handle, 0));
    }

    public void hideFromAll() {
        if (this.viewers.isEmpty()) return;
        sendToViewers(new PacketPlayOutEntityDestroy(this.handle.getId()));
        this.viewers.clear();
    }

    public boolean isVisible() {
        return !this.viewers.isEmpty();
    }

    public void destroy() {
        hideFromAll();
        ACTIVE_INSTANCES.remove(this);
    }

    private void sendToViewers(Packet<?>... packets) {
        Iterator<UUID> it = this.viewers.iterator();
        while (it.hasNext()) {
            UUID uuid = it.next();
            Player viewer = Bukkit.getPlayer(uuid);
            if (viewer == null || !viewer.isOnline()) {
                it.remove();
                continue;
            }
            for (Packet<?> packet : packets) {
                NMSUtils.sendPacket(viewer, packet);
            }
        }
    }
}
