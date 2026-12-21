package fr.neyuux.minigames.commands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.subcommands.*;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class MGMainCommand extends MGCommand {

    public MGMainCommand(@NonNull Plugin plugin) {
        super(plugin, "mg", OPEN_USE, "minigames");

        // Sous-commandes OP
        this.addSubCommand(new LaunchSubCommand(plugin));
        this.addSubCommand(new StartSubCommand(plugin));
        this.addSubCommand(new StopSubCommand(plugin));
        this.addSubCommand(new CloseSubCommand(plugin));
        this.addSubCommand(new ConfigSubCommand(plugin));
        this.addSubCommand(new OpSubCommand(plugin));
        this.addSubCommand(new SpecSubCommand(plugin));
        this.addSubCommand(new TeamSubCommand(plugin));
        this.addSubCommand(new TestEloSubCommand(plugin));

        // Sous-commandes Joueurs
        this.addSubCommand(new SpawnSubCommand(plugin));
        this.addSubCommand(new InfoSubCommand(plugin));
        this.addSubCommand(new TeamsSubCommand(plugin));
        this.addSubCommand(new EloSubCommand(plugin));
        this.addSubCommand(new TopSubCommand(plugin));
        this.addSubCommand(new HistorySubCommand(plugin));
    }

    @Override
    protected void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        this.sendUse(player, label);
    }
}