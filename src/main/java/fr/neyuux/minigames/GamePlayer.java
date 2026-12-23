package fr.neyuux.minigames;

import fr.neyuux.minigames.teams.GameTeam;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public abstract class GamePlayer {

    @EqualsAndHashCode.Include
    private final UUID playerUuid;

    private final List<String> waitingMessages = new ArrayList<>();
    private boolean spectator;
    private boolean op;

    @ToString.Exclude
    @Getter(lombok.AccessLevel.NONE)
    @Setter(lombok.AccessLevel.NONE)
    private final Map<UUID, DamageRecord> lastDamagers = new HashMap<>();
    private static final long MAX_DAMAGE_HISTORY_MS = 60_000L;
    private static final long CONTEXT_PRESERVE_WINDOW_MS = 500L;

    @Nullable
    @ToString.Exclude
    private GameTeam team;
    private String teamColor;


    public GamePlayer(UUID playerUuid) {
        this.playerUuid = playerUuid;
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerUuid);
        this.op = offlinePlayer != null && offlinePlayer.isOp();
    }

    public GamePlayer(Player player) {
        this(player.getUniqueId());
    }


    public @Nullable Player getPlayer() {
        return Bukkit.getPlayer(this.playerUuid);
    }

    public @Nullable OfflinePlayer getOfflinePlayer() {
        return Bukkit.getOfflinePlayer(this.playerUuid);
    }

    public boolean isOnline() {
        Player player = this.getPlayer();
        return player != null && player.isOnline();
    }

    public String getName() {
        Player player = this.getPlayer();
        if (player != null && player.getName() != null) {
            return player.getName();
        }
        OfflinePlayer offlinePlayer = this.getOfflinePlayer();
        return (offlinePlayer == null || offlinePlayer.getName() == null ? "PlaceHolder" : offlinePlayer.getName());
    }

    public String getTeamColor() {
        return (this.team == null ? this.teamColor : team.getTeamColor().getColor());
    }

    public void setTeam(@Nullable GameTeam team) {
        this.team = team;
        this.teamColor = (team == null ? null : team.getTeamColor().getColor());
    }

    public void sendMessage(String message) {
        Player player = this.getPlayer();
        if (player != null)
            player.sendMessage(message);
        else
            this.waitingMessages.add(message);
    }

    public void recordDamager(@Nullable UUID damager) {
        this.recordDamager(damager, null);
    }

    public void recordDamager(@Nullable UUID damager, @Nullable String context) {
        if (damager == null || damager.equals(this.playerUuid)) return;
        long now = System.currentTimeMillis();
        this.lastDamagers.values().removeIf(entry -> now - entry.timestampMs > MAX_DAMAGE_HISTORY_MS);
        // Evite qu'un listener MONITOR sans contexte (ex. GlobalListener) n'écrase un contexte posé sur le même coup
        DamageRecord existing = this.lastDamagers.get(damager);
        String effectiveContext = context;
        if (effectiveContext == null && existing != null && existing.context != null
                && now - existing.timestampMs < CONTEXT_PRESERVE_WINDOW_MS) {
            effectiveContext = existing.context;
        }
        this.lastDamagers.put(damager, new DamageRecord(damager, now, effectiveContext));
    }

    public void recordDamager(GamePlayer damager) {
        this.recordDamager(damager.getPlayerUuid(), null);
    }

    public void recordDamager(GamePlayer damager, @Nullable String context) {
        this.recordDamager(damager.getPlayerUuid(), context);
    }

    public void clearDamagers() {
        this.lastDamagers.clear();
    }

    /** Historique des derniers coups subis durant les X dernières secondes, du plus récent au plus ancien. */
    public List<DamageRecord> getRecentDamageRecords(double seconds) {
        long cutoff = System.currentTimeMillis() - (long) (seconds * 1000);
        return this.lastDamagers.values().stream()
                .filter(entry -> entry.timestampMs >= cutoff)
                .sorted((a, b) -> Long.compare(b.timestampMs, a.timestampMs))
                .collect(Collectors.toList());
    }

    public Optional<DamageRecord> getLastDamageRecord(double seconds) {
        return this.getRecentDamageRecords(seconds).stream().findFirst();
    }

    /** UUID des joueurs ayant frappé ce joueur durant les X dernières secondes, du plus récent au plus ancien. */
    public List<UUID> getRecentDamagerUuids(double seconds) {
        return this.getRecentDamageRecords(seconds).stream()
                .map(DamageRecord::getDamagerUuid)
                .collect(Collectors.toList());
    }

    public List<GamePlayer> getRecentDamagers(double seconds) {
        return this.getRecentDamagerUuids(seconds).stream()
                .map(u -> Plugin.getInstance().getGameManager().getPlayer(u).orElse(null))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    public <T extends GamePlayer> List<T> getRecentDamagers(double seconds, Class<T> type) {
        return this.getRecentDamagers(seconds).stream()
                .filter(type::isInstance).map(type::cast)
                .collect(Collectors.toList());
    }

    public Optional<GamePlayer> getLastDamager(double seconds) {
        return this.getRecentDamagers(seconds).stream().findFirst();
    }

    public <T extends GamePlayer> Optional<T> getLastDamager(double seconds, Class<T> type) {
        return this.getRecentDamagers(seconds, type).stream().findFirst();
    }

    @Getter
    @AllArgsConstructor
    public static final class DamageRecord {
        private final UUID damagerUuid;
        private final long timestampMs;
        @Nullable
        private final String context;
    }
}
