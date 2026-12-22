package fr.neyuux.minigames.utils;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import fr.neyuux.minigames.Plugin;
import lombok.Getter;
import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.craftbukkit.v1_8_R3.CraftServer;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class NPC {

    public static final int SLOT_HAND = 0;
    public static final int SLOT_BOOTS = 1;
    public static final int SLOT_LEGGINGS = 2;
    public static final int SLOT_CHESTPLATE = 3;
    public static final int SLOT_HELMET = 4;

    private final EntityPlayer handle;
    @Getter
    private Location location;
    private final Map<Integer, net.minecraft.server.v1_8_R3.ItemStack> equipment = new HashMap<>();
    private final Set<BukkitTask> pendingTasks = new HashSet<>();
    private boolean spawned = false;

    public NPC(String name, Location spawnLocation) {
        this.location = spawnLocation.clone();
        MinecraftServer server = ((CraftServer) Bukkit.getServer()).getServer();
        WorldServer world = ((CraftWorld) spawnLocation.getWorld()).getHandle();
        String safeName = (name == null) ? "" : name;
        if (safeName.length() > 16) {
            safeName = safeName.substring(0, 16);
            if (safeName.endsWith("§")) {
                safeName = safeName.substring(0, 15);
            }
        }
        GameProfile profile = new GameProfile(UUID.randomUUID(), safeName);

        this.handle = new EntityPlayer(server, world, profile, new PlayerInteractManager(world));
        this.handle.setLocation(
                location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch()
        );
    }

    public NPC setEquipment(int slot, ItemStack item) {
        net.minecraft.server.v1_8_R3.ItemStack nmsItem = CraftItemStack.asNMSCopy(item);
        this.equipment.put(slot, nmsItem);
        if (this.spawned) {
            NMSUtils.broadcastPacket(new PacketPlayOutEntityEquipment(this.handle.getId(), slot, nmsItem));
        }
        return this;
    }

    public NPC spawn() {
        if (this.spawned) return this;
        this.spawned = true;

        NMSUtils.broadcastPacket(new PacketPlayOutPlayerInfo(
                PacketPlayOutPlayerInfo.EnumPlayerInfoAction.ADD_PLAYER, this.handle
        ));
        NMSUtils.broadcastPacket(new PacketPlayOutNamedEntitySpawn(this.handle));

        // Active toutes les couches du skin (chapeau, veste, manches, pantalon)
        this.handle.getDataWatcher().watch(10, (byte) 0x7F);
        NMSUtils.broadcastPacket(new PacketPlayOutEntityMetadata(this.handle.getId(), this.handle.getDataWatcher(), true));

        NMSUtils.broadcastPacket(new PacketPlayOutEntityHeadRotation(
                this.handle, NMSUtils.toAngleByte(this.location.getYaw())
        ));

        for (Map.Entry<Integer, net.minecraft.server.v1_8_R3.ItemStack> entry : this.equipment.entrySet()) {
            NMSUtils.broadcastPacket(new PacketPlayOutEntityEquipment(
                    this.handle.getId(), entry.getKey(), entry.getValue()
            ));
        }

        // Retire le NPC du Tab après 1s tout en le gardant visible
        this.pendingTasks.add(new BukkitRunnable() {
            @Override
            public void run() {
                pendingTasks.removeIf(t -> t.getTaskId() == this.getTaskId());
                if (!spawned) return;
                NMSUtils.broadcastPacket(new PacketPlayOutPlayerInfo(
                        PacketPlayOutPlayerInfo.EnumPlayerInfoAction.REMOVE_PLAYER, handle
                ));
            }
        }.runTaskLater(Plugin.getInstance(), 20L));

        return this;
    }

    public void teleport(Location newLocation) {
        if (!this.spawned) return;
        this.location = newLocation.clone();
        this.handle.setLocation(
                location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch()
        );

        NMSUtils.broadcastPacket(new PacketPlayOutEntityTeleport(this.handle));
        NMSUtils.broadcastPacket(new PacketPlayOutEntityHeadRotation(
                this.handle, NMSUtils.toAngleByte(this.location.getYaw())
        ));
    }

    public void swingArm() {
        if (!this.spawned) return;
        NMSUtils.broadcastPacket(new PacketPlayOutAnimation(this.handle, 0));
    }

    public void playHurtAnimation() {
        if (!this.spawned) return;
        NMSUtils.broadcastPacket(new PacketPlayOutEntityStatus(this.handle, (byte) 2));
        this.location.getWorld().playSound(this.location, Sound.HURT_FLESH, 1.0f, 1.0f);
    }

    public void showTo(Player player) {
        if (!this.spawned || player == null || !player.isOnline()) return;

        NMSUtils.sendPacket(player, new PacketPlayOutPlayerInfo(
                PacketPlayOutPlayerInfo.EnumPlayerInfoAction.ADD_PLAYER, this.handle
        ));
        NMSUtils.sendPacket(player, new PacketPlayOutNamedEntitySpawn(this.handle));

        this.handle.getDataWatcher().watch(10, (byte) 0x7F);
        NMSUtils.sendPacket(player, new PacketPlayOutEntityMetadata(this.handle.getId(), this.handle.getDataWatcher(), true));
        NMSUtils.sendPacket(player, new PacketPlayOutEntityHeadRotation(
                this.handle, NMSUtils.toAngleByte(this.location.getYaw())
        ));

        for (Map.Entry<Integer, net.minecraft.server.v1_8_R3.ItemStack> entry : this.equipment.entrySet()) {
            NMSUtils.sendPacket(player, new PacketPlayOutEntityEquipment(
                    this.handle.getId(), entry.getKey(), entry.getValue()
            ));
        }

        this.pendingTasks.add(new BukkitRunnable() {
            @Override
            public void run() {
                pendingTasks.removeIf(t -> t.getTaskId() == this.getTaskId());
                if (!spawned || !player.isOnline()) return;
                NMSUtils.sendPacket(player, new PacketPlayOutPlayerInfo(
                        PacketPlayOutPlayerInfo.EnumPlayerInfoAction.REMOVE_PLAYER, handle
                ));
            }
        }.runTaskLater(Plugin.getInstance(), 20L));
    }

    public void destroy() {
        for (BukkitTask task : this.pendingTasks) {
            if (task != null) {
                task.cancel();
            }
        }
        this.pendingTasks.clear();

        if (!this.spawned) return;
        this.spawned = false;

        NMSUtils.broadcastPacket(new PacketPlayOutEntityDestroy(this.handle.getId()));
        NMSUtils.broadcastPacket(new PacketPlayOutPlayerInfo(
                PacketPlayOutPlayerInfo.EnumPlayerInfoAction.REMOVE_PLAYER, this.handle
        ));
    }

    public NPC setSkin(String textureValue, String textureSignature) {
        if (textureValue != null && textureSignature != null) {
            this.handle.getProfile().getProperties().put("textures", new Property("textures", textureValue, textureSignature));
        }
        return this;
    }
}