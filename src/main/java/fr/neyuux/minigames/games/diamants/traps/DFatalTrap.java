package fr.neyuux.minigames.games.diamants.traps;

import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.List;

public interface DFatalTrap {

    void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal);

    void cleanup();

    default void showTo(Player player) {
    }

    default String getDeathMessage(DPlayer victim, @Nullable Entity killer) {
        String color = victim.getTeamColor() != null ? victim.getTeamColor() : "§f";
        return color + victim.getName() + " §ca succombé à la calamité !";
    }
}