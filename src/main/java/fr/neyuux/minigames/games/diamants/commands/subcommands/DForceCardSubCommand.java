package fr.neyuux.minigames.games.diamants.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.games.diamants.cards.Card;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.cards.DiamondsCard;
import fr.neyuux.minigames.games.diamants.cards.TreasureCard;
import fr.neyuux.minigames.games.diamants.commands.builder.DiamantsSubCommand;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import lombok.NonNull;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class DForceCardSubCommand extends DiamantsSubCommand {

    public DForceCardSubCommand(@NonNull Plugin plugin) {
        super(plugin, "forcecard", "Place une carte précise au sommet du deck", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        DiamantsGame game = requireRunningGame(player);
        if (game == null) return;

        if (args.length < 2) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " forcecard <DIAMONDS|TREASURE|DANGER> [valeur|type]");
            return;
        }

        Card.CardType cardType;
        try {
            cardType = Card.CardType.valueOf(args[1].toUpperCase());
        } catch (IllegalArgumentException e) {
            player.sendMessage(Plugin.getPrefix() + "§cType invalide (DIAMONDS, TREASURE, DANGER).");
            return;
        }

        switch (cardType) {
            case TREASURE:
                game.getDeck().pushTop(new TreasureCard());
                player.sendMessage(Plugin.getPrefix() + "§6Carte Trésor §aplacée au sommet du deck.");
                break;

            case DIAMONDS:
                int value = 5;
                if (args.length >= 3) {
                    try {
                        value = Integer.parseInt(args[2]);
                        if (value <= 0) throw new NumberFormatException();
                    } catch (NumberFormatException e) {
                        player.sendMessage(Plugin.getPrefix() + "§cValeur de diamants invalide.");
                        return;
                    }
                }
                game.getDeck().pushTop(new DiamondsCard(value));
                player.sendMessage(Plugin.getPrefix() + "§bCarte Diamants (" + value + ") §aplacée au sommet du deck.");
                break;

            case DANGER:
                if (args.length < 3) {
                    player.sendMessage(Plugin.getPrefix() + "§cPrécisez un type de danger.");
                    return;
                }
                try {
                    DangerCard.DangerCardType dangerType = DangerCard.DangerCardType.valueOf(args[2].toUpperCase());
                    game.getDeck().pushTop(new DangerCard(dangerType));
                    player.sendMessage(Plugin.getPrefix() + "§cCarte Danger (" + dangerType.name() + ") §aplacée au sommet du deck.");
                } catch (IllegalArgumentException e) {
                    player.sendMessage(Plugin.getPrefix() + "§cType de danger invalide.");
                }
                break;
        }
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return Arrays.stream(Card.CardType.values())
                    .map(Enum::name)
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 3) {
            if (args[1].equalsIgnoreCase("DANGER")) {
                return Arrays.stream(DangerCard.DangerCardType.values())
                        .map(Enum::name)
                        .filter(s -> s.toLowerCase().startsWith(args[2].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (args[1].equalsIgnoreCase("DIAMONDS")) {
                return Arrays.asList("1", "5", "11", "15", "17").stream()
                        .filter(s -> s.startsWith(args[2]))
                        .collect(Collectors.toList());
            }
        }
        return null;
    }
}