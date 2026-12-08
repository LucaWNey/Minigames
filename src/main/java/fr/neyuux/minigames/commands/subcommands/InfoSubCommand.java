package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class InfoSubCommand extends MGSubCommand {

    public InfoSubCommand(@NonNull Plugin plugin) {
        super(plugin, "info", "Affiche les informations de la partie en cours", MGCommand.OPEN_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        GameManager gm = plugin.getGameManager();
        player.sendMessage("§8§m-----------------------------");
        player.sendMessage(Plugin.getPrefix() + "§fJeu actuel : " + gm.getCurrentGame().getPrefix());
        player.sendMessage(Plugin.getPrefix() + "§fÉtat : §e" + gm.getCurrentState().name());
        player.sendMessage(Plugin.getPrefix() + "§fJoueurs : §a" + gm.getPlayingPlayers().size() + " §7(§f" + gm.getSpectators().size() + " spectateurs§7)");
        player.sendMessage("§8§m-----------------------------");
    }
}