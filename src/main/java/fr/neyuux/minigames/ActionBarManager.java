package fr.neyuux.minigames;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class ActionBarManager {

    private static final String SEPARATOR = " §8§l| §r";

    private final Plugin plugin;
    private final Map<String, String> globalSegments = new LinkedHashMap<>();
    private final Map<UUID, Map<String, String>> playerSegments = new HashMap<>();
    private final Set<UUID> activeReceivers = new HashSet<>();
    private BukkitTask updateTask;

    public ActionBarManager(Plugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (this.updateTask != null) return;

        this.updateTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    send(player);
                }
            }
        }.runTaskTimer(this.plugin, 0L, 10L); // Toutes les 0.5s
    }

    public void stop() {
        if (this.updateTask != null) {
            this.updateTask.cancel();
            this.updateTask = null;
        }
        clearAll();
    }

    // --- Segments globaux (visibles par tous) ---

    public void setGlobal(String key, String text) {
        if (text == null || text.isEmpty()) {
            removeGlobal(key);
            return;
        }
        this.globalSegments.put(key, text);
        Bukkit.getOnlinePlayers().forEach(this::send);
    }

    public void removeGlobal(String key) {
        if (this.globalSegments.remove(key) != null) {
            Bukkit.getOnlinePlayers().forEach(this::send);
        }
    }

    // --- Segments par joueur ---

    public void setPlayer(Player player, String key, String text) {
        if (text == null || text.isEmpty()) {
            removePlayer(player, key);
            return;
        }
        this.playerSegments.computeIfAbsent(player.getUniqueId(), k -> new LinkedHashMap<>()).put(key, text);
        send(player);
    }

    public void removePlayer(Player player, String key) {
        Map<String, String> map = this.playerSegments.get(player.getUniqueId());
        if (map != null && map.remove(key) != null) {
            if (map.isEmpty()) this.playerSegments.remove(player.getUniqueId());
            send(player);
        }
    }

    public void clearPlayer(Player player) {
        this.playerSegments.remove(player.getUniqueId());
        if (this.activeReceivers.remove(player.getUniqueId()) && player.isOnline()) {
            Plugin.sendActionBar(player, "");
        }
    }

    public void clearAll() {
        this.globalSegments.clear();
        this.playerSegments.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (activeReceivers.remove(player.getUniqueId())) {
                Plugin.sendActionBar(player, "");
            }
        }
        this.activeReceivers.clear();
    }

    private void send(Player player) {
        List<String> parts = new ArrayList<>();

        for (String value : this.globalSegments.values()) {
            if (value != null && !value.isEmpty()) parts.add(value);
        }

        Map<String, String> pMap = this.playerSegments.get(player.getUniqueId());
        if (pMap != null) {
            for (String value : pMap.values()) {
                if (value != null && !value.isEmpty()) parts.add(value);
            }
        }

        if (parts.isEmpty()) {
            if (this.activeReceivers.remove(player.getUniqueId())) {
                Plugin.sendActionBar(player, "");
            }
            return;
        }

        this.activeReceivers.add(player.getUniqueId());
        Plugin.sendActionBar(player, String.join(SEPARATOR, parts));
    }
}