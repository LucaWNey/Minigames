package fr.neyuux.minigames.games.diamants.commands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.games.MiniGameCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class DiamantsCommand extends MiniGameCommand {

    public DiamantsCommand(@NonNull Plugin plugin) {
        super(plugin, "diamants", "d");
    }

    @Override
    protected void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        this.sendUse(player, label);
    }
}