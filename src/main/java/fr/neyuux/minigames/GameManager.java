package fr.neyuux.minigames;

import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.interfaces.Teams;
import fr.neyuux.minigames.items.GameSelectorItem;
import fr.neyuux.minigames.items.OpComparatorItem;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;
import fr.neyuux.minigames.teams.TeamManager;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

@Getter
public class GameManager {

    public static final int CONFIG_ITEM_SLOT = 6;

    private Games currentGame = Games.NONE;

    @Setter
    private GameState currentState = GameState.WAITING;

    private WaitTask startTask;

    @Nullable
    private GameClass gameClass;

    @lombok.Getter(lombok.AccessLevel.NONE)
    private final Map<UUID, GamePlayer> playersByUuid = new LinkedHashMap<>();
    private final Set<GameListener> activeListeners = new HashSet<>();
    private final TeamManager teamManager = new TeamManager(this);

    public void closeGame() {
        Plugin plugin = Plugin.getInstance();

        if (this.gameClass == null) {
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§cImpossible de fermer un jeu en étant au lobby !");
            return;
        }

        this.cancelStart();
        this.gameClass.stop();
        this.gameClass.onDisable();

        this.activeListeners.forEach(GameListener::unregister);
        this.activeListeners.clear();
        plugin.getActionBarManager().clearAll();
        fr.neyuux.minigames.utils.HeldItemHider.clear();
        plugin.getChatManager().clearTeamChats();

        this.teamManager.clearTeams();
        this.playersByUuid.clear();
        plugin.getEloManager().purgeOfflineProfiles();
        GameTeamColor.resetNext();

        this.gameClass = null;
        this.currentGame = Games.NONE;
        this.currentState = GameState.WAITING;

        Bukkit.getOnlinePlayers().forEach(player -> {
            this.processPlayer(player);
            plugin.getChatManager().syncPlayer(player);
            Plugin.updateTab(player);
            plugin.getScoreboardManager().updateBoard(player);
        });
        plugin.getEloDisplayManager().refreshAll();
    }

