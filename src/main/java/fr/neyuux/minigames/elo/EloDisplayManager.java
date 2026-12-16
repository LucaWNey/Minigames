package fr.neyuux.minigames.elo;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public class EloDisplayManager {

    private final Plugin plugin;

    public EloDisplayManager(Plugin plugin) {
        this.plugin = plugin;
    }

    public boolean shouldDisplay() {
        GameManager gm = plugin.getGameManager();
        if (gm.getCurrentGame() == Games.NONE) {
            return true;
        }
        GameState state = gm.getCurrentState();
        return state == GameState.WAITING || state == GameState.STARTING;
    }

    private String getDisplayedGameId() {
        Games current = plugin.getGameManager().getCurrentGame();
        return (current == Games.NONE) ? EloConfig.GLOBAL_GAME_ID : current.name();
    }

    /**
     * Met à jour ou masque le suffixe Elo dans la TabList pour tous les joueurs connectés.
     */
    public void refreshAll() {
        if (!shouldDisplay()) {
            hideAll();
            return;
        }

        String gameId = getDisplayedGameId();
        EloManager eloManager = plugin.getEloManager();
        Scoreboard mainBoard = Bukkit.getScoreboardManager().getMainScoreboard();

        for (Player target : Bukkit.getOnlinePlayers()) {
            RankDisplay rank = eloManager.getRankDisplay(target.getUniqueId(), gameId);
            Team existingTeam = mainBoard.getEntryTeam(target.getName());
            String prefix = (existingTeam != null && existingTeam.getPrefix() != null)
                    ? existingTeam.getPrefix()
                    : "";

            String tabName = prefix + target.getName() + " §8[" + rank.formatShort() + "§8]";
            NMSUtils.setTabListName(target, tabName);
        }
    }

    /**
     * Réinitialise les noms TabList
     */
    public void hideAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            NMSUtils.setTabListName(player, null);
        }
    }
}