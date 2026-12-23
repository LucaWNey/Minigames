package fr.neyuux.minigames.games.pvpkits.commands.subcommands;

import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import fr.neyuux.minigames.games.pvpkits.PKTeamPreset;
import fr.neyuux.minigames.games.pvpkits.PvPKitsLocations;
import lombok.NonNull;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class PKTpSubCommand extends MGSubCommand {

    public PKTpSubCommand(@NonNull Plugin plugin) {
        super(plugin, "tp", "Téléporte vers un point clé de la map PvPKits", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        if (args.length < 2) {
            player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " tp <spawn|attente|ile <équipe>>");
            return;
        }

        String target = args[1].toLowerCase();
        switch (target) {
            case "spawn":
                player.teleport(PvPKitsLocations.getLobbySpawn());
                player.sendMessage(Plugin.getPrefix() + "§aTéléporté au spawn PvPKits.");
                break;
            case "attente":
                player.teleport(PvPKitsLocations.getWaitingRoom());
                player.sendMessage(Plugin.getPrefix() + "§aTéléporté en salle d'attente.");
                break;
            case "ile":
                if (args.length < 3) {
                    player.sendMessage(Plugin.getPrefix() + "§cPrécisez une équipe.");
                    return;
                }
                try {
                    PKTeamPreset preset = PKTeamPreset.valueOf(args[2].toUpperCase());
                    player.teleport(preset.getIslandSpawnLocation());
                    player.sendMessage(Plugin.getPrefix() + "§aTéléporté sur l'île " + preset.getPrimaryColor() + preset.getDisplayName() + "§a.");
                } catch (IllegalArgumentException e) {
                    player.sendMessage(Plugin.getPrefix() + "§cÉquipe invalide.");
                }
                break;
            default:
                player.sendMessage(Plugin.getPrefix() + "§cUsage : /" + label + " tp <spawn|attente|ile <équipe>>");
                break;
        }
    }

    @Nullable
    @Override
    public List<String> tabComplete(Player player, String label, String[] args) {
        if (args.length == 2) {
            return Arrays.asList("spawn", "attente", "ile").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("ile")) {
            return Arrays.stream(PKTeamPreset.values())
                    .map(Enum::name)
                    .filter(s -> s.toLowerCase().startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return null;
    }
}
