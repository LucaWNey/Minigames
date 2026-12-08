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

    private boolean advance = true;
    private int chestDiamonds = 0;
    private int pocketDiamonds = 0;

    public DPlayer(UUID playerUuid) {
        super(playerUuid);
    }

    public DPlayer(Player player) {
        super(player);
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
        this.advance = true;
        this.pocketDiamonds = 0;
    }

    public void resetForNewGame() {
        this.chestDiamonds = 0;
        this.resetForNewExpedition();
    }
}