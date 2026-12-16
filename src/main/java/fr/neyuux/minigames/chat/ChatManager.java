package fr.neyuux.minigames.chat;

import fr.neyuux.minigames.GameClass;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.interfaces.Teams;
import fr.neyuux.minigames.teams.GameTeam;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.*;

@Getter
public class ChatManager {

    private final Plugin plugin;
    private final Chat globalChat;
    private final Chat specChat;
    private final Map<GameTeam, Chat> teamChats = new HashMap<>();
    private final List<Chat> customChats = new ArrayList<>();

    public ChatManager(Plugin plugin) {
        this.plugin = plugin;

        this.globalChat = new Chat("global", "!", gp -> {
            String color = (gp != null && gp.getTeamColor() != null) ? gp.getTeamColor() : "§7";
            return color + "%name% §8» §f%message%";
        });

        this.specChat = new Chat("spec", null, gp -> "§8[§7Spec§8] §7%name% §8» §7%message%");
    }

    public void registerCustomChat(Chat chat) {
        this.customChats.add(chat);
    }

    public void unregisterCustomChat(Chat chat) {
        this.customChats.remove(chat);
    }

    public Chat getOrCreateTeamChat(GameTeam team) {
        return this.teamChats.computeIfAbsent(team, t -> new Chat(
                "team_" + t.getTeamColor().name().toLowerCase(),
                null,
                gp -> "§8[" + t.getTeamColor().getColor() + "Équipe§8] " + t.getTeamColor().getColor() + "%name% §8» §f%message%"
        ));
    }

    public void clearTeamChats() {
        this.teamChats.values().forEach(Chat::clear);
        this.teamChats.clear();
    }

    /**
     * Synchronise les droits d'écriture et d'observation d'un joueur selon son état actuel.
     */
    public void syncPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        GameManager gm = plugin.getGameManager();
        Optional<GamePlayer> optGp = gm.getPlayer(player);

        boolean isPlaying = gm.getGameClass() != null && gm.getCurrentState() == GameState.PLAYING;
        boolean isSpec = isPlaying && (player.getGameMode() == GameMode.SPECTATOR
                || optGp.map(GamePlayer::isSpectator).orElse(false));

        // Nettoyage des chats d'équipe
        this.teamChats.values().forEach(chat -> chat.removeMember(uuid));

        if (isSpec) {
            // Spectateur : lit le global, mais n'écrit plus que dans le chat spec
            this.globalChat.addObserver(uuid);
            this.globalChat.removeWriter(uuid);
            this.specChat.addMember(uuid);
            return;
        }

        // Joueur normal / Lobby
        this.specChat.removeMember(uuid);
        this.globalChat.addMember(uuid);

        if (hasTeamChat() && optGp.isPresent() && optGp.get().getTeam() != null) {
            getOrCreateTeamChat(optGp.get().getTeam()).addMember(uuid);
        }
    }

    public void removePlayer(Player player) {
        UUID uuid = player.getUniqueId();
        this.globalChat.removeMember(uuid);
        this.specChat.removeMember(uuid);
        this.teamChats.values().forEach(chat -> chat.removeMember(uuid));
        this.customChats.forEach(chat -> chat.removeMember(uuid));
    }

    public boolean hasTeamChat() {
        GameManager gm = plugin.getGameManager();
        GameClass gc = gm.getGameClass();
        return gc instanceof Teams
                && gc.getTeamsSize() > 1
                && !gm.getTeamManager().getTeams().isEmpty();
    }

    public void handleChat(Player sender, String rawMessage) {
        syncPlayer(sender);

        UUID uuid = sender.getUniqueId();
        GamePlayer gp = plugin.getGameManager().getPlayer(sender).orElse(null);

        // 1. Si spectateur : tout part dans le chat spec
        if (this.specChat.canWrite(uuid)) {
            this.specChat.send(sender, gp, rawMessage);
            return;
        }

        // 2. Chats custom avec préfixe
        for (Chat custom : this.customChats) {
            if (custom.hasPrefix() && rawMessage.startsWith(custom.getPrefix()) && custom.canWrite(uuid)) {
                custom.send(sender, gp, rawMessage.substring(custom.getPrefix().length()));
                return;
            }
        }

        // 3. Mode avec équipes : "!" -> global, sinon -> chat d'équipe
        if (hasTeamChat() && gp != null && gp.getTeam() != null) {
            if (this.globalChat.hasPrefix() && rawMessage.startsWith(this.globalChat.getPrefix())) {
                if (this.globalChat.canWrite(uuid)) {
                    this.globalChat.send(sender, gp, rawMessage.substring(this.globalChat.getPrefix().length()));
                }
                return;
            }

            Chat teamChat = getOrCreateTeamChat(gp.getTeam());
            if (teamChat.canWrite(uuid)) {
                teamChat.send(sender, gp, rawMessage);
            }
            return;
        }

        // 4. Mode sans équipes : tout part dans le chat global (sans préfixe requis)
        if (this.globalChat.canWrite(uuid)) {
            this.globalChat.send(sender, gp, rawMessage);
        }
    }
}