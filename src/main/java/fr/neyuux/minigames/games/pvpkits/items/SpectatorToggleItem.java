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

import java.util.Collections;

public class SpectatorToggleItem extends CustomItemStack {

    public static final String ID = "pvpkits_spectator_toggle";

    public SpectatorToggleItem() {
        super(Material.GHAST_TEAR, 1);
        this.setDisplayName("§7§lDevenir Spectateur");
        this.setLore(Collections.singletonList("§b>> Clique droit pour utiliser"));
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

        Player player = (Player) human;
        gm.getPlayer(player).ifPresent(gp -> {
            if (!(gp instanceof PKPlayer)) return;
            PKPlayer pkp = (PKPlayer) gp;
            pkp.setSpectator(true);
            gm.processSpectator(pkp);
            player.sendMessage(Plugin.getPrefix() + "§9Votre mode de jeu a été établi en spectateur.");
            player.sendMessage(Plugin.getPrefix() + "§7Pour revenir joueur : utilisez §f/mg spec off§7.");
        });
    }
}
