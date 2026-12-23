package fr.neyuux.minigames.games.pvpkits.items;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

public class LobbyBackBedItem extends CustomItemStack {

    public static final String ID = "pvpkits_lobby_back_bed";

    public LobbyBackBedItem() {
        super(Material.BED, 1);
        this.setDisplayName("§c§lRetour");
        this.setUsable(ID);
    }

    @Override
    public void use(HumanEntity human, Event event) {
        super.use(human, event);
        if (!(human instanceof Player) || !(event instanceof PlayerInteractEvent)) return;
        Action action = ((PlayerInteractEvent) event).getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        GameManager gm = Plugin.getInstance().getGameManager();
        if (!(gm.getGameClass() instanceof PvPKits)) return;
        if (gm.getCurrentState() != GameState.WAITING && gm.getCurrentState() != GameState.STARTING) return;

        PvPKits pvpkits = (PvPKits) gm.getGameClass();
        gm.getPlayer((Player) human).ifPresent(gp -> {
            if (gp instanceof PKPlayer) {
                pvpkits.handleLobbyBack((PKPlayer) gp);
            }
        });
    }
}
