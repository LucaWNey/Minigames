package fr.neyuux.minigames.games.pvpkits;

import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.enums.CSState;
import fr.neyuux.minigames.games.pvpkits.enums.LobbyStep;
import fr.neyuux.minigames.games.pvpkits.items.SpecialAbilityItem;
import fr.neyuux.minigames.games.pvpkits.kits.Kit;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.utils.NMSUtils;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import javax.annotation.Nullable;
import java.util.UUID;

@Getter
@Setter
public class PKPlayer extends GamePlayer {

    private static final long LAST_HIT_TIMEOUT_MS = 10_000L;

    private LobbyStep lobbyStep = LobbyStep.SPAWN;
    @Nullable
    private KitType previewedKit;
    @Nullable
    private KitType selectedKit;

    @Nullable
    private Kit activeKit;
    private CSState csState = CSState.READY;
    private boolean aliveInGame = false;

    // Stats de manche
    private int kills = 0;
    private int deaths = 0;
    private double damageDealt = 0.0;
    private int csUses = 0;

    // Attribution fine des kills environnementaux / entités / Nuage Toxique
    @Nullable
    private UUID lastAttributedKillerUuid;
    @Nullable
    private String lastHitContext;
    private long lastHitTimestampMs = 0L;

    public PKPlayer(Player player) {
        super(player);
    }

    public PKPlayer(UUID playerUuid) {
        super(playerUuid);
    }

    @Nullable
    public PKTeam getPKTeam() {
        return (this.getTeam() instanceof PKTeam) ? (PKTeam) this.getTeam() : null;
    }

    public boolean isSameTeam(@Nullable PKPlayer other) {
        if (other == null) return false;
        PKTeam myTeam = this.getPKTeam();
        PKTeam otherTeam = other.getPKTeam();
        return myTeam != null && myTeam == otherTeam;
    }

    public boolean isKit(KitType kitType) {
        return this.selectedKit == kitType;
    }

    public void addKill() {
        this.kills++;
    }

    public void addDeath() {
        this.deaths++;
    }

    public void addDamageDealt(double amount) {
        if (amount > 0.0) {
            this.damageDealt += amount;
        }
    }

    public void addCsUse() {
        this.csUses++;
    }

    public void recordAttributedHit(@Nullable UUID killerUuid, @Nullable String context) {
        if (killerUuid == null || killerUuid.equals(this.getPlayerUuid())) return;
        this.recordDamager(killerUuid);
        this.lastAttributedKillerUuid = killerUuid;
        this.lastHitContext = context;
        this.lastHitTimestampMs = System.currentTimeMillis();
    }

    @Nullable
    public UUID getRecentAttributedKillerUuid() {
        if (this.lastAttributedKillerUuid == null) return null;
        if (System.currentTimeMillis() - this.lastHitTimestampMs > LAST_HIT_TIMEOUT_MS) {
            return null;
        }
        return this.lastAttributedKillerUuid;
    }

    @Nullable
    public String getRecentHitContext() {
        if (getRecentAttributedKillerUuid() == null) return null;
        return this.lastHitContext;
    }

    public void clearAttributedHit() {
        this.lastAttributedKillerUuid = null;
        this.lastHitContext = null;
        this.lastHitTimestampMs = 0L;
    }

    public void setCSState(CSState newState) {
        if (newState == null) return;
        this.csState = newState;

        Player player = this.getPlayer();
        if (player == null || !player.isOnline()) return;

        int slot = SpecialAbilityItem.findSlot(player.getInventory());
        if (slot != -1) {
            player.getInventory().setItem(slot, new SpecialAbilityItem(newState).build());
            player.updateInventory();
        }
    }

    public void giveSpecialAbilityItem(CSState initialState) {
        this.csState = initialState;
        Player player = this.getPlayer();
        if (player == null || !player.isOnline()) return;

        ItemStack item = new SpecialAbilityItem(initialState).build();
        int existing = SpecialAbilityItem.findSlot(player.getInventory());
        if (existing != -1) {
            player.getInventory().setItem(existing, item);
        } else {
            player.getInventory().addItem(item);
        }
        player.updateInventory();
    }

    public void resetForLobby() {
        if (this.activeKit != null) {
            this.activeKit.cleanup();
            this.activeKit = null;
        }
        this.lobbyStep = LobbyStep.SPAWN;
        this.previewedKit = null;
        this.selectedKit = null;
        this.csState = CSState.READY;
        this.aliveInGame = false;
        this.kills = 0;
        this.deaths = 0;
        this.damageDealt = 0.0;
        this.csUses = 0;
        this.clearAttributedHit();
        this.clearDamagers();

        Player player = this.getPlayer();
        if (player != null && player.isOnline()) {
            player.setMaxHealth(20.0);
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.setSaturation(20f);
            player.setLevel(0);
            player.setExp(0f);
            player.setFallDistance(0f);
            player.setFireTicks(0);
            ((CraftPlayer) player).getHandle().setAbsorptionHearts(0f);
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
            refreshDisplayName();
        }
    }

    public void refreshDisplayName() {
        Player player = this.getPlayer();
        if (player == null || !player.isOnline()) return;

        if (this.isSpectator()) {
            String specName = "§8[§7Spectateur§8] §7" + player.getName();
            player.setDisplayName(specName);
            NMSUtils.setTabListName(player, specName);
            return;
        }

        PKTeam pkTeam = this.getPKTeam();
        String teamColor = (pkTeam != null) ? pkTeam.getPreset().getPrimaryColor() : "§f";
        boolean hideKits = PvPKits.CONFIG.isHideKits();
        boolean hasVisibleKit = this.selectedKit != null && !hideKits;

        String name = hasVisibleKit
                ? "§8[§r" + this.selectedKit.getDisplayName() + "§8]§r " + teamColor + player.getName()
                : teamColor + player.getName();

        player.setDisplayName(name);

        GameState state = Plugin.getInstance().getGameManager().getCurrentState();
        if (state == GameState.PLAYING || state == GameState.FINISHED) {
            NMSUtils.setTabListName(player, name);
        }
    }
}
