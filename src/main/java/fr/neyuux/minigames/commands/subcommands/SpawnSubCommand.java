package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.enums.GameState;
import lombok.NonNull;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public class SpawnSubCommand extends MGSubCommand {

    public SpawnSubCommand(@NonNull Plugin plugin) {
        super(plugin, "spawn", "Téléporte au spawn du lobby ou du jeu en attente", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        GameState state = plugin.getGameManager().getCurrentState();
        if (state != GameState.WAITING && state != GameState.STARTING) {
            player.sendMessage(Plugin.getPrefix() + "§cVous ne pouvez pas utiliser cette commande en cours de partie.");
            return;
        }

        Games current = plugin.getGameManager().getCurrentGame();
        player.teleport(new Location(plugin.getWorld(), current.getSpawnX(), current.getSpawnY(), current.getSpawnZ()));
        player.sendMessage(Plugin.getPrefix() + "§aTéléporté au spawn.");
    }
}