package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiamantsPureLogicTest {

    @Test
    void treasureCardValueSwitchesAfterThreeClaimedTreasures() {
        TreasureCard card = new TreasureCard();
        int base = Diamants.CONFIG.getBaseTreasureValue();
        int high = Diamants.CONFIG.getHighTreasureValue();

        assertEquals(base, card.getValue(0));
        assertEquals(base, card.getValue(2));
        assertEquals(high, card.getValue(3));
        assertEquals(high, card.getValue(5));
    }

    @Test
    void dangerCardTypesExposeFrenchDisplayNames() {
        assertEquals("Araignée", DangerCard.DangerCardType.ARAIGNEE.getDisplayName());
        assertEquals("Derzerk", DangerCard.DangerCardType.DERZERK.getDisplayName());
        assertEquals("Poulet", DangerCard.DangerCardType.POULET.getDisplayName());
        assertEquals("TNT Run", DangerCard.DangerCardType.TNT_RUN.getDisplayName());
        assertEquals("Backroom", DangerCard.DangerCardType.BACKROOM.getDisplayName());
    }
}
