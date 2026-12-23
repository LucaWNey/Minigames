package fr.neyuux.minigames.games.diamants.commands.builder;

import fr.neyuux.minigames.GameClass;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.games.diamants.Diamants;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import lombok.NonNull;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.function.Predicate;

public abstract class DiamantsSubCommand extends MGSubCommand {

    protected DiamantsSubCommand(@NonNull Plugin plugin, @NonNull String name, @NonNull String description, @NonNull Predicate<Player> permissionTest) {
        super(plugin, name, description, permissionTest);
    }

    @Nullable
    protected Diamants getDiamants() {
        GameClass gc = plugin.getGameManager().getGameClass();
        return (gc instanceof Diamants) ? (Diamants) gc : null;
    }

    @Nullable
    protected DiamantsGame requireRunningGame(Player player) {
        Diamants diamants = getDiamants();
        if (diamants == null || diamants.getCurrentGame() == null) {
            player.sendMessage(Plugin.getPrefix() + "§cAucune partie de Diamants n'est en cours.");
            return null;
        }
        return diamants.getCurrentGame();
    }
}