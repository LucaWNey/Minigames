package fr.neyuux.minigames.games.pvpkits.items;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class SpecialAbilityItem extends CustomItemStack {

    public static final String ID = "pvpkits_special_ability";

    public SpecialAbilityItem(CSState state) {
        super(Material.DEAD_BUSH, 1);
        this.setDisplayName(state.getItemName());
        this.setLore(state.getItemLore());
        this.addGlowEffect();
        this.setUsable(ID);
    }

    public static int findSlot(Inventory inventory) {
        return CustomItemStack.getSlot(inventory, ID);
    }

    public static boolean isSpecialAbilityItem(ItemStack stack) {
        return stack != null && ID.equals(NMSUtils.getItemNbtString(stack, CustomItemStack.NBT_ITEM_ID_KEY));
    }

    @Override
    public void use(HumanEntity human, Event event) {
        super.use(human, event);
        if (!(human instanceof Player) || !(event instanceof PlayerInteractEvent)) return;
        Action action = ((PlayerInteractEvent) event).getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        GameManager gm = Plugin.getInstance().getGameManager();
        if (!(gm.getGameClass() instanceof PvPKits) || gm.getCurrentState() != GameState.PLAYING) return;

        PvPKitsGame game = ((PvPKits) gm.getGameClass()).getCurrentGame();
        if (game == null) return;

        gm.getPlayer((Player) human).ifPresent(gp -> {
            if (gp instanceof PKPlayer) {
                game.handleSpecialAbilityInteract((PKPlayer) gp);
            }
        });
    }
}
