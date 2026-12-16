package fr.neyuux.minigames.teams;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.bukkit.Bukkit;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ToString
public abstract class GameTeam {

    private final List<GamePlayer> players;
    private final GameTeamColor teamColor;


    public GameTeam(List<GamePlayer> players, GameTeamColor teamColor) {
        this.players = players;
        this.teamColor = teamColor;
    }

    public GameTeam(GameTeamColor teamColor) {
        this.teamColor = teamColor;
        this.players = new ArrayList<>();
    }


    private org.bukkit.scoreboard.Team getBukkitTeam() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String id = "mg_" + teamColor.name();
        if (id.length() > 16) id = id.substring(0, 16);

        Team bukkitTeam = sb.getTeam(id);
        if (bukkitTeam == null) {
            bukkitTeam = sb.registerNewTeam(id);
        }
        bukkitTeam.setPrefix(teamColor.getColor());
        return bukkitTeam;
    }

    public void join(GamePlayer player) {
        if (this.players.contains(player)) return;

        this.players.forEach(gamePlayer -> gamePlayer.sendMessage(Plugin.getPrefix() + teamColor.getColor() + player.getName() + " a rejoint votre équipe !"));

        player.setTeam(this);
        this.players.add(player);
        this.getBukkitTeam().addEntry(player.getName());

        player.sendMessage(Plugin.getPrefix() + teamColor.getColor() + "Vous avez rejoint l'équipe " + teamColor.getDisplayName() + " !");
    }

    public void leave(GamePlayer player) {
        if (!this.players.remove(player)) return;

        player.setTeam(null);
        this.getBukkitTeam().removeEntry(player.getName());
        player.sendMessage(Plugin.getPrefix() + teamColor.getColor() + "Vous avez quitté l'équipe " + teamColor.getDisplayName() + " !");

        this.players.forEach(gamePlayer -> gamePlayer.sendMessage(Plugin.getPrefix() + teamColor.getColor() + player.getName() + " a quitté votre équipe !"));
    }

    public void leaveAll() {
        for (GamePlayer player : new ArrayList<>(this.players)) {
            player.setTeam(null);
            this.players.remove(player);
            this.getBukkitTeam().removeEntry(player.getName());
        }
    }

    public void unregisterBukkitTeam() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String id = "mg_" + teamColor.name();
        if (id.length() > 16) id = id.substring(0, 16);

        Team bukkitTeam = sb.getTeam(id);
        if (bukkitTeam != null) {
            bukkitTeam.unregister();
        }
    }

    public void sendMessage(String message) {
        this.players
                .stream()
                .filter(GamePlayer::isOnline)
                .forEach(gamePlayer -> gamePlayer.sendMessage(message));
    }
}
