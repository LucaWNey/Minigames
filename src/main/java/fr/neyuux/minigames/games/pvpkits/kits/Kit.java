package fr.neyuux.minigames.games.pvpkits.kits;

import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.PlayerInventory;

/**
 * Classe abstraite instanciée par joueur au début d'une manche de PvPKits.
 * Encapsule l'équipement, les passifs, la Capacité Spéciale (CS) et le nettoyage.
 */
public abstract class Kit {

    protected final PvPKitsGame game;
    protected final PKPlayer owner;

    protected Kit(PvPKitsGame game, PKPlayer owner) {
        this.game = game;
        this.owner = owner;
    }

    public abstract KitType getType();

    public CSState getInitialCSState() {
        return getType().isHasCSChoice() ? CSState.WAITING : CSState.READY;
    }

    /**
     * Équipe le joueur au démarrage (ou à la réanimation).
     */
    public abstract void equip(Player player);

    /**
     * Applique uniquement les effets passifs permanents (sans redonner l'inventaire).
     */
    public void applyPassives(Player player) {
    }

    /**
     * Exécuté au début du combat (fin des 5s de préparation).
     */
    public void onPreparationComplete(Player player) {
    }

    /**
     * Appelé chaque seconde tant que le joueur est vivant et en jeu.
     */
    public void onSecondTick(Player player) {
    }

    /**
     * Appelé lors du clic droit sur l'item de Capacité Spéciale ({@code DEAD_BUSH})
     * quand l'état est {@link CSState#WAITING}.
     */
    public void openCSChoiceMenu(Player player) {
    }

    /**
     * Déclenche la Capacité Spéciale lorsque l'état est {@link CSState#READY}.
     *
     * @return {@code true} si la capacité a consommé son activation (ou a bien été déclenchée).
     */
    public abstract boolean activateCS(Player player);

    public boolean shouldConsumeCSOnActivate() {
        return true;
    }

    public String getActiveAbilityName() {
        return getType().getSpecialAbilityName() != null
                ? getType().getSpecialAbilityName()
                : getType().getDisplayName();
    }

    public void onInteract(PlayerInteractEvent event) {
    }

    public void onConsume(PlayerItemConsumeEvent event) {
    }

    public void onDealDamage(EntityDamageByEntityEvent event, PKPlayer victim) {
    }

    public void onTakeDamage(EntityDamageEvent event) {
    }

    public void onBlockPlace(BlockPlaceEvent event) {
    }

    public void onBlockBreak(BlockBreakEvent event) {
    }

    /**
     * Libère les tâches, blocs temporaires et entités propres à ce kit.
     */
    public void cleanup() {
    }

    protected void clearAndResetArmor(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.setHelmet(null);
        inv.setChestplate(null);
        inv.setLeggings(null);
        inv.setBoots(null);
    }
}
