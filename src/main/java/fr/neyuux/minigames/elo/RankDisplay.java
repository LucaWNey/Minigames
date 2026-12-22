package fr.neyuux.minigames.elo;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import javax.annotation.Nullable;

@Getter
@EqualsAndHashCode
public class RankDisplay {

    private static final String[] ROMAN_DIVISIONS = {"IV", "III", "II", "I"};

    private final RankTier tier;
    /**
     * 4 = IV, 3 = III, 2 = II, 1 = I, 0 = pas de division (Prodigy+).
     */
    private final int division;
    /**
     * LP dans la division (0..99) pour Iron..Diamant, ou points Prodigy (rankPoints - 2800) pour Prodigy+.
     */
    private final int displayPoints;
    private final int totalRankPoints;

    private RankDisplay(RankTier tier, int division, int displayPoints, int totalRankPoints) {
        this.tier = tier;
        this.division = division;
        this.displayPoints = displayPoints;
        this.totalRankPoints = totalRankPoints;
    }

    public static RankDisplay resolve(int rankPoints, EloConfig config, @Nullable RankTier dynamicOverride) {
        int safePoints = Math.max(0, rankPoints);

        if (safePoints >= config.getProdigyThreshold()) {
            RankTier resolvedTier = (safePoints >= config.getHighRankMinPoints()
                    && (dynamicOverride == RankTier.THE_ONE || dynamicOverride == RankTier.PARAGON))
                    ? dynamicOverride
                    : RankTier.PRODIGY;
            int prodigyPts = safePoints - config.getProdigyThreshold();
            return new RankDisplay(resolvedTier, 0, prodigyPts, safePoints);
        }

        int pointsPerTier = config.getPointsPerTier();
        int tierIndex = Math.min(RankTier.DIVISION_TIERS.length - 1, safePoints / pointsPerTier);
        RankTier tier = RankTier.DIVISION_TIERS[tierIndex];

        int inTier = safePoints % pointsPerTier;
        int divIndex = Math.min(config.getDivisionsPerTier() - 1, inTier / config.getLpPerDivision());
        int divisionNumber = config.getDivisionsPerTier() - divIndex; // 4 -> IV, 1 -> I
        int lp = inTier % config.getLpPerDivision();

        return new RankDisplay(tier, divisionNumber, lp, safePoints);
    }

    public String getDivisionRoman() {
        if (!tier.isHasDivisions() || division < 1 || division > ROMAN_DIVISIONS.length) {
            return "";
        }
        return ROMAN_DIVISIONS[ROMAN_DIVISIONS.length - division];
    }

    /**
     * Format court sans les points (ex: "§bDiamant II" ou "§c§lThe One").
     */
    public String formatShort() {
        if (tier.isHasDivisions()) {
            return tier.getColor() + tier.getDisplayName() + " " + getDivisionRoman();
        }
        return tier.getColor() + tier.getDisplayName();
    }

    /**
     * Format complet avec LP ou pts (ex: "§bDiamant II §7(45 LP)" ou "§5Paragon §7(210 pts)").
     */
    public String formatFull() {
        if (tier.isHasDivisions()) {
            return formatShort() + " §7(" + displayPoints + " LP)";
        }
        return formatShort() + " §7(" + displayPoints + " pts)";
    }

    public boolean isHigherTierOrDivisionThan(RankDisplay other) {
        if (this.tier.ordinal() != other.tier.ordinal()) {
            return this.tier.ordinal() > other.tier.ordinal();
        }
        if (this.tier.isHasDivisions()) {
            // division 1 (I) > division 4 (IV)
            return this.division < other.division;
        }
        return false;
    }

    public boolean isLowerTierOrDivisionThan(RankDisplay other) {
        if (this.tier.ordinal() != other.tier.ordinal()) {
            return this.tier.ordinal() < other.tier.ordinal();
        }
        if (this.tier.isHasDivisions()) {
            return this.division > other.division;
        }
        return false;
    }
}