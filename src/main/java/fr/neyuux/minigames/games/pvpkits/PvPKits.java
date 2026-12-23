package fr.neyuux.minigames.games.pvpkits;

import fr.minuskube.inv.SmartInventory;
import fr.neyuux.minigames.GameClass;
import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Games;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
import fr.neyuux.minigames.games.pvpkits.enums.GamePhase;
import fr.neyuux.minigames.games.pvpkits.enums.LobbyStep;
import fr.neyuux.minigames.games.pvpkits.inventories.PvPKitsConfigInv;
import fr.neyuux.minigames.games.pvpkits.items.ConfirmKitItem;
import fr.neyuux.minigames.games.pvpkits.items.LobbyBackBedItem;
import fr.neyuux.minigames.games.pvpkits.items.SpectatorToggleItem;
import fr.neyuux.minigames.games.pvpkits.items.TeamKitsChestItem;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.games.pvpkits.listeners.PvPKitsCombatListener;
import fr.neyuux.minigames.games.pvpkits.listeners.PvPKitsGameListener;
import fr.neyuux.minigames.games.pvpkits.listeners.PvPKitsLobbyListener;
import fr.neyuux.minigames.interfaces.Teams;
import fr.neyuux.minigames.items.OpComparatorItem;
import fr.neyuux.minigames.teams.GameTeam;
import fr.neyuux.minigames.teams.GameTeamColor;
import fr.neyuux.minigames.teams.TeamManager;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.PotionAttackDamageNerf;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
public class PvPKits extends GameClass implements Teams {

    public static final PvPKitsConfiguration CONFIG = new PvPKitsConfiguration();

    private final Map<PKTeamPreset, PKTeam> fixedTeamsByPreset = new EnumMap<>(PKTeamPreset.class);
    @Nullable
    private PvPKitsGame currentGame;

    @Override
    public Games getGameEnum() {
        return Games.PVPKITS;
    }

    @Override
    public SmartInventory getMainConfigInv() {
        return PvPKitsConfigInv.INVENTORY;
    }

    @Override
    public GamePlayer createPlayer(Player player) {
        return new PKPlayer(player);
    }

    @Override
    public GameTeam createTeam(List<GamePlayer> players, GameTeamColor color) {
        return new PKTeam(players, color);
    }

    @Override
    public Set<GameListener> getListeners() {
        return new HashSet<>(Arrays.asList(
                new PvPKitsLobbyListener(this),
                new PvPKitsGameListener(this),
                new PvPKitsCombatListener(this)
        ));
    }

    @Override
    public void onEnable() {
        PKTeamPreset.ensureWorld();
        PotionAttackDamageNerf.setBonusPercentPerLevel(CONFIG.getStrengthPercentage());
        CONFIG.applyHealthInTab(CONFIG.isHealthInTab());
        ensureFixedTeams();
    }

    @Override
    public void onDisable() {
        if (this.currentGame != null) {
            this.currentGame.forceStop();
            this.currentGame = null;
        }
        CONFIG.applyHealthInTab(false);
        PotionAttackDamageNerf.reset();
        this.fixedTeamsByPreset.clear();
    }

    @Override
    public int getTeamsSize() {
        return 0; // Taille libre par équipe parmi les 6 équipes fixes
    }

    @Override
    public boolean canStart() {
        return getStartBlockReason() == null;
    }

    @Override
    public String getStartBlockReason() {
        List<PKPlayer> playing = getPlayingPKPlayers();
        if (playing.size() < 2) {
            return "Il faut au moins 2 joueurs pour démarrer PvPKits.";
        }

        List<String> missingTeam = new ArrayList<>();
        List<String> missingKit = new ArrayList<>();
        Set<PKTeam> representedTeams = new HashSet<>();

        for (PKPlayer pkp : playing) {
            if (!pkp.isOnline()) continue;
            if (pkp.getPKTeam() == null) {
                missingTeam.add(pkp.getName());
            } else {
                representedTeams.add(pkp.getPKTeam());
            }
            if (pkp.getSelectedKit() == null) {
                missingKit.add(pkp.getName());
            }
        }

        if (!missingTeam.isEmpty()) {
            return "Équipe non choisie pour : " + String.join(", ", missingTeam) + ".";
        }
        if (!missingKit.isEmpty()) {
            return "Kit non choisi pour : " + String.join(", ", missingKit) + ".";
        }
        if (representedTeams.size() < 2) {
            return "Tous les joueurs sont dans la même équipe (il en faut au moins 2).";
        }
        return null;
    }

