package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class DRulesSubCommand extends DiamantsSubCommand {

    public DRulesSubCommand(@NonNull Plugin plugin) {
        super(plugin, "rules", "Affiche les règles du jeu Diamants", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        player.sendMessage("§8§m----------------------------------------");
        player.sendMessage(Plugin.getPrefix() + "§6§lRègles de Diamants");
        player.sendMessage(" §8» §fLa partie dure §e" + Diamants.CONFIG.getExpeditionsCount() + " expéditions§f.");
        player.sendMessage(" §8» §bDiamants §7: partagés équitablement, le reste reste sur le chemin.");
        player.sendMessage(" §8» §6Trésors §7: récupérables uniquement en rentrant §eseul §7("
                + Diamants.CONFIG.getBaseTreasureValue() + " ou " + Diamants.CONFIG.getHighTreasureValue() + "◆).");
        player.sendMessage(" §8» §cDangers §7: la 1re rencontre est sans danger, la §c2e identique §7est une calamité (perte de la poche).");
        player.sendMessage(" §8» §eChoix §7: §aColorant vert = Continuer §8| §cColorant rouge = Rentrer et sécuriser son coffre.");
        player.sendMessage("§8§m----------------------------------------");
    }
}