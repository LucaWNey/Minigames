package fr.neyuux.minigames.items;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.utils.NMSUtils;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import org.bukkit.event.block.Action;

public class CustomItemListener extends GameListener {

    private static final Map<String, BiConsumer<HumanEntity, Event>> HANDLERS = new ConcurrentHashMap<>();

    public static void registerHandler(String itemId, BiConsumer<HumanEntity, Event> handler) {
        if (itemId == null || itemId.isEmpty() || handler == null) return;
        HANDLERS.put(itemId, handler);
    }

    public static void unregisterHandler(String itemId) {
        if (itemId != null) {
            HANDLERS.remove(itemId);
        }
    }

    public static void clearHandlers() {
        HANDLERS.clear();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL) return;
        ItemStack item = event.getItem();
        if (item == null) return;

        String id = NMSUtils.getItemNbtString(item, CustomItemStack.NBT_ITEM_ID_KEY);
        if (id == null) return;

        BiConsumer<HumanEntity, Event> handler = HANDLERS.get(id);
        if (handler != null) {
            event.setCancelled(true);
            handler.accept(event.getPlayer(), event);
        }
    }

    @EventHandler
    public void onClickInv(InventoryClickEvent event) {
        ItemStack item = event.getCurrentItem();
        if (item == null) return;

        String id = NMSUtils.getItemNbtString(item, CustomItemStack.NBT_ITEM_ID_KEY);
        if (id == null) return;

        BiConsumer<HumanEntity, Event> handler = HANDLERS.get(id);
        if (handler != null) {
            event.setCancelled(true);
            handler.accept(event.getWhoClicked(), event);
        }
    }
}
