package fr.neyuux.minigames.items;

import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.inventories.GameSelectorInv;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;

public class GameSelectorItem extends CustomItemStack {

    public GameSelectorItem() {
        super(Material.COMPASS);
        this.setDisplayName("§6§lSélection du Jeu");
        this.setLore(" §8» §7Cliquer pour choisir un mini-jeu");
        this.addGlowEffect();
        this.setUsable();
    }

    @Override
    public void use(HumanEntity player, Event event) {
        if (!(player instanceof Player) || !MGCommand.OP_USE.test((Player) player)) return;
        GameSelectorInv.INVENTORY.open((Player) player);
    }
}