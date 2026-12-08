package fr.neyuux.minigames.commands.subcommands;

import fr.neyuux.minigames.GameClass;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.commands.builder.MGCommand;
import fr.neyuux.minigames.commands.builder.MGSubCommand;
import lombok.NonNull;
import org.bukkit.entity.Player;

public class ConfigSubCommand extends MGSubCommand {

    public ConfigSubCommand(@NonNull Plugin plugin) {
        super(plugin, "config", "Ouvre le menu de configuration du jeu", MGCommand.OP_USE);
    }

    @Override
    public void executeCommand(@NonNull Player player, @NonNull String label, @NonNull String[] args) {
        GameClass gameClass = plugin.getGameManager().getGameClass();
        if (gameClass == null || gameClass.getMainConfigInv() == null) {
            player.sendMessage(Plugin.getPrefix() + "§cAucun menu de configuration disponible.");
            return;
        }

        gameClass.getMainConfigInv().open(player);
    }
}