    @Override
    public void start() {
        ensureFixedTeams();
        this.currentGame = new PvPKitsGame(this);
        this.currentGame.start();
    }

    @Override
    public void stop() {
        if (this.currentGame != null) {
            this.currentGame.forceStop();
            this.currentGame = null;
        }
        for (GamePlayer gp : gameManager.getPlayers()) {
            if (gp instanceof PKPlayer) {
                ((PKPlayer) gp).resetForLobby();
            }
        }
        ensureFixedTeams();
    }

    @Override
    public void processPlayer(GamePlayer gamePlayer) {
        if (!(gamePlayer instanceof PKPlayer)) return;
        PKPlayer pkp = (PKPlayer) gamePlayer;
        pkp.resetForLobby();
        giveLobbyItems(pkp, LobbyStep.SPAWN);
    }

    @Override
    public void processSpectator(GamePlayer gamePlayer) {
        if (gamePlayer instanceof PKPlayer) {
            PKPlayer pkp = (PKPlayer) gamePlayer;
            pkp.setAliveInGame(false);
            pkp.setSelectedKit(null);
            pkp.setPreviewedKit(null);
            pkp.refreshDisplayName();
        }
    }

    @Override
    public void onPlayerReconnect(GamePlayer gamePlayer) {
        if (!(gamePlayer instanceof PKPlayer) || this.currentGame == null || !((PKPlayer) gamePlayer).isAliveInGame()) {
            gamePlayer.setSpectator(true);
            gameManager.processSpectator(gamePlayer);
        }
    }

    @Override
    public boolean canBreakBlocks() {
        return this.currentGame != null && this.currentGame.isCombatPhase();
    }

    @Override
    public boolean canPlaceBlocks() {
        return this.currentGame != null && this.currentGame.isCombatPhase();
    }

    @Override
    public boolean canTakeDamage() {
        return this.currentGame != null && this.currentGame.isCombatPhase();
    }

    @Override
    public boolean canPvP() {
        return this.currentGame != null && this.currentGame.isCombatPhase();
    }

    @Override
    public boolean canLoseFood() {
        return this.currentGame != null && this.currentGame.isRunning();
    }

    @Override
    public boolean canDropItems() {
        return false;
    }

    @Override
    public boolean canInteractWithBlocks() {
        return true;
    }

    @Override
    public boolean canDamageMobs() {
        return this.currentGame != null && this.currentGame.isCombatPhase();
    }

    @Override
    public boolean canRegen() {
        return this.currentGame != null && this.currentGame.isCombatPhase();
    }

    // ---- Parcours physique du lobby ----

    public void ensureFixedTeams() {
        TeamManager teamManager = gameManager.getTeamManager();
        this.fixedTeamsByPreset.clear();
        for (GameTeam existing : teamManager.getTeams()) {
            if (existing instanceof PKTeam) {
                this.fixedTeamsByPreset.put(((PKTeam) existing).getPreset(), (PKTeam) existing);
            }
        }
        for (PKTeamPreset preset : PKTeamPreset.values()) {
            if (!this.fixedTeamsByPreset.containsKey(preset)) {
                GameTeam created = teamManager.createTeam(new ArrayList<>(), preset.getTeamColor());
                if (created instanceof PKTeam) {
                    this.fixedTeamsByPreset.put(preset, (PKTeam) created);
                }
            }
        }
    }

    public List<PKTeam> getFixedTeams() {
        return new ArrayList<>(this.fixedTeamsByPreset.values());
    }

    public PKTeam getTeam(PKTeamPreset preset) {
        ensureFixedTeams();
        return this.fixedTeamsByPreset.get(preset);
    }

    public void joinTeamPreset(PKPlayer pkp, PKTeamPreset preset) {
        Player player = pkp.getPlayer();
        if (player == null) return;
        if (!CONFIG.isTeamEnabled(preset)) {
            player.sendMessage(Plugin.getPrefix() + "§cL'équipe " + preset.getPrimaryColor() + preset.getDisplayName() + " §cest désactivée !");
            player.playSound(player.getLocation(), Sound.ITEM_BREAK, 1.0f, 1.0f);
            return;
        }

        ensureFixedTeams();
        PKTeam targetTeam = this.fixedTeamsByPreset.get(preset);
        if (targetTeam == null) return;

        if (pkp.getTeam() != null && pkp.getTeam() != targetTeam) {
            pkp.getTeam().leave(pkp);
        }
        targetTeam.join(pkp);
        pkp.setSelectedKit(null);
        pkp.setPreviewedKit(null);
        pkp.setLobbyStep(LobbyStep.TEAM_ROOM);
        player.teleport(targetTeam.getMainRoom());
        player.playSound(player.getLocation(), Sound.ENDERMAN_TELEPORT, 0.8f, 1.0f);
        giveLobbyItems(pkp, LobbyStep.TEAM_ROOM);
    }

