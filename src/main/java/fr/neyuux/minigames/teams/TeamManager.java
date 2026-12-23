package fr.neyuux.minigames.teams;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.interfaces.Teams;
import lombok.Getter;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Getter
public class TeamManager {

    private final List<GameTeam> teams = new ArrayList<>();
    private final GameManager gameManager;

    public TeamManager(GameManager gameManager) {
        this.gameManager = gameManager;
    }

    public GameTeam createTeam(List<GamePlayer> players, GameTeamColor color) {
        if (!(gameManager.getGameClass() instanceof Teams)) {
            Bukkit.getLogger().severe("Impossible de creer une team dans un mode sans Teams");
            return null;
        }

        GameTeam team = ((Teams) this.gameManager.getGameClass()).createTeam(players, color);
        teams.add(team);
        return team;
    }

    public GameTeam createTeam(GameTeamColor color) {
        return this.createTeam(new ArrayList<>(), color);
    }

    public GameTeam createTeam() {
        Set<GameTeamColor> used = new HashSet<>();
        for (GameTeam existing : this.teams) {
            if (existing.getTeamColor() != null) {
                used.add(existing.getTeamColor());
            }
        }
        return this.createTeam(GameTeamColor.getNext(used));
    }

    public void removeTeam(GameTeam team) {
        if (team == null) return;
        team.leaveAll();
        team.unregisterBukkitTeam();
        this.teams.remove(team);
    }

    public void clearTeams() {
        new ArrayList<>(this.teams).forEach(this::removeTeam);
    }
}