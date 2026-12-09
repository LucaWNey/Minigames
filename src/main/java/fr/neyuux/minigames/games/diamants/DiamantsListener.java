package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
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

    @EventHandler(ignoreCancelled = true)
    public void onFatalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;

        Player player = (Player) event.getEntity();
        DiamantsGame game = diamants.getCurrentGame();
        if (game == null || game.getCurrentExpedition() == null) return;

        Expedition expedition = game.getCurrentExpedition();
        DPlayer dPlayer = game.getDPlayer(player);
        if (dPlayer == null || !expedition.getPlayers().contains(dPlayer)) {
            event.setCancelled(true);
            return;
        }

        if (player.getHealth() - event.getFinalDamage() <= 0) {
            event.setCancelled(true);
            expedition.eliminatePlayer(dPlayer);
        }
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

        if (expedition.getPhase() != Expedition.ExpeditionPhase.DISCOVERY) return;

        Player player = event.getPlayer();
        DPlayer dPlayer = game.getDPlayer(player);
        if (dPlayer == null || !expedition.getPlayers().contains(dPlayer)) return;

        if (expedition.getChestManager().hasActiveChest()) {
            expedition.getChestManager().openChest(player);
        }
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

        DRoom room = game.getCurrentExpedition().getCurrentRoom();
        if (room == null || !room.isFatal()) {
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
                text = "§eZone : §fMilieu §7(Continuer par défaut)";
                pitch = 1.0f;
                break;
        }

        Plugin.getInstance().getActionBarManager().setPlayer(player, Expedition.CHOICE_BAR_KEY, text);
        player.playSound(player.getLocation(), Sound.CLICK, 0.7f, pitch);
    }
}