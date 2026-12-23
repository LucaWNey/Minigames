package fr.neyuux.minigames.games.diamants.config;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.cards.Card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Deck {

    private final List<Card> deck = new ArrayList<>();

    public void fillDefault() {
        this.deck.clear();
        this.deck.addAll(Diamants.CONFIG.getDefaultDeck());
    }

    public void addCards(List<Card> cards) {
        this.deck.addAll(cards);
    }

    public void shuffle() {
        Collections.shuffle(deck, Plugin.RANDOM);
    }

    public Card draw() {
        if (deck.isEmpty()) return null;
        return deck.remove(0);
    }

    public void pushTop(Card card) {
        if (card != null) {
            this.deck.add(0, card);
        }
    }
}