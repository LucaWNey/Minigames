package fr.neyuux.minigames.games.diamants.config;

import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class DiamantsConfiguration {

    private List<Card> defaultDeck = new ArrayList<>();
    private int expeditionsCount = 5;
    private int choiceTimeSeconds = 60;
    private int baseTreasureValue = 5;
    private int highTreasureValue = 10;

    public DiamantsConfiguration() {
        this.fillDefaultDeck();
    }

    public void fillDefaultDeck() {
        this.defaultDeck.clear();

        for (int i = 0; i < 5; i++) {
            this.defaultDeck.add(new TreasureCard());
        }

        int[] defaultDiamonds = {1, 2, 3, 4, 5, 5, 7, 7, 9, 11, 11, 13, 14, 15, 17};
        for (int value : defaultDiamonds) {
            this.defaultDeck.add(new DiamondsCard(value));
        }

        for (DangerCard.DangerCardType type : DangerCard.DangerCardType.values()) {
            for (int i = 0; i < 3; i++) {
                this.defaultDeck.add(new DangerCard(type));
            }
        }
    }

    public long countDangers(DangerCard.DangerCardType type) {
        return defaultDeck.stream()
                .filter(c -> c instanceof DangerCard && ((DangerCard) c).getCardType() == type)
                .count();
    }

    public void removeOneDanger(DangerCard.DangerCardType type) {
        defaultDeck.stream()
                .filter(c -> c instanceof DangerCard && ((DangerCard) c).getCardType() == type)
                .findFirst()
                .ifPresent(defaultDeck::remove);
    }

    public long countDiamonds(int value) {
        return defaultDeck.stream()
                .filter(c -> c instanceof DiamondsCard && ((DiamondsCard) c).getDiamonds() == value)
                .count();
    }

    public void removeOneDiamond(int value) {
        defaultDeck.stream()
                .filter(c -> c instanceof DiamondsCard && ((DiamondsCard) c).getDiamonds() == value)
                .findFirst()
                .ifPresent(defaultDeck::remove);
    }

    public long countTreasures() {
        return defaultDeck.stream().filter(c -> c instanceof TreasureCard).count();
    }

    public void removeOneTreasure() {
        defaultDeck.stream()
                .filter(c -> c instanceof TreasureCard)
                .findFirst()
                .ifPresent(defaultDeck::remove);
    }
}