package fr.neyuux.minigames.utils;

import lombok.Builder;
import lombok.Value;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;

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
        for (Player player : players) {
            NMSUtils.sendTitle(player, title, subtitle, fadeInTime, showTime, fadeOutTime);
        }
    }

    public void send(Collection<? extends Player> players) {
        players.forEach(this::send);
    }

    public void sendAll() {
        send(Bukkit.getOnlinePlayers());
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