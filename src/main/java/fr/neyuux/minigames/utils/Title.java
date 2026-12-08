package fr.neyuux.minigames.utils;

import fr.neyuux.minigames.Plugin;
import lombok.Builder;
import lombok.Value;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.util.Collection;
import java.util.Objects;

@Value
@Builder
public class Title {

    @Builder.Default
    String title = "";

    @Builder.Default
    String subtitle = "";

    @Builder.Default
    int fadeInTime = 10;

    @Builder.Default
    int showTime = 70;

    @Builder.Default
    int fadeOutTime = 20;

    public void send(Player... players) {
        try {
            Object chatTitle = Objects.requireNonNull(getNMSClass("IChatBaseComponent")).getDeclaredClasses()[0].getMethod("a", String.class)
                    .invoke(null, "{\"text\": \"" + title + "\"}");
            Constructor<?> titleConstructor = Objects.requireNonNull(getNMSClass("PacketPlayOutTitle")).getConstructor(
                    Objects.requireNonNull(getNMSClass("PacketPlayOutTitle")).getDeclaredClasses()[0], getNMSClass("IChatBaseComponent"),
                    int.class, int.class, int.class);
            Object packet = titleConstructor.newInstance(
                    Objects.requireNonNull(getNMSClass("PacketPlayOutTitle")).getDeclaredClasses()[0].getField("TITLE").get(null), chatTitle,
                    fadeInTime, showTime, fadeOutTime);

            Object chatsTitle = Objects.requireNonNull(getNMSClass("IChatBaseComponent")).getDeclaredClasses()[0].getMethod("a", String.class)
                    .invoke(null, "{\"text\": \"" + subtitle + "\"}");
            Constructor<?> timingTitleConstructor = Objects.requireNonNull(getNMSClass("PacketPlayOutTitle")).getConstructor(
                    Objects.requireNonNull(getNMSClass("PacketPlayOutTitle")).getDeclaredClasses()[0], getNMSClass("IChatBaseComponent"),
                    int.class, int.class, int.class);
            Object timingPacket = timingTitleConstructor.newInstance(
                    Objects.requireNonNull(getNMSClass("PacketPlayOutTitle")).getDeclaredClasses()[0].getField("SUBTITLE").get(null), chatsTitle,
                    fadeInTime, showTime, fadeOutTime);

            for (Player player : players) {
                sendPacket(player, packet);
                sendPacket(player, timingPacket);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void send(Collection<? extends Player> players) {
        players.forEach(this::send);
    }

    public void sendAll() {
        send(Bukkit.getOnlinePlayers());
    }

    private static void sendPacket(Player player, Object packet) {
        Plugin.sendPacket(player, packet);
    }

    private static Class<?> getNMSClass(String name) {
        return Plugin.getNMSClass(name);
    }


    public static Title quick(String title, String subtitle) {
        return Title
                .builder()
                .title(title)
                .subtitle(subtitle)
                .fadeInTime(5)
                .showTime(10)
                .fadeOutTime(5)
                .build();
    }
}