package fr.neyuux.minigames.commands.builder;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import lombok.Getter;
import lombok.NonNull;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public abstract class MGSubCommand {

    protected final Plugin plugin;

    @Getter
    protected final String name;

    @Getter
    protected final String description;

    @Getter
    @Setter
    protected Predicate<Player> permissionTest;

    @Getter
    protected final String[] aliases;

    protected MGSubCommand(@NonNull Plugin plugin, @NonNull String name, @NonNull String description) {
        this(plugin, name, description, MGCommand.OPEN_USE);
    }

    protected MGSubCommand(@NonNull Plugin plugin, @NonNull String name, @NonNull String description,
                           @NonNull Predicate<Player> permissionTest, @NonNull String... aliases) {
        this.plugin = plugin;
        this.name = name;
        this.description = description;
        this.permissionTest = permissionTest;
        this.aliases = aliases;
    }

    public boolean matches(String input) {
        if (this.name.equalsIgnoreCase(input)) return true;
        for (String alias : this.aliases) {
            if (alias.equalsIgnoreCase(input)) return true;
        }
        return false;
    }

    public abstract void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args);

    @Nullable
    public List<String> tabComplete(Player player, String label, String[] args) {
        return null;
    }

    /**
     * Permet de récupérer le tabComplete pour les sous-commandes nécessitant un paramètre joueur.
     *
     * @param args        Arguments de la commande
     * @param indexSearch Position du pseudo dans les arguments (ex: /mg op add Neyuux_ -> indexSearch = 2)
     * @return La liste des joueurs correspondants
     */
    protected List<String> tabCompleteSearchPlayer(String[] args, int indexSearch) {
        String prefix = (args.length > indexSearch) ? args[indexSearch].toLowerCase() : "";
        if (plugin.getGameManager().getGameClass() == null) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(playerName -> playerName.toLowerCase().startsWith(prefix))
                    .collect(Collectors.toList());
        }
        return plugin.getGameManager().getPlayingPlayers().stream()
                .map(GamePlayer::getName)
                .filter(playerName -> playerName.toLowerCase().startsWith(prefix))
                .collect(Collectors.toList());
    }
}