    public void teleportToKitRoom(PKPlayer pkp, KitType kitType) {
        Player player = pkp.getPlayer();
        PKTeam team = pkp.getPKTeam();
        if (player == null || team == null) return;

        if (!CONFIG.isKitEnabled(kitType)) {
            player.sendMessage(Plugin.getPrefix() + "§cLe kit " + kitType.getDisplayName() + " §cest désactivé !");
            player.playSound(player.getLocation(), Sound.ITEM_BREAK, 1.0f, 1.0f);
            return;
        }

        pkp.setPreviewedKit(kitType);
        pkp.setLobbyStep(LobbyStep.KIT_ROOM);
        player.teleport(team.getPreset().getKitPreviewLocation(kitType.getRoomOffsetX(), kitType.getRoomOffsetZ()));
        player.playSound(player.getLocation(), Sound.NOTE_PLING, 0.8f, 1.0f);
        Title.quick("§a§lConfirmez votre §6kit", "§2Voulez-vous choisir " + kitType.getDisplayName() + " §2?").send(player);

        for (String line : kitType.getLore()) {
            player.sendMessage(line);
        }
        player.sendMessage(Plugin.getPrefix() + "§a§lCliquez sur la Magma Cream pour valider votre kit !");
        giveLobbyItems(pkp, LobbyStep.KIT_ROOM);
    }

    public void confirmKit(PKPlayer pkp, KitType kitType) {
        Player player = pkp.getPlayer();
        PKTeam team = pkp.getPKTeam();
        if (player == null || team == null) return;

        if (!CONFIG.isKitEnabled(kitType)) {
            player.sendMessage(Plugin.getPrefix() + "§cLe kit " + kitType.getDisplayName() + " §cest désactivé !");
            pkp.setLobbyStep(LobbyStep.TEAM_ROOM);
            player.teleport(team.getMainRoom());
            giveLobbyItems(pkp, LobbyStep.TEAM_ROOM);
            return;
        }

        pkp.setSelectedKit(kitType);
        pkp.setPreviewedKit(null);
        pkp.setLobbyStep(LobbyStep.WAITING_ROOM);
        player.teleport(PvPKitsLocations.getWaitingRoom());
        player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.2f);
        giveLobbyItems(pkp, LobbyStep.WAITING_ROOM);

        if (!CONFIG.isHideKits()) {
            Bukkit.broadcastMessage(Plugin.getPrefix() + player.getDisplayName() + " §fa choisi le kit " + kitType.getDisplayName() + " §f!");
        }
        pkp.refreshDisplayName();

