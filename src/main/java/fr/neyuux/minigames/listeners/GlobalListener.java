package fr.neyuux.minigames.listeners;

import fr.neyuux.minigames.GameClass;
import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.utils.HeldItemHider;
import fr.neyuux.minigames.utils.PacketEnderman;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.*;
import org.bukkit.projectiles.ProjectileSource;

import javax.annotation.Nullable;
import java.util.Optional;

public class GlobalListener extends GameListener {

    private final GameManager gameManager = Plugin.getInstance().getGameManager();

    @EventHandler
    public void onJoin(PlayerJoinEvent ev) {
        Player player = ev.getPlayer();
        HeldItemHider.inject(player);
        Optional<GamePlayer> optionalGamePlayer = this.gameManager.getPlayer(player);
        Plugin plugin = Plugin.getInstance();

        Plugin.updateTab(player);

        boolean reconnectingInGame = false;
        if (optionalGamePlayer.isPresent()) {
            GamePlayer gamePlayer = optionalGamePlayer.get();
            gamePlayer.getWaitingMessages().forEach(player::sendMessage);
            gamePlayer.getWaitingMessages().clear();

            if (gamePlayer.isSpectator()) {
                this.gameManager.processSpectator(gamePlayer);
            } else if (this.gameManager.getCurrentState() == GameState.WAITING
                    || this.gameManager.getCurrentState() == GameState.STARTING) {
                this.gameManager.processPlayer(gamePlayer);
            } else if (this.gameManager.getGameClass() != null) {
                reconnectingInGame = true;
                this.gameManager.getGameClass().onPlayerReconnect(gamePlayer);
            }
        } else if (this.gameManager.getGameClass() != null) {
            GamePlayer gamePlayer = this.gameManager.getGameClass().createPlayer(player);
            this.gameManager.addPlayer(gamePlayer);

            if (this.gameManager.getCurrentState() == GameState.PLAYING
                    || this.gameManager.getCurrentState() == GameState.FINISHED) {
                gamePlayer.setSpectator(true);
                this.gameManager.processSpectator(gamePlayer);
            } else {
                this.gameManager.processPlayer(gamePlayer);
            }
        } else {
            this.gameManager.processPlayer(player);
        }

        if (!reconnectingInGame) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (!online.equals(player)) {
                    online.showPlayer(player);
                    player.showPlayer(online);
                }
            }
        }

        plugin.getChatManager().syncPlayer(player);
        plugin.getScoreboardManager().createBoard(player);
        plugin.getEloDisplayManager().refreshAll();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent ev) {
        Plugin plugin = Plugin.getInstance();
        Player player = ev.getPlayer();
        HeldItemHider.show(player);
        HeldItemHider.uninject(player);
        PacketEnderman.onPlayerQuit(player.getUniqueId());
        plugin.getScoreboardManager().deleteBoard(player);
        plugin.getActionBarManager().clearPlayer(player);
        plugin.getChatManager().removePlayer(player);

        if (this.gameManager.getCurrentState() != GameState.PLAYING) {
            plugin.getEloManager().unloadPlayer(player.getUniqueId());
            this.gameManager.getPlayer(player).ifPresent(gp -> {
                this.gameManager.leaveTeamIfSolo(gp);
                this.gameManager.removePlayer(gp);
            });
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onBlockBreak(BlockBreakEvent ev) {
        if (ev.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        if (!isPlaying() || !this.gameManager.getGameClass().canBreakBlocks()) {
            ev.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onBlockPlace(BlockPlaceEvent ev) {
        if (ev.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        if (!isPlaying() || !this.gameManager.getGameClass().canPlaceBlocks()) {
            ev.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onFoodLevelChange(FoodLevelChangeEvent ev) {
        if (!isPlaying() || !this.gameManager.getGameClass().canLoseFood()) {
            ev.setCancelled(true);
            ev.setFoodLevel(20);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrop(PlayerDropItemEvent ev) {
        if (ev.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        if (!isPlaying() || !this.gameManager.getGameClass().canDropItems()) {
            ev.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPvP(EntityDamageByEntityEvent ev) {
        if (!(ev.getEntity() instanceof Player)) return;

        Player attacker = resolveAttackerPlayer(ev.getDamager());

        if (attacker == null || attacker.equals(ev.getEntity())) return;

        if (!isPlaying() || !this.gameManager.getGameClass().canPvP()) {
            ev.setCancelled(true);
        }
    }

    /** Résout le joueur à l'origine d'un dégât (coup direct ou projectile tiré par un joueur). */
    public static @Nullable Player resolveAttackerPlayer(Entity damager) {
        if (damager instanceof Player) return (Player) damager;
        if (damager instanceof Projectile) {
            ProjectileSource shooter = ((Projectile) damager).getShooter();
            if (shooter instanceof Player) return (Player) shooter;
        }
        return null;
    }

    /**
     * Enregistre l'historique des coups PvP (même si un jeu annule ensuite le coup fatal).
     * Ignoré si le PvP est désactivé par le jeu.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRecordPvP(EntityDamageByEntityEvent ev) {
        if (!(ev.getEntity() instanceof Player) || !isPlaying() || !this.gameManager.getGameClass().canPvP()) return;
        Player attacker = resolveAttackerPlayer(ev.getDamager());
        Player victim = (Player) ev.getEntity();
        if (attacker == null || attacker.equals(victim)) return;
        this.gameManager.getPlayer(victim).ifPresent(v ->
                this.gameManager.getPlayer(attacker).ifPresent(v::recordDamager));
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDamage(EntityDamageEvent ev) {
        if (ev.getEntity() instanceof Player) {
            if (!isPlaying() || !this.gameManager.getGameClass().canTakeDamage()) {
                ev.setCancelled(true);
            }
            return;
        }

        if (ev.getEntity() instanceof LivingEntity) {
            if (ev instanceof EntityDamageByEntityEvent) {
                Entity damager = ((EntityDamageByEntityEvent) ev).getDamager();
                if (damager instanceof Player && ((Player) damager).getGameMode() == GameMode.CREATIVE) {
                    return;
                }
            }
            if (!isPlaying() || !this.gameManager.getGameClass().canDamageMobs()) {
                ev.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent ev) {
        if (ev.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        GameClass game = this.gameManager.getGameClass();
        if (game != null && game.canInteractWithBlock(ev)) return;

        if (ev.getAction() == Action.PHYSICAL) {
            // Bloque l'écrasement des cultures et les plaques de pression
            ev.setCancelled(true);
            return;
        }

        if (ev.getAction() == Action.RIGHT_CLICK_BLOCK && ev.getClickedBlock() != null) {
            // Bloque l'ouverture des coffres, trappes, portes, boutons... sans casser les items en main
            ev.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    public static boolean isPressurePlate(@Nullable Block block) {
        if (block == null) return false;
        Material type = block.getType();
        return type == Material.STONE_PLATE
                || type == Material.WOOD_PLATE
                || type == Material.GOLD_PLATE
                || type == Material.IRON_PLATE;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent ev) {
        ev.setCancelled(true);
        String message = ev.getMessage();
        Player player = ev.getPlayer();
        Plugin plugin = Plugin.getInstance();
        if (plugin == null || !plugin.isEnabled()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!plugin.isEnabled() || !player.isOnline()) return;
            plugin.getChatManager().handleChat(player, message);
        });
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onRegen(EntityRegainHealthEvent ev) {
        if (!(ev.getEntity() instanceof Player)) return;
        if (ev.getRegainReason() != EntityRegainHealthEvent.RegainReason.SATIATED) return;
        if (!isPlaying() || !this.gameManager.getGameClass().canRegen()) {
            ev.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAsyncPreLogin(AsyncPlayerPreLoginEvent ev) {
        if (ev.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        Plugin.getInstance().getEloManager().preloadPlayer(ev.getUniqueId(), ev.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerLogin(PlayerLoginEvent ev) {
        if (ev.getResult() != PlayerLoginEvent.Result.ALLOWED) {
            if (this.gameManager.getCurrentState() != GameState.PLAYING
                    || !this.gameManager.getPlayer(ev.getPlayer().getUniqueId()).isPresent()) {
                Plugin.getInstance().getEloManager().unloadPlayer(ev.getPlayer().getUniqueId());
            }
        }
    }


    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent ev) {
        HeldItemHider.setSpectatorViewer(ev.getPlayer(), ev.getNewGameMode() == GameMode.SPECTATOR);
    }

    private boolean isPlaying() {
        return this.gameManager.getGameClass() != null
                && this.gameManager.getCurrentState() == GameState.PLAYING;
    }
}