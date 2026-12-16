package fr.neyuux.minigames.games.diamants.commands.builder;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.games.MiniGameCommand;
import fr.neyuux.minigames.games.diamants.commands.subcommands.*;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class DiamantsCommand extends MiniGameCommand {

    public DiamantsCommand(@NonNull Plugin plugin) {
        super(plugin, "diamants", "d");

        // Joueurs
        this.addSubCommand(new DRulesSubCommand(plugin));
        this.addSubCommand(new DDeckSubCommand(plugin));

        // OP / Debug
        this.addSubCommand(new DSkipSubCommand(plugin));
        this.addSubCommand(new DForceCardSubCommand(plugin));
        this.addSubCommand(new DTestTrapSubCommand(plugin));
        this.addSubCommand(new DTpSubCommand(plugin));
        this.addSubCommand(new DEndSubCommand(plugin));
        this.addSubCommand(new DGiveDiamondsSubCommand(plugin));
        this.addSubCommand(new DSimDeckSubCommand(plugin));
    }

    @Override
    protected void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        this.sendUse(player, label);
    }
}