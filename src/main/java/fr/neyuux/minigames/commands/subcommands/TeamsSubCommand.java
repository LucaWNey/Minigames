package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.teams.GameTeam;
import lombok.NonNull;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

public class TeamsSubCommand extends MGSubCommand {

    public TeamsSubCommand(@NonNull Plugin plugin) {
        super(plugin, "teams", "Affiche la liste des équipes et leurs membres", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        List<GameTeam> teams = plugin.getGameManager().getTeamManager().getTeams();
        if (teams.isEmpty()) {
            player.sendMessage(Plugin.getPrefix() + "§cAucune équipe n'est créée.");
            return;
        }

        player.sendMessage(Plugin.getPrefix() + "§fListe des équipes :");
        for (GameTeam team : teams) {
            String members = team.getPlayers().stream()
                    .map(GamePlayer::getName)
                    .collect(Collectors.joining("§7, §f"));
            player.sendMessage(" §8» " + team.getTeamColor().getColor() + team.getTeamColor().getDisplayName()
                    + " §8: §f" + (members.isEmpty() ? "§7Vide" : members));
        }
    }
}