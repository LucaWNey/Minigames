package fr.neyuux.minigames.games.diamants.cards;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.Diamants;

public class TreasureCard extends Card {

    public TreasureCard() {
        super(Card.CardType.TREASURE);
    }

    public int getValue() {
        int claimedCount = 0;
        if (Plugin.getInstance() != null
                && Plugin.getInstance().getGameManager().getGameClass() instanceof Diamants) {
            Diamants diamants = (Diamants) Plugin.getInstance().getGameManager().getGameClass();
            if (diamants.getCurrentGame() != null) {
                claimedCount = diamants.getCurrentGame().getTreasureCount();
            }
        }
        return getValue(claimedCount);
    }

    public int getValue(int claimedCount) {
        return claimedCount >= 3
                ? Diamants.CONFIG.getHighTreasureValue()
                : Diamants.CONFIG.getBaseTreasureValue();
    }
}