package fr.neyuux.minigames.games.pvpkits.inventories;

import fr.neyuux.minigames.games.pvpkits.kits.impl.LoupGarouKit;
import fr.neyuux.minigames.items.CustomItemStack;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Arrays;

public final class LGStuffSelectorInv {

    private LGStuffSelectorInv() {
    }

    public static void open(Player player, LoupGarouKit kit) {
        CSChoiceInv.open(
                player,
                kit.getType().getDisplayName(),
                new CustomItemStack(Material.BOWL)
                        .setDisplayName("§fStuff §a§lCHIEN")
                        .setLore(
                                "§2Casque §fen §lFer §7(Prot 2)",
                                "§1Plastron §ben §lDiamant §7(Prot 1)",
                                "§bPantalon §fen §lFer §7(Prot 2)",
                                "§aBottes §ben §lDiamant §7(Prot 1)",
                                "§4Épée §fen §lFer",
                                "§eGolden Apples §fx3",
                                "§7Potion de Résistance §820s"
                        ).build(),
                "§6§lChoisissez le stuff de votre " + kit.getType().getDisplayName(),
                Arrays.asList(
                        "§fLe stuff §a§lCHIEN §fest orienté tank.",
                        "§fLe stuff §c§lLOUP §fest orienté assassin.",
                        "§7(Cliquez sur votre item de CS si vous fermez.)"
                ),
                new CustomItemStack(Material.RABBIT_STEW)
                        .setDisplayName("§fStuff §c§lLOUP")
                        .setLore(
                                "§2Casque §fen §lFer §7(Prot 1)",
                                "§1Plastron §ben §lDiamant §7(Prot 1)",
                                "§bPantalon §fen §lFer §7(Prot 1)",
                                "§aBottes §fen §lFer",
                                "§4Épée §ben §lDiamant §7(Sharp 1)",
                                "§eGolden Apples §fx2",
                                "§4Potion de Force §830s"
                        ).build(),
                () -> kit.selectStuff(player, LoupGarouKit.StuffChoice.CHIEN),
                () -> kit.selectStuff(player, LoupGarouKit.StuffChoice.LOUP)
        );
    }
}
