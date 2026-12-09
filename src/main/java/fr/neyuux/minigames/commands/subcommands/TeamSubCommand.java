package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.interfaces.Teams;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;
import fr.neyuux.minigames.teams.TeamManager;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class TeamSubCommand extends MGSubCommand {

    public TeamSubCommand(@NonNull Plugin plugin) {
        super(plugin, "team", "Gère les équipes (create/remove/add/leave)", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (!(plugin.getGameManager().getGameClass() instanceof Teams)) {
            player.sendMessage(Plugin.getPrefix() + "§cCe mode de jeu n'utilise pas d'équipes.");
            return;
        }

        if (args.length < 2) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " team <create|remove|add|leave> ...");
            return;
        }

        TeamManager teamManager = plugin.getGameManager().getTeamManager();
        String action = args[1].toLowerCase();

        switch (action) {
            case "create":
                if (args.length >= 3) {
                    try {
                        GameTeamColor color = GameTeamColor.valueOf(args[2].toUpperCase());
                        if (findTeam(teamManager, color.name()).isPresent()) {
                            player.sendMessage(Plugin.getPrefix() + "§cUne équipe de cette couleur existe déjà.");
                            return;
                        }
                        teamManager.createTeam(color);
                        player.sendMessage(Plugin.getPrefix() + "§aÉquipe " + color.getColor() + color.getDisplayName() + " §acréée.");
                    } catch (IllegalArgumentException e) {
                        player.sendMessage(Plugin.getPrefix() + "§cCouleur invalide.");
                    }
                } else {
                    teamManager.createTeam();
                    player.sendMessage(Plugin.getPrefix() + "§aNouvelle équipe créée.");
                }
                break;

            case "remove":
                if (args.length < 3) {
                    player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " team remove <couleur>");
                    return;
                }
                Optional<GameTeam> teamToRemove = findTeam(teamManager, args[2]);
                if (!teamToRemove.isPresent()) {
                    player.sendMessage(Plugin.getPrefix() + "§cÉquipe introuvable.");
                    return;
                }
                teamToRemove.get().leaveAll();
                teamManager.removeTeam(teamToRemove.get());
                player.sendMessage(Plugin.getPrefix() + "§cÉquipe supprimée.");
                break;

            case "add":
                if (args.length < 4) {
                    player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " team add <joueur> <couleur>");
                    return;
                }
                Player targetAdd = Bukkit.getPlayer(args[2]);
                if (targetAdd == null) {
                    player.sendMessage(Plugin.getPrefix() + "§cJoueur introuvable.");
                    return;
                }
                Optional<GamePlayer> gpAdd = plugin.getGameManager().getPlayer(targetAdd);
                Optional<GameTeam> teamAdd = findTeam(teamManager, args[3]);
                if (!gpAdd.isPresent() || !teamAdd.isPresent()) {
                    player.sendMessage(Plugin.getPrefix() + "§cJoueur ou équipe introuvable.");
                    return;
                }
                if (gpAdd.get().getTeam() != null) gpAdd.get().getTeam().leave(gpAdd.get());
                teamAdd.get().join(gpAdd.get());
                break;

            case "leave":
                if (args.length < 3) {
                    player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " team leave <joueur>");
                    return;
                }
                Player targetLeave = Bukkit.getPlayer(args[2]);
                if (targetLeave == null) {
                    player.sendMessage(Plugin.getPrefix() + "§cJoueur introuvable.");
                    return;
                }
                Optional<GamePlayer> gpLeave = plugin.getGameManager().getPlayer(targetLeave);
                if (!gpLeave.isPresent() || gpLeave.get().getTeam() == null) {
                    player.sendMessage(Plugin.getPrefix() + "§cCe joueur n'est dans aucune équipe.");
                    return;
                }
                gpLeave.get().getTeam().leave(gpLeave.get());
                gpLeave.get().setTeam(null);
                break;

            default:
                player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " team <create|remove|add|leave> ...");
                break;
        }
    }

    private Optional<GameTeam> findTeam(TeamManager manager, String colorName) {
        return manager.getTeams().stream()
                .filter(t -> t.getTeamColor().name().equalsIgnoreCase(colorName))
                .findFirst();
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return Arrays.asList("create", "remove", "add", "leave").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 3) {
            if (args[1].equalsIgnoreCase("create")) {
                return Arrays.stream(GameTeamColor.values())
                        .map(Enum::name)
                        .filter(s -> s.toLowerCase().startsWith(args[2].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (args[1].equalsIgnoreCase("remove")) {
                return plugin.getGameManager().getTeamManager().getTeams().stream()
                        .map(t -> t.getTeamColor().name())
                        .filter(s -> s.toLowerCase().startsWith(args[2].toLowerCase()))
                        .collect(Collectors.toList());
            }
            return this.tabCompleteSearchPlayer(args, 2);
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("add")) {
            return plugin.getGameManager().getTeamManager().getTeams().stream()
                    .map(t -> t.getTeamColor().name())
                    .filter(s -> s.toLowerCase().startsWith(args[3].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return null;
    }
}