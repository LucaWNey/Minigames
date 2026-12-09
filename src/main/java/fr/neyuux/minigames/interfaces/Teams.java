package fr.neyuux.minigames.interfaces;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;

import java.util.List;

public interface Teams {

    GameTeam createTeam(List<GamePlayer> players, GameTeamColor color);

}