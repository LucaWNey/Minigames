package fr.neyuux.minigames;

import fr.neyuux.minigames.teams.GameTeam;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public abstract class GamePlayer {

    @EqualsAndHashCode.Include
    private final UUID playerUuid;

    private final List<String> waitingMessages = new ArrayList<>();
    private boolean spectator;
    private boolean op;

    @Nullable
    private GameTeam team;
    private String teamColor;


    public GamePlayer(UUID playerUuid) {
        this.playerUuid = playerUuid;
    }

    public GamePlayer(Player player) {
        this(player.getUniqueId());
    }


    public @Nullable Player getPlayer() {
        return Bukkit.getPlayer(this.playerUuid);
    }

    public @Nullable OfflinePlayer getOfflinePlayer() {
        return Bukkit.getOfflinePlayer(this.playerUuid);
    }

    public boolean isOnline() {
        OfflinePlayer offlinePlayer = this.getOfflinePlayer();
        return offlinePlayer != null && offlinePlayer.isOnline();
    }

    public boolean isOp() {
        OfflinePlayer offlinePlayer = this.getOfflinePlayer();
        return op || (offlinePlayer != null && offlinePlayer.isOp());
    }
    public String getName() {
        OfflinePlayer offlinePlayer = this.getOfflinePlayer();
        return (offlinePlayer == null ? "PlaceHolder" : offlinePlayer.getName());
    }

    public String getTeamColor() {
        return (this.team == null ? this.teamColor : team.getTeamColor().getColor());
    }

    public void setTeam(@Nullable GameTeam team) {
        this.team = team;
        this.teamColor = (team == null ? null : team.getTeamColor().getColor());
    }

    public void sendMessage(String message) {
        Player player = this.getPlayer();
        if (player != null)
            player.sendMessage(message);
        else
            this.waitingMessages.add(message);
    }
}
