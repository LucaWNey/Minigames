package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.config.DiamantsConfiguration;
import lombok.NonNull;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.stream.Collectors;

public class DDeckSubCommand extends DiamantsSubCommand {

    public DDeckSubCommand(@NonNull Plugin plugin) {
        super(plugin, "deck", "Affiche la composition du deck configuré", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        DiamantsConfiguration cfg = Diamants.CONFIG;
        long diamondCards = cfg.getDefaultDeck().stream().filter(c -> c instanceof DiamondsCard).count();
        long treasureCards = cfg.countTreasures();
        long dangerCards = cfg.getDefaultDeck().stream().filter(c -> c instanceof DangerCard).count();

        String dangerDetail = Arrays.stream(DangerCard.DangerCardType.values())
                .map(t -> "§c" + t.name() + " §7(x" + cfg.countDangers(t) + ")")
                .collect(Collectors.joining("§8, "));

        player.sendMessage("§8§m----------------------------------------");
        player.sendMessage(Plugin.getPrefix() + "§a§lComposition du Deck §7(" + cfg.getDefaultDeck().size() + " cartes)");
        player.sendMessage(" §8» §bDiamants §7: §f" + diamondCards);
        player.sendMessage(" §8» §6Trésors §7: §f" + treasureCards);
        player.sendMessage(" §8» §cDangers §7: §f" + dangerCards + " §8[" + dangerDetail + "§8]");
        player.sendMessage("§8§m----------------------------------------");
    }
}