package fr.neyuux.minigames.games.pvpkits.items;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class ConfirmKitItem extends CustomItemStack {

    public static final String ID = "pvpkits_confirm_kit";
    public static final String NBT_KIT_KEY = "pk_kit_id";

    public ConfirmKitItem(KitType kitType) {
        super(Material.MAGMA_CREAM, 1);
        this.setDisplayName("§a§lChoisir le Kit §7: §b[" + kitType.getDisplayName() + "§r§b]");
        this.setNbtTag(NBT_KIT_KEY, kitType.name());
        this.setUsable(ID);
    }

    @Override
    public void use(HumanEntity human, Event event) {
        super.use(human, event);
        if (!(human instanceof Player) || !(event instanceof PlayerInteractEvent)) return;
        PlayerInteractEvent interact = (PlayerInteractEvent) event;
        if (interact.getAction() != Action.RIGHT_CLICK_AIR && interact.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        GameManager gm = Plugin.getInstance().getGameManager();
        if (!(gm.getGameClass() instanceof PvPKits)) return;
        if (gm.getCurrentState() != GameState.WAITING && gm.getCurrentState() != GameState.STARTING) return;

        ItemStack item = interact.getItem();
        String kitName = NMSUtils.getItemNbtString(item, NBT_KIT_KEY);
        KitType kitType = KitType.fromName(kitName);
        if (kitType == null) return;

        PvPKits pvpkits = (PvPKits) gm.getGameClass();
        gm.getPlayer((Player) human).ifPresent(gp -> {
            if (gp instanceof PKPlayer) {
                pvpkits.confirmKit((PKPlayer) gp, kitType);
            }
        });
    }
}
