package fr.neyuux.minigames.elo;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RankDisplayTest {

    private final EloConfig config = new EloConfig();

    @Test
    void negativePointsClampToIronIVZeroLp() {
        RankDisplay display = RankDisplay.resolve(-50, config, null);
        assertEquals(RankTier.IRON, display.getTier());
        assertEquals(4, display.getDivision());
        assertEquals("IV", display.getDivisionRoman());
        assertEquals(0, display.getDisplayPoints());
        assertEquals(0, display.getTotalRankPoints());
    }

    @Test
    void tierAndDivisionBoundariesResolveCorrectly() {
        RankDisplay iron4 = RankDisplay.resolve(0, config, null);
        assertEquals(RankTier.IRON, iron4.getTier());
        assertEquals(4, iron4.getDivision());
        assertEquals(0, iron4.getDisplayPoints());

        RankDisplay iron4Top = RankDisplay.resolve(99, config, null);
        assertEquals(RankTier.IRON, iron4Top.getTier());
        assertEquals(4, iron4Top.getDivision());
        assertEquals(99, iron4Top.getDisplayPoints());

        RankDisplay iron3 = RankDisplay.resolve(100, config, null);
        assertEquals(RankTier.IRON, iron3.getTier());
        assertEquals(3, iron3.getDivision());
        assertEquals("III", iron3.getDivisionRoman());
        assertEquals(0, iron3.getDisplayPoints());

        RankDisplay iron1Top = RankDisplay.resolve(399, config, null);
        assertEquals(RankTier.IRON, iron1Top.getTier());
        assertEquals(1, iron1Top.getDivision());
        assertEquals("I", iron1Top.getDivisionRoman());
        assertEquals(99, iron1Top.getDisplayPoints());

        RankDisplay bronze4 = RankDisplay.resolve(400, config, null);
        assertEquals(RankTier.BRONZE, bronze4.getTier());
        assertEquals(4, bronze4.getDivision());
        assertEquals(0, bronze4.getDisplayPoints());

        RankDisplay diamant1Top = RankDisplay.resolve(2799, config, null);
        assertEquals(RankTier.DIAMANT, diamant1Top.getTier());
        assertEquals(1, diamant1Top.getDivision());
        assertEquals(99, diamant1Top.getDisplayPoints());
    }

    @Test
    void prodigyAndDynamicOverridesResolveCorrectly() {
        RankDisplay prodigyBase = RankDisplay.resolve(2800, config, null);
        assertEquals(RankTier.PRODIGY, prodigyBase.getTier());
        assertEquals(0, prodigyBase.getDivision());
        assertEquals("", prodigyBase.getDivisionRoman());
        assertEquals(0, prodigyBase.getDisplayPoints());

        RankDisplay prodigyMid = RankDisplay.resolve(2950, config, null);
        assertEquals(RankTier.PRODIGY, prodigyMid.getTier());
        assertEquals(150, prodigyMid.getDisplayPoints());

        // Dynamic override ignored below prodigy threshold
        RankDisplay belowProdigy = RankDisplay.resolve(2799, config, RankTier.THE_ONE);
        assertEquals(RankTier.DIAMANT, belowProdigy.getTier());

        // Non-dynamic override ignored above prodigy threshold
        RankDisplay invalidOverride = RankDisplay.resolve(3000, config, RankTier.GOLD);
        assertEquals(RankTier.PRODIGY, invalidOverride.getTier());

        RankDisplay paragon = RankDisplay.resolve(2950, config, RankTier.PARAGON);
        assertEquals(RankTier.PARAGON, paragon.getTier());
        assertEquals(150, paragon.getDisplayPoints());

        RankDisplay theOne = RankDisplay.resolve(3200, config, RankTier.THE_ONE);
        assertEquals(RankTier.THE_ONE, theOne.getTier());
        assertEquals(400, theOne.getDisplayPoints());
    }

    @Test
    void comparisonsAndFormattingWorkAcrossDivisionsAndTiers() {
        RankDisplay gold3 = RankDisplay.resolve(1320, config, null);
        RankDisplay gold2 = RankDisplay.resolve(1410, config, null);
        RankDisplay plat4 = RankDisplay.resolve(1600, config, null);
        RankDisplay prodigy = RankDisplay.resolve(2850, config, null);

        assertTrue(gold2.isHigherTierOrDivisionThan(gold3));
        assertTrue(gold3.isLowerTierOrDivisionThan(gold2));
        assertTrue(plat4.isHigherTierOrDivisionThan(gold2));
        assertTrue(gold2.isLowerTierOrDivisionThan(plat4));
        assertFalse(gold2.isHigherTierOrDivisionThan(gold2));
        assertFalse(gold2.isLowerTierOrDivisionThan(gold2));

        assertEquals("§eGold III", gold3.formatShort());
        assertEquals("§eGold III §7(20 LP)", gold3.formatFull());
        assertEquals("§dProdigy §7(50 pts)", prodigy.formatFull());

        UUID id = UUID.randomUUID();
        EloDelta positive = new EloDelta(id, 1, 1320, 1410, 90, 1200, 1230, gold3, gold2);
        assertTrue(positive.isPromoted());
        assertFalse(positive.isDemoted());
        assertEquals("§a+90 LP", positive.formatDelta());

        EloDelta negative = new EloDelta(id, 4, 2850, 2835, -15, 1900, 1890, prodigy, prodigy);
        assertFalse(negative.isPromoted());
        assertFalse(negative.isDemoted());
        assertEquals("§c-15 pts", negative.formatDelta());

        EloDelta neutral = new EloDelta(id, 2, 1320, 1320, 0, 1200, 1200, gold3, gold3);
        assertEquals("§7±0 LP", neutral.formatDelta());
    }
}
