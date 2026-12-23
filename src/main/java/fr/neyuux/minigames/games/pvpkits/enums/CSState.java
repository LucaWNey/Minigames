package fr.neyuux.minigames.games.pvpkits.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;

@Getter
public enum CSState {
    READY(
            "§8[§2§l\u2714§8] §eCapacité spéciale §8[§2§l\u2714§8]",
            Arrays.asList(
                    "§aStatut de la capacité spéciale \u21D2 §r§2§l\u2714",
                    "§2§l\u21D2 §a§lCapacité spéciale, §nCHARGÉE §2§l\u2714"
            ),
            "§a§lChargée"
    ),
    WAITING(
            "§8[§f§l?§8] §eCapacité spéciale §8[§f§l?§8]",
            Arrays.asList(
                    "§7Statut de la capacité spéciale \u21D2 §r§f§l\u221E",
                    "§f§l\u21D2 §7§lCapacité spéciale, §f§nEN ATTENTE §f§l?"
            ),
            "§f§lEn Attente"
    ),
    USED(
            "§8[§4§l\u2716§8] §eCapacité spéciale §8[§4§l\u2716§8]",
            Arrays.asList(
                    "§cStatut de la capacité spéciale \u21D2 §r§4§l\u2716",
                    "§4§l\u21D2 §c§lCapacité spéciale, §4§nUTILISÉE §4§l\u2716"
            ),
            "§4§lUtilisée"
    );

    private final String itemName;
    private final List<String> itemLore;
    private final String scoreboardLine;

    CSState(String itemName, List<String> itemLore, String scoreboardLine) {
        this.itemName = itemName;
        this.itemLore = itemLore;
        this.scoreboardLine = scoreboardLine;
    }
}
