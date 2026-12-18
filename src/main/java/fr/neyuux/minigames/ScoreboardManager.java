package fr.neyuux.minigames;

import fr.neyuux.minigames.utils.ScoreboardSign;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ScoreboardManager {

    private static final String[] EMPTY_LINE_KEYS = {
            "§0", "§1", "§2", "§3", "§4", "§5", "§6", "§7",
            "§8", "§9", "§a", "§b", "§c", "§d", "§e"
    };

    private final Plugin plugin;
    private final Map<UUID, ScoreboardSign> boards = new HashMap<>();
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
        for (ScoreboardSign board : this.boards.values()) {
            board.destroy();
        }
        this.boards.clear();
    }

    public void createBoard(Player player) {
        deleteBoard(player);
        ScoreboardSign board = new ScoreboardSign(player, Plugin.getPrefixWithoutArrow());
        board.create();
        this.boards.put(player.getUniqueId(), board);
        updateBoard(player);
    }

    public void deleteBoard(Player player) {
        ScoreboardSign board = this.boards.remove(player.getUniqueId());
        if (board != null) {
            board.destroy();
        }
    }

    public void updateBoard(Player player) {
        ScoreboardSign board = this.boards.get(player.getUniqueId());
        if (board == null) {
            board = new ScoreboardSign(player, Plugin.getPrefixWithoutArrow());
            board.create();
            this.boards.put(player.getUniqueId(), board);
        }

        board.setObjectiveName(Plugin.getPrefixWithoutArrow());

        GameManager gm = this.plugin.getGameManager();
        List<String> lines;

        Optional<GamePlayer> optGp = gm.getPlayer(player);
        if (gm.getGameClass() != null && optGp.isPresent()) {
            lines = gm.getGameClass().getScoreboardLines(optGp.get());
        } else {
            lines = getLobbyLines(player);
        }

        String[] formatted = formatLines(lines);
        for (int i = 0; i < 15; i++) {
            if (i < formatted.length) {
                board.setLine(i, formatted[i]);
            } else {
                board.removeLine(i);
            }
        }
    }

    private List<String> getLobbyLines(Player player) {
        String rank = plugin.getEloManager()
                .getGlobalRankDisplay(player.getUniqueId())
                .formatShort();

        return Arrays.asList(
                "",
                "§fJeu : §eLobby",
                "§fJoueurs : §a" + Bukkit.getOnlinePlayers().size(),
                "§fRang : " + rank,
                "",
                "§7§oMap by §c§l§oNeyuux_"
        );
    }

    private String[] formatLines(List<String> lines) {
        int size = Math.min(lines.size(), 15);
        String[] result = new String[size];

        for (int i = 0; i < size; i++) {
            String line = lines.get(i);
            if (line == null || line.isEmpty()) {
                line = EMPTY_LINE_KEYS[i];
            }
            result[i] = line;
        }
        return result;
    }
}