package fr.neyuux.minigames.elo;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;

@Getter
@AllArgsConstructor
public class EloDelta {

    private final UUID playerUuid;
    private final int placement;
    private final int pointsBefore;
    private final int pointsAfter;
    private final int pointsDelta;
    private final double mmrBefore;
    private final double mmrAfter;
    private final RankDisplay rankBefore;
    private final RankDisplay rankAfter;

    public boolean isPromoted() {
        return rankAfter.isHigherTierOrDivisionThan(rankBefore);
    }

    public boolean isDemoted() {
        return rankAfter.isLowerTierOrDivisionThan(rankBefore);
    }

    /**
     * Formate le delta pour le chat (ex: "§a+24 LP", "§c-12 LP", "§7±0 LP").
     */
    public String formatDelta() {
        String unit = rankAfter.getTier().isHasDivisions() ? "LP" : "pts";
        if (pointsDelta > 0) {
            return "§a+" + pointsDelta + " " + unit;
        }
        if (pointsDelta < 0) {
            return "§c" + pointsDelta + " " + unit;
        }
        return "§7±0 " + unit;
    }
}