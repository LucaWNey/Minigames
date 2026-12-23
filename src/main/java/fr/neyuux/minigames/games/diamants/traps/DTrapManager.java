package fr.neyuux.minigames.games.diamants.traps;

import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.games.diamants.traps.classes.*;
import lombok.Getter;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class DTrapManager {

    private final Map<DangerCard.DangerCardType, DFatalTrap> traps = new EnumMap<>(DangerCard.DangerCardType.class);
    @Getter
    private DFatalTrap activeTrap;

    public DTrapManager() {
        registerTrap(DangerCard.DangerCardType.ARAIGNEE, new DSpiderTrap());
        registerTrap(DangerCard.DangerCardType.DERZERK, new DDerzekTrap());
        registerTrap(DangerCard.DangerCardType.POULET, new DChickenTrap());
        registerTrap(DangerCard.DangerCardType.TNT_RUN, new DTntRunTrap());
        registerTrap(DangerCard.DangerCardType.BACKROOM, new DBackroomsTrap());
    }

    public void registerTrap(DangerCard.DangerCardType type, DFatalTrap trap) {
        this.traps.put(type, trap);
    }

    public void trigger(DangerCard.DangerCardType type, Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal) {
        cleanupCurrentTrap();

        DFatalTrap trap = this.traps.get(type);
        if (trap != null) {
            this.activeTrap = trap;
            trap.trigger(expedition, room, victims, fatal);
        }
    }

    public void showActiveTrapTo(Player player) {
        if (this.activeTrap != null && player != null) {
            this.activeTrap.showTo(player);
        }
    }

    public void cleanupCurrentTrap() {
        if (this.activeTrap != null) {
            this.activeTrap.cleanup();
            this.activeTrap = null;
        }
    }

}