    public void launchGame(Games game) {
        if (this.currentGame != Games.NONE) {
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§cImpossible de lancer un jeu sans être au lobby !");
            return;
        }
        if (game == null || game.getClazz() == null) {
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§cCe mini-jeu n'est pas valide !");
            return;
        }

        Plugin plugin = Plugin.getInstance();
        try {
            this.gameClass = game.getClazz().newInstance();
            this.currentGame = gameClass.getGameEnum();
            this.currentState = GameState.WAITING;
            this.playersByUuid.clear();

            Set<GameListener> listeners = this.gameClass.getListeners();
            if (listeners != null) {
                this.activeListeners.addAll(listeners);
                this.activeListeners.forEach(GameListener::register);
            }

            plugin.getChatManager().clearTeamChats();

            this.gameClass.onEnable();

            Bukkit.getOnlinePlayers().forEach(player -> {
                GamePlayer gamePlayer = this.gameClass.createPlayer(player);
                this.playersByUuid.put(gamePlayer.getPlayerUuid(), gamePlayer);
                this.processPlayer(gamePlayer);
                plugin.getChatManager().syncPlayer(player);
                Plugin.updateTab(player);
                plugin.getScoreboardManager().updateBoard(player);
            });
            plugin.getEloDisplayManager().refreshAll();

        } catch (Exception e) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "[GameManager] Erreur au lancement de " + game.name(), e);
            this.activeListeners.forEach(GameListener::unregister);
            this.activeListeners.clear();
            this.playersByUuid.clear();
            this.gameClass = null;
            this.currentGame = Games.NONE;
            this.currentState = GameState.WAITING;
            Bukkit.broadcastMessage(Plugin.getPrefix() + "§cErreur lors du lancement du mini-jeu !");
        }
    }

    public void startGame() {
        if (this.gameClass == null || this.currentState == GameState.PLAYING || this.currentState == GameState.FINISHED) return;
        if (this.startTask != null) {
            this.startTask.cancel();
        }

        this.currentState = GameState.STARTING;

        this.startTask = new WaitTask(10, () -> {
                this.startTask = null;
                for (GamePlayer gp : new ArrayList<>(this.playersByUuid.values())) {
                    if (!gp.isOnline()) {
                        leaveTeamIfSolo(gp);
                        this.playersByUuid.remove(gp.getPlayerUuid());
                    } else if (gp.isSpectator() && gp.getTeam() != null) {
                        leaveTeamIfSolo(gp);
                    }
                }
                setCurrentState(GameState.PLAYING);
                Plugin.getInstance().getEloDisplayManager().hideAll();
                for (GamePlayer gp : getPlayingPlayers()) {
                    Player p = gp.getPlayer();
                    if (p != null) {
                        p.getInventory().clear();
                        p.getInventory().setArmorContents(new ItemStack[4]);
                        p.getActivePotionEffects().forEach(effect -> p.removePotionEffect(effect.getType()));
                        applyBaseEffects(p);
                        p.updateInventory();
                    }
                }
                Bukkit.getOnlinePlayers().forEach(p -> Plugin.getInstance().getChatManager().syncPlayer(p));
                gameClass.start();
            })
            .changeExp()
            .onCancel(() -> {
                this.startTask = null;
                setCurrentState(GameState.WAITING);
            })
            .cancelIf(() -> this.currentState != GameState.STARTING || !gameClass.canStart())
            .actionBar("start_timer", t -> "§eDébut dans §c§l" + t + "s")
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
    }

    public void cancelStart() {
        if (this.startTask != null) {
            this.startTask.cancel();
            this.startTask = null;
        }
    }

    public void stopGame() {
        Plugin plugin = Plugin.getInstance();

        if (this.gameClass == null) return;
        this.cancelStart();
        plugin.getActionBarManager().clearAll();
        fr.neyuux.minigames.utils.HeldItemHider.clear();
        plugin.getChatManager().clearTeamChats();
        this.gameClass.stop();
        this.teamManager.clearTeams();
        GameTeamColor.resetNext();
        this.currentState = GameState.WAITING;

        this.playersByUuid.values().removeIf(gp -> !gp.isOnline());
        plugin.getEloManager().purgeOfflineProfiles();

        for (GamePlayer gp : new ArrayList<>(this.playersByUuid.values())) {
            gp.clearDamagers();
            gp.setTeam(null);
            if (gp.isSpectator()) {
                this.processSpectator(gp);
            } else {
                this.processPlayer(gp);
            }
            Player p = gp.getPlayer();
            if (p != null) {
                plugin.getChatManager().syncPlayer(p);
                plugin.getScoreboardManager().updateBoard(p);
            }
        }
        plugin.getEloDisplayManager().refreshAll();
    }

    public Collection<GamePlayer> getPlayers() {
        return Collections.unmodifiableCollection(this.playersByUuid.values());
    }

    public void addPlayer(GamePlayer gp) {
        this.playersByUuid.put(gp.getPlayerUuid(), gp);
    }

    public void removePlayer(GamePlayer gp) {
        this.playersByUuid.remove(gp.getPlayerUuid());
    }

    public Optional<GamePlayer> getPlayer(UUID uuid) {
        return Optional.ofNullable(this.playersByUuid.get(uuid));
    }

    public Optional<GamePlayer> getPlayer(Player player) {
        return this.getPlayer(player.getUniqueId());
    }

    public Set<GamePlayer> getPlayingPlayers() {
        return this.playersByUuid.values().stream()
                .filter(gamePlayer -> !gamePlayer.isSpectator())
                .collect(Collectors.toSet());
    }

    public Set<GamePlayer> getSpectators() {
        return this.playersByUuid.values().stream()
                .filter(GamePlayer::isSpectator)
                .collect(Collectors.toSet());
    }

    public Set<GamePlayer> getOPs() {
        return this.playersByUuid.values().stream()
                .filter(GamePlayer::isOp)
                .collect(Collectors.toSet());
    }

    public static void applyBaseEffects(Player player) {
        if (player == null) return;
        player.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, Integer.MAX_VALUE, 0, false, false), true);
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false), true);
    }

    public void leaveTeamIfSolo(GamePlayer gamePlayer) {
        if (gamePlayer.getTeam() != null) {
            GameTeam team = gamePlayer.getTeam();
            team.leave(gamePlayer);
            if (this.gameClass instanceof Teams && this.gameClass.getTeamsSize() == 1 && team.getPlayers().isEmpty()) {
                this.teamManager.removeTeam(team);
            }
        }
    }

    public void processSpectator(GamePlayer gamePlayer) {
        leaveTeamIfSolo(gamePlayer);

        Player player = gamePlayer.getPlayer();
        if (player == null) return;

        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);
        player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
        if (player.getGameMode() == GameMode.SPECTATOR && player.getSpectatorTarget() != null) {
            player.setSpectatorTarget(null);
        }

        player.setGameMode(GameMode.SPECTATOR);
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false), true);
        player.teleport(this.playersByUuid.values().stream()
                .filter(gp -> !gp.isSpectator() && gp.isOnline())
                .map(gp -> gp.getPlayer().getLocation())
                .findAny()
                .orElse(new Location(
                        Plugin.getInstance().getWorld(),
                        this.currentGame.getSpawnX(),
                        this.currentGame.getSpawnY(),
                        this.currentGame.getSpawnZ()
                )));

        Plugin.getInstance().getChatManager().syncPlayer(player);

        if (this.gameClass != null) {
            this.gameClass.processSpectator(gamePlayer);
        }
    }

    public void processPlayer(GamePlayer gamePlayer) {
        Player player = gamePlayer.getPlayer();
        if (player == null) return;

        this.processPlayer(player, gamePlayer.isOp(), true);
        Plugin.getInstance().getChatManager().syncPlayer(player);

        if (this.gameClass != null) {
            this.gameClass.processPlayer(gamePlayer);
        }
    }

    public void processPlayer(Player player) {
        this.processPlayer(player, player.isOp(), true);
    }

    public void processPlayer(Player player, boolean teleport) {
        this.processPlayer(player, player.isOp(), teleport);
    }

    private void processPlayer(Player player, boolean isOp, boolean teleport) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);

        if (player.getGameMode() == GameMode.SPECTATOR && player.getSpectatorTarget() != null) {
            player.setSpectatorTarget(null);
        }

        player.setHealth(player.getMaxHealth());
        player.setFoodLevel(20);
        player.setSaturation(20f);
        player.setLevel(0);
        player.setExp(0f);

        player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
        applyBaseEffects(player);

        player.setGameMode(GameMode.ADVENTURE);
        if (teleport) {
            Location spawn = new Location(
                    Plugin.getInstance().getWorld(),
                    this.currentGame.getSpawnX(),
                    this.currentGame.getSpawnY(),
                    this.currentGame.getSpawnZ()
            );
            player.teleport(spawn);
        }

        if (isOp) {
            if (this.currentGame == Games.NONE) {
                player.getInventory().setItem(CONFIG_ITEM_SLOT, new GameSelectorItem().build());
            } else {
                player.getInventory().setItem(CONFIG_ITEM_SLOT, new OpComparatorItem().build());
            }
        }

        player.updateInventory();
    }
}