package fr.neyuux.minigames.games.diamants.cards;

import lombok.Getter;

public class DangerCard extends Card {
    @Getter
    private final DangerCardType cardType;

    public DangerCard(DangerCardType cardType){

        super(Card.CardType.DANGER);
        this.cardType = cardType;
    }

    public enum DangerCardType {
        ARAIGNEE,
        DERZERK,
        POULET,
        TNT_RUN,
        BACKROOM,
    }








}
