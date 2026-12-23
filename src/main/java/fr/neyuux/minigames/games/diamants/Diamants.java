package fr.neyuux.minigames.games.diamants;

import fr.minuskube.inv.SmartInventory;
import fr.neyuux.minigames.*;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.diamants.cards.DangerCard;
import fr.neyuux.minigames.games.diamants.config.DiamantsConfiguration;
import fr.neyuux.minigames.games.diamants.gamecycle.DiamantsGame;
import fr.neyuux.minigames.games.diamants.gamecycle.Expedition;
import fr.neyuux.minigames.games.diamants.inventories.DiamantsConfigInv;
import fr.neyuux.minigames.games.diamants.simulation.DiamantsSimulationStorage;
import fr.neyuux.minigames.games.diamants.traps.DTrapManager;
import fr.neyuux.minigames.interfaces.Teams;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Getter
public class Diamants extends GameClass implements Teams {

    public static final DiamantsConfiguration CONFIG = new DiamantsConfiguration();

    private DiamantsGame currentGame;
    private final DTrapManager debugTrapManager =
            new DTrapManager();

    private DiamantsSimulationStorage diamantsSimulationStorage;

    @Override
    public Games getGameEnum() {
        return Games.DIAMANTS;
    }

    @Override
    public SmartInventory getMainConfigInv() {
        return DiamantsConfigInv.INVENTORY;
    }

    @Override
    public GamePlayer createPlayer(Player player) {
        return new DPlayer(player);
    }

    @Override
    public GameTeam createTeam(List<GamePlayer> players, GameTeamColor color) {
        return new DTeam(players, color);
    }

    @Override
    public Set<GameListener> getListeners() {
        return Collections.singleton(new DiamantsListener(this));
    }

    @Override
    public void onEnable() {
        Plugin plugin = Plugin.getInstance();
        this.diamantsSimulationStorage = new DiamantsSimulationStorage(
                plugin.getGameDataFolder(Games.DIAMANTS),
                plugin.getLogger()
        );
    }

    @Override
    public void onDisable() {
        debugTrapManager.cleanupCurrentTrap();
    }

    @Override
    public int getTeamsSize() {
        return 1;
    }

    @Override
    public boolean canStart() {
        return !gameManager.getPlayingPlayers().isEmpty() && !CONFIG.getDefaultDeck().isEmpty();
    }

    @Override
    public void start() {
        debugTrapManager.cleanupCurrentTrap();
        currentGame = new DiamantsGame(this);
        currentGame.start();
    }

    @Override
    public void stop() {
        debugTrapManager.cleanupCurrentTrap();
        if (currentGame != null) {
            currentGame.forceStop();
            currentGame = null;
        }
        for (GamePlayer gp : gameManager.getPlayers()) {
            if (gp instanceof DPlayer) {
                ((DPlayer) gp).resetForNewGame();
            }
        }
    }

    @Override
    public boolean canTakeDamage() {
        if (currentGame == null || currentGame.getCurrentExpedition() == null) return false;
        return currentGame.getCurrentExpedition().getPhase() == Expedition.ExpeditionPhase.FATAL_TRAP;
    }

    @Override
    public boolean canPvP() {
        if (currentGame == null || currentGame.getCurrentExpedition() == null) return false;
        return currentGame.getCurrentExpedition().getPhase() == Expedition.ExpeditionPhase.FATAL_TRAP;
    }

