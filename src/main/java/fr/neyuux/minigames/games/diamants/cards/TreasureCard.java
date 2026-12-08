package fr.neyuux.minigames.games.diamants.cards;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.Diamants;

public class TreasureCard extends Card {

    public TreasureCard() {
        super(Card.CardType.TREASURE);
    }

    public int getValue() {
        if (Plugin.getInstance() != null
                && Plugin.getInstance().getGameManager().getGameClass() instanceof Diamants) {
            Diamants diamants = (Diamants) Plugin.getInstance().getGameManager().getGameClass();
            if (diamants.getCurrentGame() != null && diamants.getCurrentGame().getTreasureCount() >= 3) {
                return Diamants.CONFIG.getHighTreasureValue();
            }
        }
        return Diamants.CONFIG.getBaseTreasureValue();
    }
}