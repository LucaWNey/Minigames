package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import fr.neyuux.minigames.games.diamants.config.Deck;
import fr.neyuux.minigames.games.diamants.config.DiamantsConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeckTest {

    @Test
    void defaultConfigurationContainsExpectedCardsAndCounts() {
        DiamantsConfiguration config = new DiamantsConfiguration();

        assertEquals(5, config.countTreasures());
        for (DangerCard.DangerCardType type : DangerCard.DangerCardType.values()) {
            assertEquals(3, config.countDangers(type));
        }

        // 5 trésors + 15 cartes diamants + 5*3 dangers = 35 cartes
        int expectedTotal = 5 + 15 + (DangerCard.DangerCardType.values().length * 3);
        assertEquals(expectedTotal, config.getDefaultDeck().size());

        assertEquals(2, config.countDiamonds(5));
        assertEquals(1, config.countDiamonds(17));

        config.removeOneTreasure();
        assertEquals(4, config.countTreasures());

        config.removeOneDiamond(5);
        assertEquals(1, config.countDiamonds(5));

        config.removeOneDanger(DangerCard.DangerCardType.ARAIGNEE);
        assertEquals(2, config.countDangers(DangerCard.DangerCardType.ARAIGNEE));
    }

    @Test
    void deckDrawPushTopAddCardsAndShuffleMaintainIntegrity() {
        Deck deck = new Deck();
        deck.fillDefault();

        List<Card> drawn = new ArrayList<>();
        Card card;
        while ((card = deck.draw()) != null) {
            drawn.add(card);
        }

        assertEquals(35, drawn.size());
        assertNull(deck.draw());

        TreasureCard priorityCard = new TreasureCard();
        DiamondsCard otherCard = new DiamondsCard(7);
        deck.addCards(Arrays.asList(otherCard));
        deck.pushTop(priorityCard);

        assertSame(priorityCard, deck.draw());
        assertSame(otherCard, deck.draw());
        assertNull(deck.draw());

        deck.addCards(drawn);
        deck.shuffle();

        int remaining = 0;
        while (deck.draw() != null) {
            remaining++;
        }
        assertEquals(35, remaining);
    }
}
