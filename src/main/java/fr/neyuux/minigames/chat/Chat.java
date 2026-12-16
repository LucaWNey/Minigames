package fr.neyuux.minigames.chat;

import fr.neyuux.minigames.GamePlayer;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

@Getter
@Setter
public class Chat {

    private final String id;
    @Nullable
    private String prefix;
    private final Set<UUID> observers = new HashSet<>();
    private final Set<UUID> writers = new HashSet<>();

    /**
     * Détermine si le joueur qui reçoit le message peut voir le pseudo de l'expéditeur.
     */
    private Predicate<Player> canSeeName = receiver -> true;

    /**
     * Format du message à partir du GamePlayer (peut être null au lobby).
     * Placeholders supportés : %name% et %message%.
     */
    private Function<GamePlayer, String> format;

    public Chat(String id, @Nullable String prefix, Function<GamePlayer, String> format) {
        this.id = id;
        this.prefix = prefix;
        this.format = format;
    }

    public void addMember(UUID uuid) {
        this.observers.add(uuid);
        this.writers.add(uuid);
    }

    public void removeMember(UUID uuid) {
        this.observers.remove(uuid);
        this.writers.remove(uuid);
    }

    public void addObserver(UUID uuid) {
        this.observers.add(uuid);
    }

    public void removeObserver(UUID uuid) {
        this.observers.remove(uuid);
    }

    public void addWriter(UUID uuid) {
        this.writers.add(uuid);
    }

    public void removeWriter(UUID uuid) {
        this.writers.remove(uuid);
    }

    public boolean canWrite(UUID uuid) {
        return this.writers.contains(uuid);
    }

    public boolean canObserve(UUID uuid) {
        return this.observers.contains(uuid);
    }

    public boolean hasPrefix() {
        return this.prefix != null && !this.prefix.isEmpty();
    }

    public void clear() {
        this.observers.clear();
        this.writers.clear();
    }

    public void send(Player sender, @Nullable GamePlayer gamePlayer, String rawMessage) {
        String template = (this.format != null) ? this.format.apply(gamePlayer) : "§7%name% §8» §f%message%";
        String cleanMessage = rawMessage.trim();
        if (cleanMessage.isEmpty()) return;

        for (UUID observerId : new HashSet<>(this.observers)) {
            Player receiver = Bukkit.getPlayer(observerId);
            if (receiver == null || !receiver.isOnline()) continue;

            String displayedName = (this.canSeeName == null || this.canSeeName.test(receiver))
                    ? sender.getName()
                    : "§kavecrage§r";

            String finalMsg = template
                    .replace("%name%", displayedName)
                    .replace("%message%", cleanMessage);

            receiver.sendMessage(finalMsg);
        }

        Bukkit.getConsoleSender().sendMessage("[" + id + "] " + sender.getName() + ": " + cleanMessage);
    }
}