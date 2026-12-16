package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.classes.DDerzekTrap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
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

public class DiamantsListener extends GameListener {

    private final Diamants diamants;

    public DiamantsListener(Diamants diamants) {
        this.diamants = diamants;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ())) {
            return;
        }

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null) return;

        Expedition expedition = game.getCurrentExpedition();
        if (expedition == null || expedition.getPhase() != Expedition.ExpeditionPhase.CHOICE) return;

        Player player = event.getPlayer();
        DPlayer dPlayer = game.getDPlayer(player);
        if (dPlayer == null || !expedition.getPlayers().contains(dPlayer)) return;

        DRoom room = expedition.getCurrentRoom();
        if (room == null) return;

        DPlayer.Choice newChoice;
        if (room.isInTrapdoorZone(to)) {
            newChoice = DPlayer.Choice.CONTINUE;
        } else if (room.isInLadderZone(to)) {
            newChoice = DPlayer.Choice.LEAVE;
        } else {
            newChoice = DPlayer.Choice.UNDECIDED;
        }

        if (newChoice != dPlayer.getChoice()) {
            dPlayer.setChoice(newChoice);
            updateChoiceFeedback(player, newChoice);
        }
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

        if (player.getHealth() - event.getFinalDamage() <= 0.00005) {
            event.setCancelled(true);
            Entity killer = (event instanceof EntityDamageByEntityEvent)
                    ? ((EntityDamageByEntityEvent) event).getDamager()
                    : null;
            expedition.eliminatePlayer(dPlayer, killer);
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

        Bukkit.getScheduler().runTaskLater(Plugin.getInstance(), () -> {
            if (player.isDead()) {
                player.spigot().respawn();

                if (game.getTrapManager().getActiveTrap() instanceof DDerzekTrap) {
                    ((DDerzekTrap) game.getTrapManager().getActiveTrap()).showTo(player);
                }
            }
            player.teleport(deathLoc);
            if (expedition != null && dPlayer != null) {
                expedition.eliminatePlayer(dPlayer, player.getKiller());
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
    public void onReadyInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getItem() == null || event.getItem().getType() != Material.INK_SACK) return;

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Expedition expedition = game.getCurrentExpedition();
        if (expedition.getPhase() != Expedition.ExpeditionPhase.CHOICE) return;

        DPlayer dPlayer = game.getDPlayer(event.getPlayer());
        if (dPlayer == null) return;

        event.setCancelled(true);
        expedition.toggleReady(dPlayer);
    }

    @EventHandler
    public void onChestClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;

        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Player player = (Player) event.getWhoClicked();
        DPlayer dPlayer = game.getDPlayer(player);
        if (dPlayer == null) return;

        game.getCurrentExpedition().getChestManager().handleClick(event, dPlayer);
    }

    @EventHandler
    public void onChestDrag(InventoryDragEvent event) {
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        if (game.getCurrentExpedition().getChestManager().isManagedInventory(event.getInventory())) {
            event.setCancelled(true);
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
        if (game == null || game.getCurrentExpedition() == null) return;

        DPlayer dPlayer = game.getDPlayer(event.getPlayer());
        if (dPlayer != null) {
            game.getCurrentExpedition().removePlayer(dPlayer);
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


    private void updateChoiceFeedback(Player player, DPlayer.Choice choice) {
        String text;
        float pitch;

        switch (choice) {
            case CONTINUE:
                text = "§a✔ Choix : §lCONTINUER";
                pitch = 1.4f;
                break;
            case LEAVE:
                text = "§c✘ Choix : §lRENTRER";
                pitch = 0.8f;
                break;
            default:
                text = "§7⚓ Choix : §lAUCUN §8(Continuer par défaut)";
                pitch = 1.0f;
                break;
        }

        Plugin.getInstance().getActionBarManager().setPlayer(player, Expedition.CHOICE_BAR_KEY, text);
        player.playSound(player.getLocation(), Sound.CLICK, 0.7f, pitch);
    }
}