    @Override
    public List<String> getScoreboardLines(GamePlayer gamePlayer) {
        if (currentGame == null || !(gamePlayer instanceof DPlayer)) {
            return super.getScoreboardLines(gamePlayer);
        }

        DPlayer dPlayer = (DPlayer) gamePlayer;
        boolean isGameSpec = dPlayer.isSpectator() || !currentGame.hasParticipant(dPlayer);

        if (gameManager.getCurrentState() == GameState.FINISHED) {
            List<String> lines = new ArrayList<>();
            lines.add("");

            if (!currentGame.isPodiumRevealed()) {
                lines.add("§6§lFin de la Partie");
                lines.add("");
                lines.add("§7Révélation du podium...");
                lines.add("");
                if (isGameSpec) {
                    lines.add("§fStatut : §7Spectateur");
                } else {
                    lines.add("§fTon coffre : §a" + dPlayer.getChestDiamonds() + " ◆");
                }
                lines.add("");
                return lines;
            }

            lines.add("§6§lClassement Final");
            lines.add("");

            List<List<DPlayer>> ranking = currentGame.getFinalRanking();
            String[] colors = {"§6#1 ", "§7#2 ", "§c#3 ", "§8#4 ", "§8#5 "};
            int shown = 0;

            for (int i = 0; i < ranking.size() && shown < 5; i++) {
                String prefix = (i < colors.length) ? colors[i] : "§8#" + (i + 1) + " ";
                for (DPlayer dp : ranking.get(i)) {
                    if (shown >= 5) break;
                    String teamCol = dp.getTeamColor() != null ? dp.getTeamColor() : "§f";
                    lines.add(prefix + teamCol + dp.getName() + " §8: §b" + dp.getChestDiamonds() + "◆");
                    shown++;
                }
            }

            if (!isGameSpec) {
                int myRank = currentGame.getFinalRank(dPlayer);
                if (myRank != -1) {
                    lines.add("");
                    lines.add("§fTon rang : §e#" + myRank + " §7(§b" + dPlayer.getChestDiamonds() + "◆§7)");
                }
            }
            lines.add("");
            return lines;
        }

        Expedition exp = currentGame.getCurrentExpedition();
        List<String> lines = new ArrayList<>();

        // Bloc Général
        lines.add("");
        lines.add("§fExpédition : §e" + currentGame.getCurrentExpeditionNumber() + "§7/§e" + CONFIG.getExpeditionsCount());
        if (isGameSpec) {
            lines.add("§fStatut : §7Spectateur");
        } else {
            lines.add("§fCoffre : §a" + dPlayer.getChestDiamonds() + " ◆");
        }

        // Bloc Expédition actuelle
        if (exp != null) {
            lines.add("");
            lines.add("§fManche : §6#" + exp.getCurrentRound());
            if (isGameSpec) {
                lines.add("§fEn lice : §e" + exp.getPlayers().size() + "§7/§e" + currentGame.getPlayers().size());
            } else {
                int displayPocket = dPlayer.getPocketDiamonds()
                        + (exp.getPlayers().contains(dPlayer) ? exp.getChestManager().getPendingDiamonds(dPlayer.getPlayerUuid()) : 0);
                lines.add("§fPoche : §b" + displayPocket + " ◆");
            }
            lines.add("§fRetour : §b" + exp.getDiamondsOnPath() + " ◆"
                    + (exp.getTreasuresOnPath().isEmpty() ? "" : " §6+" + exp.getTreasuresOnPath().size() + "T"));

            // Bloc Dangers (1 par ligne)
            lines.add("");
            if (exp.getDangersThisExpedition().isEmpty()) {
                lines.add("§fDangers : §aAucun");
            } else {
                lines.add("§fDangers (§c" + exp.getDangersThisExpedition().size() + "§f) :");
                for (DangerCard danger : exp.getDangersThisExpedition()) {
                    lines.add(" §8• §c" + danger.getCardType().getDisplayName());
                }
            }
        }

        lines.add("");
        return lines;
    }

    @Override
    public void processSpectator(GamePlayer gamePlayer) {
        if (currentGame != null && gamePlayer instanceof DPlayer) {
            currentGame.removeParticipant((DPlayer) gamePlayer);
            Player p = gamePlayer.getPlayer();
            if (p != null) {
                Expedition exp = currentGame.getCurrentExpedition();
                Location target = (gameManager.getCurrentState() == GameState.FINISHED)
                        ? currentGame.getRoomManager().getPodiumSpawn()
                        : (exp != null ? exp.getSpectatorJoinLocation() : null);
                if (target != null) {
                    p.teleport(target);
                }
                if (exp != null) {
                    exp.syncSpectatorVisibility(p);
                } else {
                    NMSUtils.refreshViewerAfterTeleport(p);
                }
                currentGame.getTrapManager().showActiveTrapTo(p);
            }
        }
    }

    @Override
    public void onPlayerReconnect(GamePlayer gamePlayer) {
        if (currentGame == null || !(gamePlayer instanceof DPlayer) || !currentGame.hasParticipant(gamePlayer)) {
            gamePlayer.setSpectator(true);
            gameManager.processSpectator(gamePlayer);
            return;
        }

        currentGame.handleParticipantReconnect((DPlayer) gamePlayer);
    }
}