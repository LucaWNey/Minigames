package fr.neyuux.minigames.games.pvpkits.kits;

import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.kits.impl.AllahuAkbarKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.BiscuitKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.HealerKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.LoupGarouKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.MacronKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.MilitaireKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.PyromaneKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.SorciereKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.ToadKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.XRayeurKit;
import lombok.Getter;
import org.bukkit.Material;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;

@Getter
public enum KitType {

    TOAD(
            "§4§lT§2§lo§3§la§e§ld",
            "§7§lN§5uage §2§lT§aoxique",
            Material.RED_MUSHROOM,
            1, 3, 4, false,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§7§lN§5uage §2§lT§aoxique§7\" §6§l§n:§e Pose un nuage",
                    "§ede particules (rayon 4 blocs, 12s) qui applique",
                    "§eWither II aux ennemis (persiste 4s en sortant).",
                    "§b§nPassif§r §b§n:§f Obtient Régénération près de ses alliés §o(3 blocs)",
                    "§2Casque §6en §lCuir§7(§8Prot §46§7, §3Ub §f1§7, §5Thorns §46§7) §fx2",
                    "§1Plastron §fen §lFer§7(§8Protection §a2§7)",
                    "§bPantalon §fen §lFer§7(§8Protection §a2§7)",
                    "§aBottes §fen §lFer§7(§8Protection §a2§7)",
                    "§4Épée §ben §lDiamant§7(§4Sharpness §f1§7)",
                    "§2Potion de Poison §833s",
                    "§8Potion de Wither §820s",
                    "§9§nClasse§r §9§n:§1 Combattant"
            ),
            ToadKit::new
    ),
    PYROMANE(
            "§c§lP§6§ly§c§lr§6§lo§c§lm§6§la§c§ln§6§le",
            null,
            Material.BLAZE_POWDER,
            11, 8, -6, true,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§6§lT§eourbillon de §6§lL§6ave§7\" §6§l§n:§e Fait",
                    "§eapparaître du feu et de la lave autour du joueur.",
                    "§f§lOU",
                    "§6§l§nCapacité Spéciale 2§r §7\"§6§lI§enflammation §4§lV§5ampirique§7\" : §eLe",
                    "§efeu régénère le joueur, mais la durabilité du briquet",
                    "§epasse à 10.",
                    "§2Casque §7en §lMaille§7(§8Protection §f1, §6Fire§8Prot §a2§7)",
                    "§1Plastron §7en §lMaille§7(§8Protection §a2, §6Fire§8Prot §a2§7)",
                    "§bPantalon §7en §lMaille§7(§8Protection §c4, §6Fire§8Prot §e3§7)",
                    "§aBottes §7en §lMaille§7(§8Protection §c4, §6Fire§8Prot §c4§7, §cProj§8Prot §a2§7)",
                    "§4Épée §7en §lPierre§7(§4Sharpness §a2, §6Fire Aspect §f1§7)",
                    "§cArc§7(§6Flame§7) §fFlèches x16",
                    "§6Briquet",
                    "§9§nClasse§r §9§n:§1 Tireur"
            ),
            PyromaneKit::new
    ),
    LG(
            "§4§lL§8§lG",
            "§b§lV§4§lG§c§lP§4§lL§8§lG§f§lB§3§lA§7§lA",
            Material.MONSTER_EGG,
            3, 18, 4, false,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§b§lV§4§lG§c§lP§4§lL§8§lG§f§lB§3§lA§7§lA§7\" §6§l§n:§e Transforme le joueur ",
                    "§een §7\"§b§lV§4§lG§c§lP§4§lL§8§lG§f§lB§3§lA§7§lA§7\" §e§oplus d'infos dans le chat...",
                    "§b§nPassif§r §b§n:§f A le choix entre le stuff §a§lChien §fou §c§lLoup",
                    "§b§nPassif§r §b§n:§f Possède seulement 7.5 coeurs",
                    "",
                    "§cStuff §lLoup §7: §fFer/Diamant, Épée Diamant Sharp 1, 2 GA, Force 30s",
                    "§aStuff §lChien §7: §fFer/Diamant Tank, Épée Fer, 3 GA, Résistance 20s",
                    "§9§nClasse§r §9§n:§1 Assassin"
            ),
            LoupGarouKit::new
    ),
    SORCIERE(
            "§5§lSorcière",
            null,
            Material.POTION,
            13, 23, -6, true,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§5§lC§c§lorbeau §5§lN§c§liqueur§7\" §6§l§n:",
                    "§eRetire 3 coeurs d'un seul coup à tous les joueurs",
                    "§eadverses. §e§o(Ne tue pas)",
                    "§f§lOU",
                    "§6§l§nCapacité Spéciale 2§r §7\"§2§lE§5mpoisonnement§7\" §6§l§n:",
                    "§eRetire 2 coeurs permanents et donne Poison pendant 10s",
                    "§eau joueur sélectionné.",
                    "§2Casque §6en §lCuir§7(§8Protection §e3§7)",
                    "§1Plastron §ben §lDiamant§7(§8Protection §a2§7)",
                    "§bPantalon §6en §lCuir§7(§8Protection §45§7)",
                    "§aBottes §ben §lDiamant§7(§8Protection §a2§7)",
                    "§4Épée §6en §lBois§7(§4Sharpness §c4§7)",
                    "§6Générateur de potions §e(30s cooldown)",
                    "§5Instant Damage §f1 & §c2§7, §8Slowness 20s§7, §7Weakness 20s",
                    "§9§nClasse§r §9§n:§1 Mage de Combat"
            ),
            SorciereKit::new
    ),
    HEALER(
            "§d§lH§f§le§d§la§f§ll§d§le§f§lr",
            null,
            Material.GOLDEN_APPLE,
            5, 33, 4, true,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§5§lR§d§légénération§7\" §6§l§n:§e Donne",
                    "§erégénération 3 pendant 7 secondes à toute",
                    "§el'équipe du joueur.",
                    "§f§lOU",
                    "§6§l§nCapacité Spéciale 2§7 \"§c§lR§6§léanimation§7\" §6§l§n:§e Permet",
                    "§ede ressusciter un membre mort de l'équipe.",
                    "§2Casque §fen §lFer§7(§8Protection §a2§7)",
                    "§1Plastron §fen §lFer§7(§8Protection §f1§7)",
                    "§bPantalon §fen §lFer§7(§8Protection §f1§7)",
                    "§aBottes §fen §lFer§7(§8Protection §a2§7)",
                    "§4Épée §fen §lFer§7(§4Sharpness §f1, §dKB §f1§7)",
                    "§dInstant Health §f1 & §c2§7, §dRegen §f1 33s & §c2 16s",
                    "§9§nClasse§r §9§n:§1 Soutien"
            ),
            HealerKit::new
    ),
    XRAYEUR(
            "§b§lXRayeur",
            null,
            Material.DIAMOND_ORE,
            15, 38, -6, true,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§b§lT§e§lP §4Aura§7\" §6§l§n:§e Permet de se téléporter",
                    "§eà un joueur aléatoire de la partie. §oPossède 3 utilisations",
                    "§f§lOU",
                    "§6§l§nCapacité Spéciale 2§7 \"§b§lT§e§le§b§ll§e§le§b§lp§e§lo§b§lr§e§lt§7\" §6§l§n:§e Téléporte tous les",
                    "§ejoueurs de l'équipe actuelle sur un autre joueur.",
                    "§b§nPassif§r §b§n:§f Possède Weakness et Slowness",
                    "§bFull Diamant§7, §4Épée Diamant§7, §dPioche Effi 3",
                    "§e5 Pommes en Or§7, §932 Blocs d'Or§7, §916 Blocs de Diamant",
                    "§9§nClasse§r §9§n:§1 Tank"
            ),
            XRayeurKit::new
    ),
    BISCUIT(
            "§f§lBiscuit",
            "§c§lM§f§lÉ§c§lG§f§lA §f§lBiscuit",
            Material.COOKIE,
            7, 48, 4, false,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§c§lM§f§lÉ§c§lG§f§lA§7 §f§lBiscuit§7\" §6§l§n:§e Donne",
                    "§eun §7\"§c§lM§f§lÉ§c§lG§f§lA§7 §f§lBiscuit§7\"§e.",
                    "  §e=> (§4Force §811s§e)",
                    "  §e=> (§7Résistance §89s§e)",
                    "  §e=> (§bSpeed 2 §814s§e)",
                    "§fFer Prot 2/2/1/2§7, §4Épée Fer Sharp 2§7, §dPioche Pierre Effi 1",
                    "§e3 Pommes en Or§7, §c5 Super Biscuits",
                    "§916 Blocs de Charbon§7, §98 Blocs de Fer"
            ),
            BiscuitKit::new
    ),
    MACRON(
            "§e§lM§6§la§e§lc§6§lr§e§lo§6§ln",
            "§e§lGilets Jaunes",
            Material.GOLD_INGOT,
            17, 53, -6, false,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§e§lGilets Jaunes§7\" §6§l§n:§e Fait",
                    "§eapparaître des Gilets Jaunes à toutes",
                    "§eles intersections de la map. §oDure 17s.",
                    "§b§nPassif§r §b§n:§f Obtient Régénération lorsqu'aucun",
                    "§fennemi ne se trouve à moins de 30 blocs.",
                    "§eOr Prot 3/3/4/2§7, §4Épée Or Sharp 3",
                    "§bPotion de Speed 60s§7, §9Oeuf de C.R.S x2",
                    "§9§nClasse§r §9§n:§1 Combattant défensif"
            ),
            MacronKit::new
    ),
    MILITAIRE(
            "§2§lMilit§a§laire",
            null,
            Material.BOW,
            9, 63, 4, true,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§7§lArr§b§lain§7\" §6§l§n:§e Fait tomber",
                    "§edes flèches autour de tous les ennemis. §oDure 12 secondes.",
                    "§eChaque flèche touchée donne 5s de Speed 2 (cumulable).",
                    "§f§lOU",
                    "§6§l§nCapacité Spéciale 2§7 \"§c§lBow§nSPAM§7\" §6§l§n:§e Rend invulnérable",
                    "§eaux coups en mêlée et donne Speed 2 pendant 20s.",
                    "§2Cuir Prot 2§7 / §7Plastron Maille Prot 5 ProjProt 4",
                    "§4Épée Fer Sharp 1§7, §cArc Power 1§7, §f20 Flèches",
                    "§615 Pains Militaire §7(soin 0.5\u2764 + 1\u2764 absorption)",
                    "§9§nClasse§r §9§n:§1 Tireur"
            ),
            MilitaireKit::new
    ),
    ALLAHU_AKBAR(
            "§4§lAllahu §6§lAkbar",
            "§9§lPluie §cde §4§lT§f§lN§4§lT",
            Material.TNT,
            22, 68, -6, false,
            Arrays.asList(
                    "§6§l§nCapacité Spéciale§r §7\"§9§lPluie §cde §4§lT§f§lN§4§lT§7\" §6§l§n:§e Fait",
                    "§epleuvoir des TNT aléatoirement sur la map pendant 20s.",
                    "§7Maille Prot 4/1/1/3 BlastProt 4/2/2/4",
                    "§4Épée Or Sharp 3 KB 2§7, §6Briquet§7, §cTNT x8§7, §6Dirt x16"
            ),
            AllahuAkbarKit::new
    );

    private final String displayName;
    @Nullable
    private final String specialAbilityName;
    private final Material icon;
    private final int menuSlot;
    private final int roomOffsetX;
    private final int roomOffsetZ;
    private final boolean hasCSChoice;
    private final List<String> lore;
    private final BiFunction<PvPKitsGame, PKPlayer, Kit> factory;

    KitType(
            String displayName,
            @Nullable String specialAbilityName,
            Material icon,
            int menuSlot,
            int roomOffsetX,
            int roomOffsetZ,
            boolean hasCSChoice,
            List<String> lore,
            BiFunction<PvPKitsGame, PKPlayer, Kit> factory
    ) {
        this.displayName = displayName;
        this.specialAbilityName = specialAbilityName;
        this.icon = icon;
        this.menuSlot = menuSlot;
        this.roomOffsetX = roomOffsetX;
        this.roomOffsetZ = roomOffsetZ;
        this.hasCSChoice = hasCSChoice;
        this.lore = lore;
        this.factory = factory;
    }

    public Kit createKit(PvPKitsGame game, PKPlayer owner) {
        return this.factory.apply(game, owner);
    }

    @Nullable
    public static KitType fromName(String name) {
        if (name == null) return null;
        for (KitType type : values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return type;
            }
        }
        return null;
    }

    @Nullable
    public static KitType fromDisplayName(String displayName) {
        if (displayName == null) return null;
        for (KitType type : values()) {
            if (type.displayName.equals(displayName)) {
                return type;
            }
        }
        return null;
    }
}
