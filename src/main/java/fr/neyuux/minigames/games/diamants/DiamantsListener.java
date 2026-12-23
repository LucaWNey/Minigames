package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.classes.DDerzekTrap;
import fr.neyuux.minigames.listeners.GlobalListener;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class DiamantsListener extends GameListener {

    private final Diamants diamants;

    public DiamantsListener(Diamants diamants) {
        this.diamants = diamants;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFatalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;

        Player player = (Player) event.getEntity();
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
            return;
        }

        Expedition expedition = game.getCurrentExpedition();
        if (expedition.getPhase() != Expedition.ExpeditionPhase.FATAL_TRAP) {
            event.setCancelled(true);
            return;
        }

        DPlayer dPlayer = game.getDPlayer(player);
        if (dPlayer == null || !expedition.getPlayers().contains(dPlayer)) {
            event.setCancelled(true);
            return;
        }

        if (event instanceof EntityDamageByEntityEvent) {
            EntityDamageByEntityEvent byEntity = (EntityDamageByEntityEvent) event;
            Player attackerPlayer = GlobalListener.resolveAttackerPlayer(byEntity.getDamager());

            if (attackerPlayer != null && !attackerPlayer.equals(player)) {
                DPlayer attackerDp = game.getDPlayer(attackerPlayer);
                if (attackerDp == null || !expedition.getPlayers().contains(attackerDp)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }

        if (player.getHealth() - event.getFinalDamage() <= 0.05) {
            event.setCancelled(true);
            Entity killer = (event instanceof EntityDamageByEntityEvent)
                    ? ((EntityDamageByEntityEvent) event).getDamager()
                    : null;
            boolean voidDeath = event.getCause() == EntityDamageEvent.DamageCause.VOID;
            expedition.eliminatePlayer(dPlayer, killer, voidDeath);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null) return;

        event.setDeathMessage(null);
        event.getDrops().clear();
        event.setDroppedExp(0);

        Player player = event.getEntity();
        Location deathLoc = player.getLocation().clone();
        Expedition expedition = game.getCurrentExpedition();
        DPlayer dPlayer = game.getDPlayer(player);
        EntityDamageEvent lastDamage = player.getLastDamageCause();
        boolean voidDeath = lastDamage != null && lastDamage.getCause() == EntityDamageEvent.DamageCause.VOID;

        Bukkit.getScheduler().runTaskLater(Plugin.getInstance(), () -> {
            if (!player.isOnline()) return;
            if (player.isDead()) {
                player.spigot().respawn();
                GameManager.applyBaseEffects(player);
                game.getTrapManager().showActiveTrapTo(player);
            }
            if (!voidDeath) {
                player.teleport(deathLoc);
            }
            if (expedition != null && dPlayer != null) {
                expedition.eliminatePlayer(dPlayer, player.getKiller(), voidDeath);
            }
        }, 1L);
    }

    @EventHandler
    public void onChestInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Expedition expedition = game.getCurrentExpedition();
        DRoom room = expedition.getCurrentRoom();
        if (room == null || !room.isChestLocation(event.getClickedBlock().getLocation())) return;

        event.setCancelled(true);

        if (expedition.getPhase() != Expedition.ExpeditionPhase.DISCOVERY
                && expedition.getPhase() != Expedition.ExpeditionPhase.CHOICE) return;

        Player player = event.getPlayer();
        DPlayer dPlayer = game.getDPlayer(player);
        if (dPlayer == null || !expedition.getPlayers().contains(dPlayer)) return;

        if (expedition.getChestManager().hasActiveChest()) {
            expedition.getChestManager().openChest(player);
        }
    }

    @EventHandler
    public void onChoiceInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getItem() == null || event.getItem().getType() != Material.INK_SACK) return;

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Expedition expedition = game.getCurrentExpedition();
        if (expedition.getPhase() != Expedition.ExpeditionPhase.CHOICE) return;

        DRoom room = expedition.getCurrentRoom();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && room != null && room.isChestLocation(event.getClickedBlock().getLocation())) {
            return;
        }

        DPlayer dPlayer = game.getDPlayer(event.getPlayer());
        if (dPlayer == null || !expedition.getPlayers().contains(dPlayer)) return;

        short data = event.getItem().getDurability();
        int heldSlot = event.getPlayer().getInventory().getHeldItemSlot();
        DPlayer.Choice choice = null;
        if (data == (short) 10 || heldSlot == Expedition.CONTINUE_SLOT) {
            choice = DPlayer.Choice.CONTINUE;
        } else if (data == (short) 1 || heldSlot == Expedition.LEAVE_SLOT) {
            choice = DPlayer.Choice.LEAVE;
        }

        if (choice != null) {
            event.setCancelled(true);
            expedition.selectChoice(dPlayer, choice);
        }
    }

    @EventHandler
    public void onChestClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Expedition expedition = game.getCurrentExpedition();
        Player player = (Player) event.getWhoClicked();
        DPlayer dPlayer = game.getDPlayer(player);
        if (dPlayer == null) return;

        if (expedition.getPhase() == Expedition.ExpeditionPhase.CHOICE
                && expedition.getPlayers().contains(dPlayer)) {
            ItemStack current = event.getCurrentItem();
            int hotbar = event.getHotbarButton();
            if ((current != null && current.getType() == Material.INK_SACK)
                    || hotbar == Expedition.CONTINUE_SLOT
                    || hotbar == Expedition.LEAVE_SLOT) {
                event.setCancelled(true);
                return;
            }
        }

        expedition.getChestManager().handleClick(event, dPlayer);
    }

    @EventHandler
    public void onChestDrag(InventoryDragEvent event) {
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Expedition expedition = game.getCurrentExpedition();
        if (expedition.getChestManager().isManagedInventory(event.getInventory())) {
            event.setCancelled(true);
            return;
        }
        if (expedition.getPhase() == Expedition.ExpeditionPhase.CHOICE
                && event.getWhoClicked() instanceof Player) {
            DPlayer dPlayer = game.getDPlayer((Player) event.getWhoClicked());
            if (dPlayer != null && expedition.getPlayers().contains(dPlayer)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onMobTarget(EntityTargetEvent event) {
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        if (game.getCurrentExpedition().getPhase() != Expedition.ExpeditionPhase.FATAL_TRAP) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEndermanTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof Enderman && diamants.getCurrentGame() != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null) return;
        if (Plugin.getInstance().getGameManager().getCurrentState() != GameState.PLAYING) return;

        DPlayer dPlayer = game.getDPlayer(event.getPlayer());
        if (dPlayer != null && game.hasParticipant(dPlayer)) {
            Expedition expedition = game.getCurrentExpedition();
            if (expedition == null || expedition.getPhase() != Expedition.ExpeditionPhase.REVELATION) {
                int pending = (expedition != null && expedition.getPlayers().contains(dPlayer))
                        ? expedition.getChestManager().getPendingDiamonds(dPlayer.getPlayerUuid())
                        : 0;
                int lost = dPlayer.losePocketDiamonds();
                if (pending > 0) {
                    dPlayer.recordDiamondsLost(pending);
                    lost += pending;
                }
                game.addDiamondsLost(lost);
            }
            dPlayer.setTempSpectator(true);
            dPlayer.setReady(false);
            if (expedition != null) {
                expedition.removePlayer(dPlayer);
            }
        }
    }

    @EventHandler
    public void onEndermanPickup(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof Enderman && diamants.getCurrentGame() != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDerzekPunch(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;
        if (game.getCurrentExpedition().getPhase() != Expedition.ExpeditionPhase.FATAL_TRAP) return;

        if (!(game.getTrapManager().getActiveTrap() instanceof DDerzekTrap)) return;

        DPlayer dPlayer = game.getDPlayer(event.getPlayer());
        if (dPlayer == null || !game.getCurrentExpedition().getPlayers().contains(dPlayer)) return;

        ((DDerzekTrap) game.getTrapManager().getActiveTrap()).handlePlayerPunch(event.getPlayer());
    }

    @EventHandler
    public void onCinematicMove(PlayerMoveEvent event) {
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Expedition expedition = game.getCurrentExpedition();
        UUID uuid = event.getPlayer().getUniqueId();

        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;

        if (expedition.isCompletelyFrozen(uuid)) {
            if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
                Location locked = from.clone();
                locked.setYaw(to.getYaw());
                locked.setPitch(to.getPitch());
                event.setTo(locked);
            }
        } else if (expedition.isFrozenHorizontallyOnly(uuid)) {
            if (from.getX() != to.getX() || from.getZ() != to.getZ()) {
                Location locked = to.clone();
                locked.setX(from.getX());
                locked.setZ(from.getZ());
                event.setTo(locked);
            }
        }
    }

    @EventHandler
    public void onCinematicSpectate(PlayerTeleportEvent event) {
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.SPECTATE) return;

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        if (game.getCurrentExpedition().isCompletelyFrozen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }
}