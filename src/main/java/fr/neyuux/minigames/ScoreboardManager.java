package fr.neyuux.minigames;

import fr.minuskube.netherboard.Netherboard;
import fr.minuskube.netherboard.bukkit.BPlayerBoard;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Arrays;
import java.util.List;

public class ScoreboardManager {

    private static final String[] EMPTY_LINE_KEYS = {
            "§0", "§1", "§2", "§3", "§4", "§5", "§6", "§7",
            "§8", "§9", "§a", "§b", "§c", "§d", "§e"
    };

    private final Plugin plugin;
    private BukkitTask updateTask;

    public ScoreboardManager(Plugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (this.updateTask != null) return;

        this.updateTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    updateBoard(player);
                }
            }
        }.runTaskTimer(this.plugin, 0L, 20L); // Refresh toutes les secondes
    }

    public void stop() {
        if (this.updateTask != null) {
            this.updateTask.cancel();
            this.updateTask = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            deleteBoard(player);
        }
    }

    public void createBoard(Player player) {
        Netherboard.instance().createBoard(player, Plugin.getPrefixWithoutArrow());
        updateBoard(player);
    }

    public void deleteBoard(Player player) {
        if (Netherboard.instance().hasBoard(player)) {
            Netherboard.instance().deleteBoard(player);
        }
    }

    public void updateBoard(Player player) {
        BPlayerBoard board = Netherboard.instance().getBoard(player);
        if (board == null) {
            board = Netherboard.instance().createBoard(player, Plugin.getPrefixWithoutArrow());
        }

        String title = Plugin.getPrefixWithoutArrow();
        if (!board.getName().equals(title)) {
            board.setName(title);
        }

        GameManager gm = this.plugin.getGameManager();
        List<String> lines;

        if (gm.getGameClass() != null && gm.getPlayer(player).isPresent()) {
            lines = gm.getGameClass().getScoreboardLines(gm.getPlayer(player).get());
        } else {
            lines = getLobbyLines();
        }

        board.setAll(formatLines(lines));
    }

    private List<String> getLobbyLines() {
        return Arrays.asList(
                "",
                "§fJeu : §eLobby",
                "§fJoueurs : §a" + Bukkit.getOnlinePlayers().size(),
                "",
                "§7§oMap by §c§l§oNeyuux_"
        );
    }

    private String[] formatLines(List<String> lines) {
        String[] result = new String[lines.size()];
        int emptyIndex = 0;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line == null || line.isEmpty()) {
                line = EMPTY_LINE_KEYS[emptyIndex++ % EMPTY_LINE_KEYS.length];
            }
            result[i] = line;
        }
        return result;
    }
}