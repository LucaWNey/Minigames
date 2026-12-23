package fr.neyuux.minigames.games.pvpkits.commands.builder;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.games.MiniGameCommand;
import fr.neyuux.minigames.games.pvpkits.commands.subcommands.PKResetCSSubCommand;
import fr.neyuux.minigames.games.pvpkits.commands.subcommands.PKSetKitSubCommand;
import fr.neyuux.minigames.games.pvpkits.commands.subcommands.PKTpSubCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class PvPKitsCommand extends MiniGameCommand {

    public PvPKitsCommand(@NonNull Plugin plugin) {
        super(plugin, "pvpkits", "pk");

        this.addSubCommand(new PKSetKitSubCommand(plugin));
        this.addSubCommand(new PKResetCSSubCommand(plugin));
        this.addSubCommand(new PKTpSubCommand(plugin));
    }

    @Override
    protected void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        this.sendUse(player, label);
    }
}