        tryAutoStart();
    }

    public void handleLobbyBack(PKPlayer pkp) {
        Player player = pkp.getPlayer();
        if (player == null) return;

        player.playSound(player.getLocation(), Sound.ENDERMAN_TELEPORT, 0.8f, 1.0f);
        PKTeam team = pkp.getPKTeam();

        switch (pkp.getLobbyStep()) {
            case TEAM_ROOM:
                if (team != null) {
                    team.leave(pkp);
                }
                pkp.setSelectedKit(null);
                pkp.setPreviewedKit(null);
                pkp.setLobbyStep(LobbyStep.SPAWN);
                player.teleport(PvPKitsLocations.getLobbySpawn());
                giveLobbyItems(pkp, LobbyStep.SPAWN);
                break;

            case KIT_ROOM:
                pkp.setPreviewedKit(null);
                pkp.setLobbyStep(LobbyStep.TEAM_ROOM);
                if (team != null) {
                    player.teleport(team.getMainRoom());
                }
                giveLobbyItems(pkp, LobbyStep.TEAM_ROOM);
                break;

            case WAITING_ROOM:
                KitType oldKit = pkp.getSelectedKit();
                pkp.setSelectedKit(null);
                pkp.setLobbyStep(LobbyStep.TEAM_ROOM);
                pkp.refreshDisplayName();
                if (oldKit != null && !CONFIG.isHideKits()) {
                    Bukkit.broadcastMessage(Plugin.getPrefix() + player.getDisplayName() + " §fn'a plus le kit " + oldKit.getDisplayName() + " §f!");
                }
                if (team != null) {
                    player.teleport(team.getMainRoom());
                }
                giveLobbyItems(pkp, LobbyStep.TEAM_ROOM);
                break;

            default:
                break;
        }
    }

    private void giveLobbyItems(PKPlayer pkp, LobbyStep step) {
        Player player = pkp.getPlayer();
        if (player == null) return;

        PlayerInventory inv = player.getInventory();
        inv.clear();

        if (step == LobbyStep.SPAWN) {
            inv.setItem(1, new SpectatorToggleItem().build());
        } else if (step == LobbyStep.TEAM_ROOM && pkp.getPKTeam() != null) {
            inv.setItem(4, new TeamKitsChestItem(pkp.getPKTeam()).build());
            inv.setItem(8, new LobbyBackBedItem().build());
        } else if (step == LobbyStep.KIT_ROOM && pkp.getPreviewedKit() != null) {
            inv.setItem(4, new ConfirmKitItem(pkp.getPreviewedKit()).build());
            inv.setItem(8, new LobbyBackBedItem().build());
        } else if (step == LobbyStep.WAITING_ROOM) {
            inv.setItem(8, new LobbyBackBedItem().build());
        }

        if (pkp.isOp()) {
            inv.setItem(GameManager.CONFIG_ITEM_SLOT, new OpComparatorItem().build());
        }
        player.updateInventory();
    }

    private void tryAutoStart() {
        if (gameManager.getCurrentState() != GameState.WAITING) return;
        if (canStart()) {
            gameManager.startGame();
        }
    }

    public List<PKPlayer> getPlayingPKPlayers() {
        return gameManager.getPlayingPlayers().stream()
                .filter(gp -> gp instanceof PKPlayer)
                .map(gp -> (PKPlayer) gp)
                .collect(Collectors.toList());
    }

    @Override
    public List<String> getScoreboardLines(GamePlayer gamePlayer) {
        if (!(gamePlayer instanceof PKPlayer)) {
            return super.getScoreboardLines(gamePlayer);
        }
        PKPlayer pkp = (PKPlayer) gamePlayer;
        GameState state = gameManager.getCurrentState();

        if (this.currentGame == null || state == GameState.WAITING || state == GameState.STARTING) {
            long readyCount = getPlayingPKPlayers().stream()
                    .filter(p -> p.getPKTeam() != null && p.getSelectedKit() != null)
                    .count();
            String teamLabel = (pkp.getPKTeam() != null) ? pkp.getPKTeam().getFormattedName() : "§7Aucune";
            String kitLabel = (pkp.getSelectedKit() != null) ? pkp.getSelectedKit().getDisplayName() : "§7Aucun";
            String rank = Plugin.getInstance().getEloManager()
                    .getRankDisplay(pkp.getPlayerUuid(), Games.PVPKITS.name())
                    .formatShort();
            return Arrays.asList(
                    "",
                    "§fÉquipe : " + teamLabel,
                    "§fKit : " + kitLabel,
                    "§fPrêts : §a" + readyCount + "§7/§e" + getPlayingPKPlayers().size(),
                    "§fForce : §c" + (int) Math.round(CONFIG.getStrengthPercentage()) + "%",
                    "§fRang : " + rank,
                    "",
                    "§b§oMap by §c§l§oNeyuux_"
            );
        }

        if (state == GameState.FINISHED || this.currentGame.getPhase() == GamePhase.FINISHED) {
            List<String> lines = new ArrayList<>();
            lines.add("");
            lines.add("§4§lTop Kills");
            lines.add("");
            for (PKPlayer top : this.currentGame.getTopKillers(6)) {
                String col = (top.getPKTeam() != null) ? top.getPKTeam().getPreset().getPrimaryColor() : "§f";
                lines.add(" " + col + top.getName() + " §7: §e" + top.getKills());
            }
            lines.add("");
            return lines;
        }

        PKTeam team = pkp.getPKTeam();
        String teamLine = (team != null) ? team.getFormattedName() : "§7Spectateur";
        String kitLine = (pkp.getSelectedKit() != null) ? pkp.getSelectedKit().getDisplayName() : "§7-";
        String csLine = pkp.isAliveInGame() ? pkp.getCsState().getScoreboardLine() : "§7Mort";

        return Arrays.asList(
                "",
                "§fÉquipe : " + teamLine,
                "§fTeams : §9§l" + this.currentGame.getAliveTeams().size() + " §7(" + this.currentGame.getAlivePlayers().size() + ")",
                "§cKills : §l" + pkp.getKills(),
                "",
                "§eTimer : " + this.currentGame.getFormattedTimer(),
                "§fKit : " + kitLine,
                "§dCapa.Spé. : " + csLine,
                "",
                "§b§oMap by §c§l§oNeyuux_"
        );
    }
}
