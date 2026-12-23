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

    private int diamondsLostInPocket = 0;
    private int trapDeaths = 0;
    private int totalReturns = 0;
    private int soloReturns = 0;
    private int treasuresClaimed = 0;
    private int maxPocketBanked = 0;
    private int roundsSurvived = 0;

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

    public int losePocketDiamonds() {
        int lost = this.pocketDiamonds;
        if (lost > 0) {
            this.diamondsLostInPocket += lost;
        }
        this.pocketDiamonds = 0;
        return lost;
    }

    public void recordDiamondsLost(int amount) {
        if (amount > 0) {
            this.diamondsLostInPocket += amount;
        }
    }

    public void incrementTrapDeaths() {
        this.trapDeaths++;
    }

    public void recordReturn(int banked, boolean solo, int treasuresCount) {
        this.totalReturns++;
        if (solo) {
            this.soloReturns++;
        }
        if (treasuresCount > 0) {
            this.treasuresClaimed += treasuresCount;
        }
        if (banked > this.maxPocketBanked) {
            this.maxPocketBanked = banked;
        }
    }

    public void incrementRoundsSurvived() {
        this.roundsSurvived++;
    }

    public void resetForNewExpedition() {
        this.choice = Choice.UNDECIDED;
        this.pocketDiamonds = 0;
        this.ready = false;
        this.tempSpectator = false;
    }

    public void resetForNewGame() {
        this.chestDiamonds = 0;
        this.diamondsLostInPocket = 0;
        this.trapDeaths = 0;
        this.totalReturns = 0;
        this.soloReturns = 0;
        this.treasuresClaimed = 0;
        this.maxPocketBanked = 0;
        this.roundsSurvived = 0;
        this.resetForNewExpedition();
    }
}