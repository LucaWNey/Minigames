package fr.neyuux.minigames.elo;

import lombok.Getter;

@Getter
public enum RankTier {

    IRON("Iron", "§8", true),
    BRONZE("Bronze", "§6", true),
    SILVER("Silver", "§7", true),
    GOLD("Gold", "§e", true),
    PLATINE("Platine", "§3", true),
    EMERAUDE("Émeraude", "§a", true),
    DIAMANT("Diamant", "§b", true),
    PRODIGY("Prodigy", "§d", false),
    PARAGON("Paragon", "§5§l", false),
    THE_ONE("The One", "§c§l", false);

    public static final RankTier[] DIVISION_TIERS = {
            IRON, BRONZE, SILVER, GOLD, PLATINE, EMERAUDE, DIAMANT
    };

    private final String displayName;
    private final String color;
    private final boolean hasDivisions;

    RankTier(String displayName, String color, boolean hasDivisions) {
        this.displayName = displayName;
        this.color = color;
        this.hasDivisions = hasDivisions;
    }

    public String getColoredName() {
        return color + displayName;
    }
}