package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.games.pvpkits.kits.impl.ToadKit;
import fr.neyuux.minigames.teams.GameTeamColor;
import fr.neyuux.minigames.utils.PotionAttackDamageNerf;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PvPKitsMechanicsTest {

    @Test
    void strengthNerfComputesDirectPercentPerLevel() {
        assertEquals(1.30, PotionAttackDamageNerf.computeBonusMultiplier(0, 130.0), 1e-6);
        assertEquals(2.60, PotionAttackDamageNerf.computeBonusMultiplier(1, 130.0), 1e-6);
        assertEquals(0.25, PotionAttackDamageNerf.computeBonusMultiplier(0, 25.0), 1e-6);
        assertEquals(0.50, PotionAttackDamageNerf.computeBonusMultiplier(1, 25.0), 1e-6);
        assertEquals(0.0, PotionAttackDamageNerf.computeBonusMultiplier(0, -10.0), 1e-6);
    }

    @Test
    void toadToxicCloudBoundaryCheckMatchesFourBlockRadius() {
        assertTrue(ToadKit.isInsideCloud(0.0, 0.0, 0.0, ToadKit.CLOUD_RADIUS));
        assertTrue(ToadKit.isInsideCloud(4.0, 0.0, 0.0, ToadKit.CLOUD_RADIUS));
        assertTrue(ToadKit.isInsideCloud(2.0, 2.0, 2.0, ToadKit.CLOUD_RADIUS));
        assertFalse(ToadKit.isInsideCloud(4.1, 0.0, 0.0, ToadKit.CLOUD_RADIUS));
        assertFalse(ToadKit.isInsideCloud(3.0, 3.0, 0.0, ToadKit.CLOUD_RADIUS));
    }

    @Test
    void teamPresetMapsDarkGrayToOldBlackSign() {
        assertEquals(GameTeamColor.DARK_GRAY, PKTeamPreset.DARK_GRAY.getTeamColor());
        assertEquals(PKTeamPreset.DARK_GRAY, PKTeamPreset.fromSignLine("§8Noir"));
        assertEquals(PKTeamPreset.DARK_GRAY, PKTeamPreset.fromColorCode("§8"));
        assertEquals(PKTeamPreset.RED, PKTeamPreset.fromSignLine("§4Rouge"));
        assertEquals(PKTeamPreset.PINK, PKTeamPreset.fromSignLine("§dRose"));
        assertEquals(6, PKTeamPreset.values().length);
    }

    @Test
    void buildTeamRankingOrdersWinnerFirstThenReverseElimination() {
        PKTeam red = new PKTeam(Collections.emptyList(), PKTeamPreset.RED);
        PKTeam blue = new PKTeam(Collections.emptyList(), PKTeamPreset.BLUE);
        PKTeam green = new PKTeam(Collections.emptyList(), PKTeamPreset.GREEN);

        List<PKTeam> ranking = PvPKitsGame.buildTeamRanking(
                Arrays.asList(red, blue, green),
                Arrays.asList(green, blue),
                red
        );
        assertEquals(Arrays.asList(red, blue, green), ranking);
    }

    @Test
    void kitMetadataContainsAllTenKitsAndExpectedChoiceFlags() {
        assertEquals(10, KitType.values().length);
        assertTrue(KitType.PYROMANE.isHasCSChoice());
        assertTrue(KitType.SORCIERE.isHasCSChoice());
        assertTrue(KitType.HEALER.isHasCSChoice());
        assertTrue(KitType.XRAYEUR.isHasCSChoice());
        assertTrue(KitType.MILITAIRE.isHasCSChoice());
        assertFalse(KitType.TOAD.isHasCSChoice());
        assertFalse(KitType.LG.isHasCSChoice());
        assertFalse(KitType.BISCUIT.isHasCSChoice());
        assertFalse(KitType.MACRON.isHasCSChoice());
        assertFalse(KitType.ALLAHU_AKBAR.isHasCSChoice());
        assertNotNull(CSState.READY.getScoreboardLine());
        assertNotNull(CSState.WAITING.getScoreboardLine());
        assertNotNull(CSState.USED.getScoreboardLine());
    }

    @Test
    void lastSurvivingEnemyBlocksInfection() {
        assertTrue(PvPKitsGame.isLastSurvivingEnemy(2, 1));
        assertFalse(PvPKitsGame.isLastSurvivingEnemy(2, 2));
        assertFalse(PvPKitsGame.isLastSurvivingEnemy(3, 1));
        assertFalse(PvPKitsGame.isLastSurvivingEnemy(3, 2));
    }
}
