package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;
import lombok.Getter;
import org.bukkit.Location;

import java.util.List;
import java.util.stream.Collectors;

@Getter
public class PKTeam extends GameTeam {

    private final PKTeamPreset preset;

    public PKTeam(List<GamePlayer> players, PKTeamPreset preset) {
        super(players, preset.getTeamColor());
        this.preset = preset;
    }

    public PKTeam(List<GamePlayer> players, GameTeamColor color) {
        super(players, color);
        PKTeamPreset found = PKTeamPreset.fromGameTeamColor(color);
        this.preset = (found != null) ? found : PKTeamPreset.RED;
    }

    public String getFormattedName() {
        return this.preset.getPrimaryColor() + "§l" + this.preset.getDisplayName();
    }

    public String getAdjectiveFormattedName() {
        return this.preset.getPrimaryColor() + "§l" + this.preset.getAdjectiveName();
    }

    public Location getMainRoom() {
        return this.preset.getMainRoomLocation();
    }

    public Location getIslandSpawn() {
        return this.preset.getIslandSpawnLocation();
    }

    public List<PKPlayer> getAlivePlayers() {
        return this.getPlayers().stream()
                .filter(gp -> gp instanceof PKPlayer)
                .map(gp -> (PKPlayer) gp)
                .filter(PKPlayer::isAliveInGame)
                .collect(Collectors.toList());
    }

    public List<PKPlayer> getEliminatedOnlinePlayers() {
        return this.getPlayers().stream()
                .filter(gp -> gp instanceof PKPlayer)
                .map(gp -> (PKPlayer) gp)
                .filter(pkp -> !pkp.isAliveInGame() && pkp.isOnline())
                .collect(Collectors.toList());
    }

    public List<PKPlayer> getOnlineMembers() {
        return this.getPlayers().stream()
                .filter(gp -> gp instanceof PKPlayer)
                .map(gp -> (PKPlayer) gp)
                .filter(GamePlayer::isOnline)
                .collect(Collectors.toList());
    }

    @Override
    public void join(GamePlayer player) {
        if (this.getPlayers().contains(player)) return;
        super.join(player);
        if (player instanceof PKPlayer) {
            ((PKPlayer) player).refreshDisplayName();
        }
    }

    @Override
    public void leave(GamePlayer player) {
        super.leave(player);
        if (player instanceof PKPlayer) {
            ((PKPlayer) player).refreshDisplayName();
        }
    }

    public void broadcast(String message) {
        this.sendMessage(Plugin.getPrefix() + message);
    }
}
