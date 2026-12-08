package fr.neyuux.minigames;

import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.teams.GameTeamColor;
import fr.neyuux.minigames.teams.TeamManager;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

@Getter
public class GameManager {

    private Games currentGame = Games.NONE;

    @Getter
    @Setter
    private GameState currentState = GameState.WAITING;

    @Getter
    private BukkitTask startTask;

    @Nullable
    private GameClass gameClass;

    private final List<GamePlayer> players = new ArrayList<>();
    private final TeamManager teamManager = new TeamManager();


    public void closeGame() {

        if (this.gameClass == null)  {
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§cImpossible de fermer un jeu en étant au lobby !");
            return;
        }

        this.gameClass.getListeners().forEach(GameListener::unregister);
        Bukkit.getOnlinePlayers().forEach(player -> player.teleport(new Location(Plugin.getInstance().getWorld(), Games.NONE.getSpawnX(), Games.NONE.getSpawnY(), Games.NONE.getSpawnZ())));


        GameTeamColor.resetNext();
        this.gameClass = null;
        this.currentGame = Games.NONE;
    }

    public void launchGame(Games game) {

        if (this.currentGame != null)  {
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§cImpossible de lancer un jeu sans être au lobby !");
            return;
        }

        try {
            this.gameClass = game.getClazz().newInstance();
            this.gameClass.getListeners().forEach(GameListener::register);
            Bukkit.getOnlinePlayers().forEach(player -> {

                player.teleport(new Location(Plugin.getInstance().getWorld(), game.getSpawnX(), game.getSpawnY(), game.getSpawnZ()));
                this.players.add(this.gameClass.createPlayer(player));

            });

        } catch (InstantiationException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public void startGame() {
        if (this.gameClass == null) return;

        BukkitTask startTask = new WaitTask(10, () -> {
                setCurrentState(GameState.PLAYING);
                gameClass.start();
            })
            .changeExp()
            .onCancel(() -> setCurrentState(GameState.WAITING))
            .cancelIf(() -> !gameClass.canStart())
            .messages(t -> "§eLancement du jeu dans §c§l" + t + "§c seconde" + (t > 1 ? "s" : "") + " !", 10, 9, 8, 7, 6, 5, 4, 3, 2, 1)
            .title(10, Title.builder().title("§4§l10").subtitle("§c§oPréparation...").fadeInTime(15).showTime(30).fadeOutTime(15).build())
            .title(5, Title.quick("§6§l5", "§cAttention !"))
            .title(4, Title.quick("§e§l4", "§cAttention !"))
            .title(3, Title.quick("§2§l3", "§6A vos marques..."))
            .title(2, Title.quick("§a§l2", "§ePrêts ?"))
            .title(1, Title.quick("§f§l1", "§aDécollage..."))
            .sound(10, Sound.SUCCESSFUL_HIT, 8, 2.0f)
            .sound(5, Sound.SUCCESSFUL_HIT, 8, 1.7f)
            .sound(4, Sound.SUCCESSFUL_HIT, 8, 1.5f)
            .sound(3, Sound.SUCCESSFUL_HIT, 8, 1.2f)
            .sound(2, Sound.SUCCESSFUL_HIT, 8, 1.1f)
            .sound(1, Sound.SUCCESSFUL_HIT, 8, 1.0f)
            .start();

        this.startTask = startTask;
    }

    public void stopGame() {
        if (this.gameClass == null) return;

        this.gameClass.stop();
    }

    public Optional<GamePlayer> getPlayer(UUID uuid) {
        return this.players
                .stream()
                .filter(gamePlayer -> gamePlayer.getPlayerUuid().equals(uuid))
                .findAny();
    }

    public Optional<GamePlayer> getPlayer(Player player) {
        return this.players
                .stream()
                .filter(gamePlayer -> gamePlayer.getPlayerUuid().equals(player.getUniqueId()))
                .findAny();
    }

    public Set<GamePlayer> getPlayingPlayers() {
        return this.players
                .stream()
                .filter(gamePlayer -> !gamePlayer.isSpectator())
                .collect(Collectors.toSet());
    }

    public Set<GamePlayer> getSpectators() {
        return this.players
                .stream()
                .filter(GamePlayer::isSpectator)
                .collect(Collectors.toSet());
    }

    public Set<GamePlayer> getOPs() {
        return this.players
                .stream()
                .filter(GamePlayer::isOp)
                .collect(Collectors.toSet());
    }

    public void processSpectator(GamePlayer gamePlayer) {
        if (this.gameClass == null) return;
        this.gameClass.processSpectator(gamePlayer);
    }

    public void processPlayer(GamePlayer gamePlayer) {
        if (this.gameClass == null) return;
        this.gameClass.processPlayer(gamePlayer);
    }
}
