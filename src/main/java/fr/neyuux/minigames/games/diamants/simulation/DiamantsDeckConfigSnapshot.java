package fr.neyuux.minigames.games.diamants.simulation;

import fr.neyuux.minigames.games.diamants.DiamantsConfiguration;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import lombok.Getter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Getter
public class DiamantsDeckConfigSnapshot {

    private final int[] diamondCards;
    private final Map<DangerCard.DangerCardType, Integer> trapCopies;
    private final int trapTypesCount;
    private final int expeditions;
    private final int treasures;
    private final int baseTreasureValue;
    private final int highTreasureValue;
    private final int playerCount;
    private final int[] encodedDeck;
    private final String configSignature;
    private final String configKey;

    private DiamantsDeckConfigSnapshot(
            int[] diamondCards,
            Map<DangerCard.DangerCardType, Integer> trapCopies,
            int expeditions,
            int treasures,
            int baseTreasureValue,
            int highTreasureValue,
            int playerCount,
            int[] encodedDeck
    ) {
        this.diamondCards = diamondCards;
        this.trapCopies = Collections.unmodifiableMap(trapCopies);
        this.trapTypesCount = trapCopies.size();
        this.expeditions = expeditions;
        this.treasures = treasures;
        this.baseTreasureValue = baseTreasureValue;
        this.highTreasureValue = highTreasureValue;
        this.playerCount = playerCount;
        this.encodedDeck = encodedDeck;
        this.configSignature = buildSignature(
                diamondCards, trapCopies, expeditions, treasures, baseTreasureValue, highTreasureValue, playerCount
        );
        this.configKey = playerCount + "p_" + sha256Short(this.configSignature);
    }

    public static DiamantsDeckConfigSnapshot fromConfiguration(DiamantsConfiguration config, int playerCount) {
        return fromCards(
                config.getDefaultDeck(),
                config.getExpeditionsCount(),
                config.getBaseTreasureValue(),
                config.getHighTreasureValue(),
                playerCount
        );
    }

    public static DiamantsDeckConfigSnapshot fromCards(
            List<Card> deck,
            int expeditions,
            int baseTreasureValue,
            int highTreasureValue,
            int playerCount
    ) {
        List<Integer> diamonds = new ArrayList<>();
        Map<DangerCard.DangerCardType, Integer> traps = new EnumMap<>(DangerCard.DangerCardType.class);
        int treasureCount = 0;

        for (Card card : deck) {
            if (card instanceof DiamondsCard) {
                int val = ((DiamondsCard) card).getDiamonds();
                if (val > 0) {
                    diamonds.add(val);
                }
            } else if (card instanceof DangerCard) {
                DangerCard.DangerCardType type = ((DangerCard) card).getCardType();
                traps.merge(type, 1, Integer::sum);
            } else if (card instanceof TreasureCard) {
                treasureCount++;
            }
        }

        int[] sortedDiamonds = new int[diamonds.size()];
        for (int i = 0; i < diamonds.size(); i++) {
            sortedDiamonds[i] = diamonds.get(i);
        }
        Arrays.sort(sortedDiamonds);

        int totalCards = sortedDiamonds.length + treasureCount;
        for (int count : traps.values()) {
            totalCards += count;
        }

        int[] encoded = new int[totalCards];
        int idx = 0;
        for (int val : sortedDiamonds) {
            encoded[idx++] = val;
        }
        for (int i = 0; i < treasureCount; i++) {
            encoded[idx++] = 0;
        }
        for (DangerCard.DangerCardType type : DangerCard.DangerCardType.values()) {
            int count = traps.getOrDefault(type, 0);
            int code = -(type.ordinal() + 1);
            for (int i = 0; i < count; i++) {
                encoded[idx++] = code;
            }
        }

        return new DiamantsDeckConfigSnapshot(
                sortedDiamonds,
                traps,
                Math.max(1, expeditions),
                treasureCount,
                baseTreasureValue,
                highTreasureValue,
                Math.max(1, playerCount),
                encoded
        );
    }

    public int getDeckSize() {
        return this.encodedDeck.length;
    }

    public List<Integer> getDiamondCardsList() {
        List<Integer> list = new ArrayList<>(this.diamondCards.length);
        for (int val : this.diamondCards) {
            list.add(val);
        }
        return list;
    }

    private static String buildSignature(
            int[] diamondCards,
            Map<DangerCard.DangerCardType, Integer> trapCopies,
            int expeditions,
            int treasures,
            int baseTreasureValue,
            int highTreasureValue,
            int playerCount
    ) {
        StringBuilder sb = new StringBuilder(128);
        sb.append("d=");
        for (int i = 0; i < diamondCards.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(diamondCards[i]);
        }

        sb.append("|t=");
        List<DangerCard.DangerCardType> sortedTypes = new ArrayList<>(trapCopies.keySet());
        sortedTypes.sort((a, b) -> a.name().compareTo(b.name()));
        for (int i = 0; i < sortedTypes.size(); i++) {
            if (i > 0) sb.append(',');
            DangerCard.DangerCardType type = sortedTypes.get(i);
            sb.append(type.name()).append(':').append(trapCopies.get(type));
        }

        sb.append("|e=").append(expeditions);
        sb.append("|tr=").append(treasures).append('@').append(baseTreasureValue).append('/').append(highTreasureValue);
        sb.append("|n=").append(playerCount);
        return sb.toString();
    }

    private static String sha256Short(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(16);
            for (int i = 0; i < 8; i++) {
                int b = digest[i] & 0xFF;
                if (b < 16) hex.append('0');
                hex.append(Integer.toHexString(b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
