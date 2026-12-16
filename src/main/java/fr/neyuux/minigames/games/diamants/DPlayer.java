package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.GamePlayer;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.bukkit.entity.Player;

import java.util.UUID;

@Getter
@Setter
@ToString(callSuper = true)
public class DPlayer extends GamePlayer {

    public enum Choice {
        UNDECIDED,
        CONTINUE,
        LEAVE
    }

    private Choice choice = Choice.UNDECIDED;
    private int chestDiamonds = 0;
    private int pocketDiamonds = 0;
    private boolean ready = false;
    private boolean tempSpectator = false;

    public DPlayer(UUID playerUuid) {
        super(playerUuid);
    }

    public DPlayer(Player player) {
        super(player);
    }

    public boolean isAdvance() {
        return this.choice != Choice.LEAVE;
    }

    public void addPocketDiamonds(int amount) {
        if (amount > 0) {
            this.pocketDiamonds += amount;
        }
    }

    public void bankDiamonds() {
        this.chestDiamonds += this.pocketDiamonds;
        this.pocketDiamonds = 0;
    }

    public void losePocketDiamonds() {
        this.pocketDiamonds = 0;
    }

    public void resetForNewExpedition() {
        this.choice = Choice.UNDECIDED;
        this.pocketDiamonds = 0;
        this.ready = false;
        this.tempSpectator = false;
    }

    public void resetForNewGame() {
        this.chestDiamonds = 0;
        this.resetForNewExpedition();
    }
}