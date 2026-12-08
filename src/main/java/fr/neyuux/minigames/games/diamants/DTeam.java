package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;

import java.util.List;

public class DTeam extends GameTeam {

    public DTeam(List<GamePlayer> players, GameTeamColor teamColor) {
        super(players, teamColor);
    }

    public DTeam(GameTeamColor teamColor) {
        super(teamColor);
    }
}