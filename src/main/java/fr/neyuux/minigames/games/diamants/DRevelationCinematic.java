package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.ActionBarManager;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.diamants.rooms.DRoom;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.Title;
import fr.neyuux.minigames.utils.Zone;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.material.Ladder;
import org.bukkit.material.MaterialData;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Gère les cinématiques de chute à l'entrée et de révélation des choix (échelle + trappe),
 * incluant le gel des joueurs et la sauvegarde/restauration des trappes ouvertes.
 */
class DRevelationCinematic {

    private final Expedition expedition;
    private final DiamantsGame game;

    private final List<BukkitTask> tasks = new ArrayList<>();
    private final Map<Location, BlockState> savedBlocks = new LinkedHashMap<>();
    private Runnable skipAction = null;
    private boolean cinematicFreeze = false;
    private final Set<UUID> cinematicUnfrozen = new HashSet<>();
    private final Set<UUID> horizontalOnlyFreeze = new HashSet<>();
    private boolean spectatorsHidden = false;
    private Location activeSpecLocation = null;

    DRevelationCinematic(Expedition expedition, DiamantsGame game) {
        this.expedition = expedition;
        this.game = game;
    }

    Location getActiveSpecLocation() {
        return this.activeSpecLocation;
    }

    void playEntranceDrop(DRoom room, List<DPlayer> activePlayers, Runnable onComplete) {
        TrapdoorPoints tdPoints = computeTrapdoorPoints(room);
        if (tdPoints == null || tdPoints.trapdoorBlocks.isEmpty()) {
            onComplete.run();
            return;
        }

        this.cinematicFreeze = true;
        this.cinematicUnfrozen.clear();
        this.horizontalOnlyFreeze.clear();
        for (DPlayer dp : activePlayers) {
            this.cinematicUnfrozen.add(dp.getPlayerUuid());
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR) {
                if (p.getSpectatorTarget() != null) p.setSpectatorTarget(null);
                p.teleport(tdPoints.specLoc);
            }
        }
        for (DPlayer dp : activePlayers) {
            Player p = dp.getPlayer();
            if (p != null) {
                p.teleport(tdPoints.standLoc);
            }
        }
        syncSpectatorVisibility();
        NMSUtils.refreshAllViewersAfterTeleport();

