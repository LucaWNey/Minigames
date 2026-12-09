package fr.neyuux.minigames.games.diamants.traps;

import fr.neyuux.minigames.games.diamants.DPlayer;
import fr.neyuux.minigames.games.diamants.Expedition;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;

import java.util.List;

public interface DFatalTrap {

    void trigger(Expedition expedition, DRoom room, List<DPlayer> victims, boolean fatal);

    void cleanup();

}