package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.utils.PotionAttackDamageNerf;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.EnumSet;
import java.util.Set;

@Getter
@Setter
public class PvPKitsConfiguration {

    public static final double MIN_STRENGTH_PERCENT = 1.0;
    public static final double MAX_STRENGTH_PERCENT = 130.0;

    private double strengthPercentage = 25.0;
    private boolean hideKits = false;
    private boolean healthInTab = true;
    private boolean ranked = true;
    private final Set<PKTeamPreset> disabledTeams = EnumSet.noneOf(PKTeamPreset.class);
    private final Set<KitType> disabledKits = EnumSet.noneOf(KitType.class);

    public void setStrengthPercentage(double strengthPercentage) {
        this.strengthPercentage = Math.max(MIN_STRENGTH_PERCENT, Math.min(MAX_STRENGTH_PERCENT, strengthPercentage));
        PotionAttackDamageNerf.setBonusPercentPerLevel(this.strengthPercentage);
    }

    public void adjustStrengthPercentage(double delta) {
        this.setStrengthPercentage(this.strengthPercentage + delta);
    }

    public boolean isTeamEnabled(PKTeamPreset preset) {
        return preset != null && !this.disabledTeams.contains(preset);
    }

    public void toggleTeam(PKTeamPreset preset) {
        if (preset == null) return;
        if (!this.disabledTeams.remove(preset)) {
            this.disabledTeams.add(preset);
        }
    }

    public boolean isKitEnabled(KitType kitType) {
        return kitType != null && !this.disabledKits.contains(kitType);
    }

    public void toggleKit(KitType kitType) {
        if (kitType == null) return;
        if (!this.disabledKits.remove(kitType)) {
            this.disabledKits.add(kitType);
        }
    }

    public void applyHealthInTab(boolean enable) {
        Scoreboard mainBoard = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective healthObj = mainBoard.getObjective("health");
        if (enable) {
            if (healthObj == null) {
                healthObj = mainBoard.registerNewObjective("health", "health");
                healthObj.setDisplayName("§c\u2764");
            }
            healthObj.setDisplaySlot(DisplaySlot.PLAYER_LIST);
        } else if (healthObj != null && healthObj.getDisplaySlot() == DisplaySlot.PLAYER_LIST) {
            healthObj.setDisplaySlot(null);
        }
    }
}
