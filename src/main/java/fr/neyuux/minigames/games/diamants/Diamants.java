package fr.neyuux.minigames.games.diamants;

import fr.minuskube.inv.SmartInventory;
import fr.neyuux.minigames.GameClass;
import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.diamants.inventories.DiamantsConfigInv;
import fr.neyuux.minigames.interfaces.Teams;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;
import lombok.Getter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
public class Diamants extends GameClass implements Teams {

    public static final DiamantsConfiguration CONFIG = new DiamantsConfiguration();

    private DiamantsGame currentGame;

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
    }

    @Override
    public void onDisable() {
    }

    @Override
    public int getTeamsSize() {
        return 1;
    }

    @Override
    public boolean canStart() {
        return !gameManager.getPlayingPlayers().isEmpty();
    }

    @Override
    public void start() {
        currentGame = new DiamantsGame(this);
        currentGame.start();
    }

    @Override
    public void stop() {
        if (currentGame != null) {
            currentGame.forceStop();
            currentGame = null;
        }
    }

    @Override
    public boolean canTakeDamage() {
        if (currentGame == null || currentGame.getCurrentExpedition() == null) return false;
        Expedition exp = currentGame.getCurrentExpedition();
        return exp.getPhase() == Expedition.ExpeditionPhase.FATAL_TRAP
                && exp.getCurrentRoom() != null
                && exp.getCurrentRoom().isFatal();
    }

    @Override
    public List<String> getScoreboardLines(GamePlayer gamePlayer) {
        if (currentGame == null || !(gamePlayer instanceof DPlayer)) {
            return super.getScoreboardLines(gamePlayer);
        }

        if (gameManager.getCurrentState() == GameState.FINISHED) {
            DPlayer dPlayer = (DPlayer) gamePlayer;
            List<String> lines = new ArrayList<>();
            lines.add("");
            lines.add("§6§lClassement Final");
            lines.add("");

            List<List<DPlayer>> ranking = currentGame.getFinalRanking();
            String[] colors = {"§6#1 ", "§7#2 ", "§c#3 ", "§8#4 ", "§8#5 "};
            int shown = 0;

            for (int i = 0; i < ranking.size() && shown < 5; i++) {
                String prefix = (i < colors.length) ? colors[i] : "§8#" + (i + 1) + " ";
                for (DPlayer dp : ranking.get(i)) {
                    if (shown >= 5) break;
                    lines.add(prefix + dp.getTeamColor() + dp.getName() + " §8: §b" + dp.getChestDiamonds() + "◆");
                    shown++;
                }
            }

            int myRank = currentGame.getFinalRank(dPlayer);
            if (myRank != -1) {
                lines.add("");
                lines.add("§fTon rang : §e#" + myRank + " §7(§b" + dPlayer.getChestDiamonds() + "◆§7)");
            }
            lines.add("");
            return lines;
        }

        DPlayer dPlayer = (DPlayer) gamePlayer;
        Expedition exp = currentGame.getCurrentExpedition();
        List<String> lines = new ArrayList<>();

        lines.add("");
        lines.add("§fExpédition : §e" + currentGame.getCurrentExpeditionNumber() + "§7/§e" + CONFIG.getExpeditionsCount());
        if (exp != null) {
            lines.add("§fManche : §6#" + exp.getCurrentRound());
        }
        lines.add("");
        lines.add("§fCoffre : §a" + dPlayer.getChestDiamonds() + " ◆");
        lines.add("§fPoche : §b" + dPlayer.getPocketDiamonds() + " ◆");

        if (exp != null) {
            lines.add("§fChemin : §b" + exp.getDiamondsOnPath() + " ◆"
                    + (exp.getTreasuresOnPath().isEmpty() ? "" : " §6+" + exp.getTreasuresOnPath().size() + "T"));
            lines.add("");

            if (exp.getDangersThisExpedition().isEmpty()) {
                lines.add("§fDangers : §aAucun");
            } else {
                String dangers = exp.getDangersThisExpedition().stream()
                        .map(d -> d.getType().name().substring(0, Math.min(3, d.getType().name().length())))
                        .collect(Collectors.joining("§7, §c"));
                lines.add("§fDangers (§c" + exp.getDangersThisExpedition().size() + "§f) : §c" + dangers);
            }
        }

        lines.add("");
        return lines;
    }

    @Override
    public void processSpectator(GamePlayer gamePlayer) {
        if (currentGame != null && currentGame.getCurrentExpedition() != null && gamePlayer instanceof DPlayer) {
            currentGame.getCurrentExpedition().removePlayer((DPlayer) gamePlayer);
        }
    }
}