        openRoomTrapdoors(tdPoints.trapdoorBlocks);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.DOOR_OPEN, 1.2f, 0.8f);
        }

        this.skipAction = () -> {
            clearState();
            restoreBlocks();
            onComplete.run();
        };

        scheduleTask(18L, () -> {
            clearState();
            restoreBlocks();
            onComplete.run();
        });
    }

    void playRevelation(DRoom room,
                        List<DPlayer> staying,
                        List<DPlayer> leaving,
                        List<Expedition.LeavingReward> rewards) {
        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        abm.setGlobal(Expedition.TIMER_BAR_KEY, "§6Révélation des choix...");

        LadderPoints ladderPoints = computeLadderPoints(room, leaving.size());
        TrapdoorPoints trapdoorPoints = computeTrapdoorPoints(room);

        Title revealTitle = Title.builder()
                .title("§6§lRévélation !")
                .subtitle("§7Qui rentre au campement ?")
                .fadeInTime(3)
                .showTime(17)
                .fadeOutTime(4)
                .build();

        this.activeSpecLocation = ladderPoints.specLoc;
        this.cinematicFreeze = true;
        this.cinematicUnfrozen.clear();
        this.horizontalOnlyFreeze.clear();

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                p.setSpectatorTarget(null);
            }
            p.setGameMode(GameMode.SPECTATOR);
            GameManager.applyBaseEffects(p);
            if (ladderPoints.specLoc != null) {
                p.teleport(ladderPoints.specLoc);
            }
            p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 2.0f);
            revealTitle.send(p);
        }
        syncSpectatorVisibility();
        NMSUtils.refreshAllViewersAfterTeleport();

        this.skipAction = () -> {
            clearState();
            restoreBlocks();
            expedition.applyRemainingRewards(rewards);
            if (!leaving.isEmpty()) {
                expedition.broadcastLeavingMessage(leaving);
                for (DPlayer dp : leaving) {
                    expedition.setTempSpectator(dp);
                }
            }
            List<DPlayer> onlineStaying = finalizeStayingPlayers(staying);
            expedition.setActivePlayers(onlineStaying);
            expedition.updateAllScoreboards();
            abm.removeGlobal(Expedition.TIMER_BAR_KEY);

            if (expedition.getPlayers().isEmpty()) {
                expedition.endExpedition();
            } else {
                expedition.drawAndEnterNextRoom();
            }
        };

        long afterLeavingDelay;

        if (!rewards.isEmpty()) {
            for (int i = 0; i < rewards.size(); i++) {
                final int index = i;
                final Expedition.LeavingReward reward = rewards.get(i);
                scheduleTask(25L + (i * 15L), () -> {
                    expedition.applyLeavingReward(reward);

                    Player leaver = reward.getPlayer().getPlayer();
                    if (leaver != null && leaver.isOnline()) {
                        if (leaver.getGameMode() == GameMode.SPECTATOR && leaver.getSpectatorTarget() != null) {
                            leaver.setSpectatorTarget(null);
                        }
                        leaver.setGameMode(GameMode.ADVENTURE);
                        GameManager.applyBaseEffects(leaver);
                        this.cinematicUnfrozen.add(reward.getPlayer().getPlayerUuid());
                        Location stageLoc = ladderPoints.getStageLocation(index);
                        if (stageLoc != null) {
                            leaver.teleport(stageLoc);
                        }
                        syncSpectatorVisibility();
                    }

                    String teamCol = reward.getPlayer().getTeamColor() != null ? reward.getPlayer().getTeamColor() : "§f";
                    String sub;
                    if (reward.getBanked() <= 0) {
                        sub = "§7Aucun diamant récupéré §8(0 ◆)";
                    } else {
                        sub = "§a+" + reward.getBanked() + " ◆"
                                + (reward.getShareFromPath() > 0 ? " §7(dont §b" + reward.getShareFromPath() + " §7chemin)" : "")
                                + (reward.getTreasureGain() > 0 ? " §6(+" + reward.getTreasureGain() + " trésor !)" : "");
                    }

                    Title leaverTitle = Title.builder()
                            .title(teamCol + "§l" + reward.getPlayer().getName() + " §erentre !")
                            .subtitle(sub)
                            .fadeInTime(2)
                            .showTime(11)
                            .fadeOutTime(2)
                            .build();

                    Sound sound = (reward.getTreasureGain() > 0) ? Sound.LEVEL_UP : Sound.ORB_PICKUP;
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        leaverTitle.send(p);
                        p.playSound(p.getLocation(), sound, 1.0f, 1.25f);
                    }
                    expedition.updateAllScoreboards();
                });
            }

            afterLeavingDelay = 25L + (rewards.size() * 15L) + 8L;
            scheduleTask(afterLeavingDelay, () -> {
                expedition.broadcastLeavingMessage(leaving);
                for (DPlayer dp : leaving) {
                    expedition.setTempSpectator(dp);
                }
            });
        } else {
            scheduleTask(25L, () -> {
                Title noneTitle = Title.builder()
                        .title("§e§lPersonne ne rentre !")
                        .subtitle("§7Tous les explorateurs continuent !")
                        .fadeInTime(3)
                        .showTime(15)
                        .fadeOutTime(4)
                        .build();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    noneTitle.send(p);
                    p.playSound(p.getLocation(), Sound.NOTE_BASS, 1.0f, 1.0f);
                }
            });
            afterLeavingDelay = 45L;
        }

        scheduleTask(afterLeavingDelay, () -> {
            List<DPlayer> onlineStaying = finalizeStayingPlayers(staying);
            expedition.setActivePlayers(onlineStaying);
            expedition.updateAllScoreboards();

            this.cinematicUnfrozen.clear();
            this.horizontalOnlyFreeze.clear();
            for (DPlayer dp : onlineStaying) {
                this.horizontalOnlyFreeze.add(dp.getPlayerUuid());
            }

            if (expedition.getPlayers().isEmpty()) {
                scheduleTask(10L, () -> {
                    clearState();
                    abm.removeGlobal(Expedition.TIMER_BAR_KEY);
                    expedition.endExpedition();
                });
                return;
            }

            for (Player p : Bukkit.getOnlinePlayers()) {
                DPlayer dp = game.getDPlayer(p);
                boolean isStaying = dp != null && onlineStaying.contains(dp);
                if (!isStaying) {
                    if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                        p.setSpectatorTarget(null);
                    }
                    p.setGameMode(GameMode.SPECTATOR);
                    GameManager.applyBaseEffects(p);
                    if (trapdoorPoints != null && trapdoorPoints.specLoc != null) {
                        p.teleport(trapdoorPoints.specLoc);
                    }
                }
            }

            for (DPlayer dp : onlineStaying) {
                Player p = dp.getPlayer();
                if (p != null && p.isOnline()) {
                    if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                        p.setSpectatorTarget(null);
                    }
                    p.setGameMode(GameMode.ADVENTURE);
                    p.setHealth(p.getMaxHealth());
                    p.setFoodLevel(20);
                    GameManager.applyBaseEffects(p);
                    if (trapdoorPoints != null && trapdoorPoints.standLoc != null) {
                        p.teleport(trapdoorPoints.standLoc);
                    }
                }
            }
            syncSpectatorVisibility();
            NMSUtils.refreshAllViewersAfterTeleport();

            Title continueTitle = Title.builder()
                    .title("§a§lDirection la suite !")
                    .subtitle("§e" + onlineStaying.size() + " explorateur" + (onlineStaying.size() > 1 ? "s continuent" : " continue"))
                    .fadeInTime(3)
                    .showTime(15)
                    .fadeOutTime(4)
                    .build();
            for (Player p : Bukkit.getOnlinePlayers()) {
                continueTitle.send(p);
                p.playSound(p.getLocation(), Sound.CLICK, 1.0f, 1.0f);
            }

            if (trapdoorPoints == null || trapdoorPoints.trapdoorBlocks.isEmpty()) {
                scheduleTask(20L, () -> {
                    clearState();
                    abm.removeGlobal(Expedition.TIMER_BAR_KEY);
                    expedition.drawAndEnterNextRoom();
                });
                return;
            }

            scheduleTask(18L, () -> {
                this.cinematicUnfrozen.addAll(this.horizontalOnlyFreeze);
                this.horizontalOnlyFreeze.clear();
                openRoomTrapdoors(trapdoorPoints.trapdoorBlocks);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.playSound(p.getLocation(), Sound.DOOR_OPEN, 1.2f, 0.8f);
                }
            });

            scheduleTask(36L, () -> {
                clearState();
                restoreBlocks();
                abm.removeGlobal(Expedition.TIMER_BAR_KEY);
                expedition.drawAndEnterNextRoom();
            });
        });
    }

    boolean skip() {
        if (this.skipAction != null) {
            this.skipAction.run();
            return true;
        }
        return false;
    }

    void cancel() {
        clearState();
        restoreBlocks();
    }

    boolean isActive() {
        return this.cinematicFreeze;
    }

    void syncSpectatorVisibility() {
        if (!this.cinematicFreeze) return;
        this.spectatorsHidden = true;

        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        for (Player viewer : online) {
            boolean viewerSpec = viewer.getGameMode() == GameMode.SPECTATOR;
            for (Player target : online) {
                if (target.equals(viewer)) continue;
                boolean shouldHide = viewerSpec && target.getGameMode() == GameMode.SPECTATOR;
                if (shouldHide) {
                    if (viewer.canSee(target)) {
                        viewer.hidePlayer(target);
                        NMSUtils.addToTabList(viewer, target);
                    }
                } else if (!viewer.canSee(target)) {
                    viewer.showPlayer(target);
                }
            }
        }
    }

    private void restoreSpectatorVisibility() {
        if (!this.spectatorsHidden) return;
        this.spectatorsHidden = false;

        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        for (Player viewer : online) {
            for (Player target : online) {
                if (!target.equals(viewer) && !viewer.canSee(target)) {
                    viewer.showPlayer(target);
                }
            }
        }
    }

    boolean isCompletelyFrozen(UUID uuid) {
        return this.cinematicFreeze
                && !this.cinematicUnfrozen.contains(uuid)
                && !this.horizontalOnlyFreeze.contains(uuid);
    }

    boolean isFrozenHorizontallyOnly(UUID uuid) {
        return this.cinematicFreeze && this.horizontalOnlyFreeze.contains(uuid);
    }

    private void scheduleTask(long delayTicks, Runnable action) {
        this.tasks.add(new BukkitRunnable() {
            @Override
            public void run() {
                action.run();
            }
        }.runTaskLater(Plugin.getInstance(), delayTicks));
    }

    private List<DPlayer> finalizeStayingPlayers(List<DPlayer> staying) {
        List<DPlayer> onlineStaying = new ArrayList<>();
        for (DPlayer dp : staying) {
            if (dp.isOnline()) {
                // Si le joueur s'est déconnecté puis reconnecté avant la fin de la cinématique, il continue l'expédition
                dp.setTempSpectator(false);
                Player p = dp.getPlayer();
                if (p != null && p.isOnline()) {
                    if (p.getGameMode() == GameMode.SPECTATOR && p.getSpectatorTarget() != null) {
                        p.setSpectatorTarget(null);
                    }
                    p.setGameMode(GameMode.ADVENTURE);
                    p.setHealth(p.getMaxHealth());
                    p.setFoodLevel(20);
                    GameManager.applyBaseEffects(p);
                }
                onlineStaying.add(dp);
            } else {
                int lost = dp.losePocketDiamonds();
                game.addDiamondsLost(lost);
            }
        }
        return onlineStaying;
    }

    private void clearState() {
        for (BukkitTask task : this.tasks) {
            if (task != null) task.cancel();
        }
        this.tasks.clear();
        this.skipAction = null;
        this.cinematicFreeze = false;
        this.activeSpecLocation = null;
        this.cinematicUnfrozen.clear();
        this.horizontalOnlyFreeze.clear();
        restoreSpectatorVisibility();
    }

    private void saveBlock(Block block) {
        if (block != null) {
            this.savedBlocks.putIfAbsent(block.getLocation(), block.getState());
        }
    }

    @SuppressWarnings("deprecation")
    private void openRoomTrapdoors(List<Block> trapdoors) {
        for (Block block : trapdoors) {
            if (block.getType() == Material.TRAP_DOOR || block.getType() == Material.IRON_TRAPDOOR) {
                saveBlock(block);
                block.setData((byte) (block.getData() | 0x4), false);
            }
        }
    }

    private void restoreBlocks() {
        for (BlockState state : this.savedBlocks.values()) {
            state.update(true, false);
        }
        this.savedBlocks.clear();
    }

    private LadderPoints computeLadderPoints(DRoom room, int leavingCount) {
        if (room == null) {
            return new LadderPoints(null, null, new Vector(0, 0, 1), leavingCount);
        }

        List<Block> ladders = new ArrayList<>();
        if (room.getLadderZone() != null) {
            room.getLadderZone().forEachBlock(block -> {
                if (block.getType() == Material.LADDER) {
                    ladders.add(block);
                }
            });
        }

        Location anchor;
        Vector outDir = null;

        if (!ladders.isEmpty()) {
            int minY = ladders.stream().mapToInt(Block::getY).min().getAsInt();
            List<Block> bottomLadders = ladders.stream()
                    .filter(b -> b.getY() == minY)
                    .collect(Collectors.toList());

            double avgX = bottomLadders.stream().mapToDouble(b -> b.getX() + 0.5).average().orElse(0.0);
            double avgZ = bottomLadders.stream().mapToDouble(b -> b.getZ() + 0.5).average().orElse(0.0);
            anchor = new Location(bottomLadders.get(0).getWorld(), avgX, minY, avgZ);

            MaterialData data = bottomLadders.get(0).getState().getData();
            if (data instanceof Ladder) {
                BlockFace facing = ((Ladder) data).getFacing();
                if (facing != null && (facing.getModX() != 0 || facing.getModZ() != 0)) {
                    outDir = new Vector(facing.getModX(), 0, facing.getModZ()).normalize();
                }
            }
        } else if (room.getLadderZone() != null && room.getLadderZone().getCenterLocation() != null) {
            anchor = room.getLadderZone().getCenterLocation();
        } else {
            anchor = room.getSpawn() != null ? room.getSpawn().clone() : null;
        }

        if (anchor == null) {
            return new LadderPoints(null, null, new Vector(0, 0, 1), leavingCount);
        }

        if (outDir == null) {
            Location ref = (room.getTrapdoorZone() != null && room.getTrapdoorZone().getCenterLocation() != null)
                    ? room.getTrapdoorZone().getCenterLocation()
                    : room.getSpawn();
            if (ref != null) {
                Vector toRef = ref.toVector().subtract(anchor.toVector()).setY(0);
                outDir = (toRef.lengthSquared() > 0.0001) ? toRef.normalize() : new Vector(0, 0, 1);
            } else {
                outDir = new Vector(0, 0, 1);
            }
        }

        Location stageBase = anchor.clone().add(outDir.clone().multiply(1.2));
        stageBase = adjustStandingY(stageBase);
        stageBase.setDirection(outDir.clone());

        Location specLoc = computeClearCameraSpot(anchor.clone().add(0, 1.0, 0), outDir, 3.6, 2.0);
        Vector lookAtLadder = anchor.clone().add(0, 1.1, 0).toVector().subtract(specLoc.toVector());
        if (lookAtLadder.lengthSquared() > 0.0001) {
            specLoc.setDirection(lookAtLadder);
        }

        return new LadderPoints(specLoc, stageBase, outDir, leavingCount);
    }

    private TrapdoorPoints computeTrapdoorPoints(DRoom room) {
        if (room == null) return null;

        Zone zone = room.getTrapdoorZone();
        if (zone == null || zone.getCenterLocation() == null) {
            return null;
        }

        Location zoneCenter = zone.getCenterLocation();
        List<Block> trapdoors = new ArrayList<>();
        zone.forEachBlock(block -> {
            if (block.getType() == Material.TRAP_DOOR || block.getType() == Material.IRON_TRAPDOOR) {
                trapdoors.add(block);
            }
        });

        Location standLoc;
        if (!trapdoors.isEmpty()) {
            double avgX = trapdoors.stream().mapToDouble(b -> b.getX() + 0.5).average().orElse(zoneCenter.getX());
            double avgZ = trapdoors.stream().mapToDouble(b -> b.getZ() + 0.5).average().orElse(zoneCenter.getZ());
            int maxY = trapdoors.stream().mapToInt(Block::getY).max().getAsInt();

            Location barycenter = new Location(zoneCenter.getWorld(), avgX, maxY + 1.0, avgZ);
            Block underBary = zoneCenter.getWorld().getBlockAt(
                    (int) Math.floor(avgX), maxY, (int) Math.floor(avgZ));
            if (underBary.getType() == Material.TRAP_DOOR || underBary.getType() == Material.IRON_TRAPDOOR) {
                standLoc = barycenter;
            } else {
                Block nearest = trapdoors.stream()
                        .min(Comparator.comparingDouble(b -> b.getLocation().add(0.5, 0.5, 0.5).distanceSquared(zoneCenter)))
                        .get();
                standLoc = new Location(zoneCenter.getWorld(), nearest.getX() + 0.5, nearest.getY() + 1.0, nearest.getZ() + 0.5);
            }
        } else {
            standLoc = zoneCenter.clone().add(0, 1.0, 0);
        }

        if (room.getSpawn() != null) {
            standLoc.setYaw(room.getSpawn().getYaw());
        }
        standLoc.setPitch(30.0f);

        Location ref = (room.getLadderZone() != null && room.getLadderZone().getCenterLocation() != null)
                ? room.getLadderZone().getCenterLocation()
                : room.getSpawn();
        Vector backDir = new Vector(0, 0, -1);
        if (ref != null) {
            Vector toRef = ref.toVector().subtract(standLoc.toVector()).setY(0);
            if (toRef.lengthSquared() > 0.0001) {
                backDir = toRef.normalize();
            }
        }

        Location specLoc = computeClearCameraSpot(standLoc.clone(), backDir, 3.0, 2.2);
        Vector lookAtTrapdoor = standLoc.toVector().subtract(specLoc.toVector());
        if (lookAtTrapdoor.lengthSquared() > 0.0001) {
            specLoc.setDirection(lookAtTrapdoor);
        }

        return new TrapdoorPoints(standLoc, specLoc, trapdoors);
    }

    private Location adjustStandingY(Location loc) {
        if (loc == null || loc.getWorld() == null) return loc;
        int bx = loc.getBlockX();
        int bz = loc.getBlockZ();
        int baseY = loc.getBlockY();

        for (int dy = 1; dy >= -2; dy--) {
            int y = baseY + dy;
            Block below = loc.getWorld().getBlockAt(bx, y - 1, bz);
            Block feet = loc.getWorld().getBlockAt(bx, y, bz);
            Block head = loc.getWorld().getBlockAt(bx, y + 1, bz);
            if (below.getType().isSolid() && !feet.getType().isSolid() && !head.getType().isSolid()) {
                Location adjusted = loc.clone();
                adjusted.setY(y);
                return adjusted;
            }
        }
        return loc;
    }

    private Location computeClearCameraSpot(Location origin, Vector horizDir, double maxHoriz, double maxUp) {
        Location current = origin.clone();
        if (current.getWorld() == null) return current;

        Vector step = horizDir.clone().setY(0);
        if (step.lengthSquared() > 0.0001) {
            step.normalize().multiply(0.4);
            int maxSteps = (int) Math.round(maxHoriz / 0.4);
            for (int i = 0; i < maxSteps; i++) {
                Location next = current.clone().add(step);
                if (next.getBlock().getType().isSolid() || next.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                    break;
                }
                current = next;
            }
        }

        int upSteps = (int) Math.round(maxUp / 0.4);
        for (int i = 0; i < upSteps; i++) {
            Location next = current.clone().add(0, 0.4, 0);
            if (next.getBlock().getType().isSolid() || next.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                break;
            }
            current = next;
        }
        return current;
    }

    private static class LadderPoints {
        private final Location specLoc;
        private final Location stageBase;
        private final Vector outDir;
        private final int leavingCount;

        private LadderPoints(Location specLoc, Location stageBase, Vector outDir, int leavingCount) {
            this.specLoc = specLoc;
            this.stageBase = stageBase;
            this.outDir = outDir;
            this.leavingCount = leavingCount;
        }

        private Location getStageLocation(int index) {
            if (stageBase == null) return null;
            if (leavingCount <= 1) return stageBase.clone();

            Vector perp = new Vector(-outDir.getZ(), 0, outDir.getX());
            double offset = (index - (leavingCount - 1) / 2.0) * 0.75;
            Location candidate = stageBase.clone().add(perp.multiply(offset));
            if (!candidate.getBlock().getType().isSolid()
                    && !candidate.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                candidate.setYaw(stageBase.getYaw());
                candidate.setPitch(stageBase.getPitch());
                return candidate;
            }
            return stageBase.clone();
        }
    }

    private static class TrapdoorPoints {
        private final Location standLoc;
        private final Location specLoc;
        private final List<Block> trapdoorBlocks;

        private TrapdoorPoints(Location standLoc, Location specLoc, List<Block> trapdoorBlocks) {
            this.standLoc = standLoc;
            this.specLoc = specLoc;
            this.trapdoorBlocks = trapdoorBlocks;
        }
    }
}
