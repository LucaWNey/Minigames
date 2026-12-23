package fr.neyuux.minigames.games.pvpkits.listeners;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PKTeamPreset;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public class PvPKitsLobbyListener extends GameListener {

    private final PvPKits pvpkits;

    public PvPKitsLobbyListener(PvPKits pvpkits) {
        this.pvpkits = pvpkits;
    }

    @EventHandler
    public void onSignClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        GameManager gm = Plugin.getInstance().getGameManager();
        if (gm.getCurrentState() != GameState.WAITING && gm.getCurrentState() != GameState.STARTING) return;

        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        BlockState state = clicked.getState();
        if (!(state instanceof Sign)) return;

        Sign sign = (Sign) state;
        String line0 = sign.getLine(0);
        if (line0 == null || !line0.contains("Rejoindre")) return;

        PKTeamPreset preset = PKTeamPreset.fromSignLine(sign.getLine(2));
        if (preset == null) return;

        Player player = event.getPlayer();
        gm.getPlayer(player).ifPresent(gp -> {
            if (gp instanceof PKPlayer) {
                pvpkits.joinTeamPreset((PKPlayer) gp, preset);
            }
        });
    }

    @EventHandler
    public void onArmorStandClick(PlayerInteractAtEntityEvent event) {
        GameManager gm = Plugin.getInstance().getGameManager();
        if (gm.getCurrentState() != GameState.WAITING && gm.getCurrentState() != GameState.STARTING) return;

        Entity entity = event.getRightClicked();
        if (entity == null || entity.getType() != EntityType.ARMOR_STAND) return;

        KitType kitType = KitType.fromDisplayName(entity.getCustomName());
        if (kitType == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        gm.getPlayer(player).ifPresent(gp -> {
            if (gp instanceof PKPlayer) {
                pvpkits.teleportToKitRoom((PKPlayer) gp, kitType);
            }
        });
    }
}
