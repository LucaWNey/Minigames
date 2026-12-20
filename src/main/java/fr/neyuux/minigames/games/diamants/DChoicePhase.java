package fr.neyuux.minigames.games.diamants;

import fr.neyuux.minigames.ActionBarManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.items.CustomItemStack;
import fr.neyuux.minigames.tasks.WaitTask;
import fr.neyuux.minigames.utils.NMSUtils;
import fr.neyuux.minigames.utils.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Gère la phase de choix d'une expédition (visibilité, items hotbar, sélection et compte à rebours).
 */
class DChoicePhase {

    static final String CHOICE_BAR_KEY = "diamants_choice";
    static final int CONTINUE_SLOT = 3;
    static final int LEAVE_SLOT = 5;

    private final Expedition expedition;
    private final DiamantsGame game;

    DChoicePhase(Expedition expedition, DiamantsGame game) {
        this.expedition = expedition;
        this.game = game;
    }

    WaitTask start(Runnable onFinished) {
        hidePlayersFromEachOther();

        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        Title explorerTitle = Title.builder()
                .title("§e§lFaites votre choix !")
                .subtitle("§aContinuer §7(Vert) §8| §cRentrer §7(Rouge)")
                .fadeInTime(5)
                .showTime(25)
                .fadeOutTime(5)
                .build();
        Title spectatorTitle = Title.builder()
                .title("§e§lPhase de choix")
                .subtitle("§7Les explorateurs décident...")
                .fadeInTime(5)
                .showTime(25)
                .fadeOutTime(5)
                .build();

        for (DPlayer dp : expedition.getPlayers()) {
            dp.setChoice(DPlayer.Choice.UNDECIDED);
            dp.setReady(false);
            giveChoiceItems(dp);

            Player p = dp.getPlayer();
            if (p != null) {
                p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 1.2f);
                explorerTitle.send(p);
                abm.setPlayer(p, CHOICE_BAR_KEY, "§7⚓ Choix : §lAUCUN §8(Continuer par défaut)");
            }
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            DPlayer dp = game.getDPlayer(online);
            if (dp == null || !expedition.getPlayers().contains(dp)) {
                online.playSound(online.getLocation(), Sound.NOTE_PLING, 1f, 1.2f);
                spectatorTitle.send(online);
            }
        }

        int choiceSeconds = Diamants.CONFIG.getChoiceTimeSeconds();
        return new WaitTask(choiceSeconds, onFinished)
                .actionBar(Expedition.TIMER_BAR_KEY, t -> "§eTemps restant : §c§l" + t + "s")
                .titles((gp, t) -> (gp instanceof DPlayer && expedition.getPlayers().contains(gp))
                        ? Title.quick("§e§l" + t, "§7Choisissez vite !")
                        : Title.quick("§e§l" + t, "§7Révélation imminente..."), 3, 2, 1)
                .sound(3, Sound.NOTE_STICKS, 1f, 1f)
                .sound(2, Sound.NOTE_STICKS, 1f, 1.2f)
                .sound(1, Sound.NOTE_STICKS, 1f, 1.5f)
                .action(5, () -> expedition.getChestManager().collectRemaining(expedition.getPlayers()))
                .start();
    }

    void selectChoice(DPlayer dp, DPlayer.Choice newChoice) {
        if (expedition.getPhase() != Expedition.ExpeditionPhase.CHOICE || !expedition.getPlayers().contains(dp)) return;
        if (newChoice != DPlayer.Choice.CONTINUE && newChoice != DPlayer.Choice.LEAVE) return;

        boolean changed = !dp.isReady() || dp.getChoice() != newChoice;
        dp.setChoice(newChoice);
        dp.setReady(true);
        giveChoiceItems(dp);

        Player p = dp.getPlayer();
        if (p != null) {
            ActionBarManager abm = Plugin.getInstance().getActionBarManager();
            int pocket = dp.getPocketDiamonds() + expedition.getChestManager().getPendingDiamonds(dp.getPlayerUuid());

            if (newChoice == DPlayer.Choice.CONTINUE) {
                abm.setPlayer(p, CHOICE_BAR_KEY, "§a✔ Prêt : §lCONTINUER");
                p.playSound(p.getLocation(), Sound.CLICK, 0.8f, 1.4f);
                Title.builder()
                        .title("§a§l✔ CONTINUER")
                        .subtitle("§7En poche : §b" + pocket + " ◆")
                        .fadeInTime(5)
                        .showTime(30)
                        .fadeOutTime(5)
                        .build()
                        .send(p);
            } else {
                abm.setPlayer(p, CHOICE_BAR_KEY, "§c✘ Prêt : §lRENTRER");
                p.playSound(p.getLocation(), Sound.CLICK, 0.8f, 0.9f);

                StringBuilder sub = new StringBuilder("§7Poche : §b").append(pocket).append(" ◆");
                if (expedition.getDiamondsOnPath() > 0) {
                    sub.append(" §8| §7Chemin : §b").append(expedition.getDiamondsOnPath()).append(" ◆");
                }
                int pathTreasures = expedition.getTreasuresOnPath().size();
                if (pathTreasures > 0) {
                    sub.append(" §8| §6").append(pathTreasures).append(" Trésor").append(pathTreasures > 1 ? "s" : "");
                }

                Title.builder()
                        .title("§c§l✘ RENTRER")
                        .subtitle(sub.toString())
                        .fadeInTime(5)
                        .showTime(30)
                        .fadeOutTime(5)
                        .build()
                        .send(p);
            }
        }

        if (changed) {
            checkAllReady();
        }
    }

    void checkAllReady() {
        WaitTask currentTask = expedition.getCurrentTask();
        if (expedition.getPhase() != Expedition.ExpeditionPhase.CHOICE || currentTask == null) return;
        if (currentTask.getCurrentTimer() <= 5) return;

        boolean allReady = !expedition.getPlayers().isEmpty()
                && expedition.getPlayers().stream().allMatch(DPlayer::isReady);
        if (allReady) {
            currentTask.setCurrentTimer(5);
            expedition.broadcast("§aTous les explorateurs sont prêts ! §eTemps réduit à 5 secondes.");
            for (DPlayer dp : expedition.getPlayers()) {
                Player p = dp.getPlayer();
                if (p != null) {
                    p.playSound(p.getLocation(), Sound.LEVEL_UP, 1f, 1.2f);
                }
            }
        }
    }

    void giveChoiceItems(DPlayer dp) {
        Player p = dp.getPlayer();
        if (p == null) return;

        boolean continueSelected = dp.isReady() && dp.getChoice() == DPlayer.Choice.CONTINUE;
        boolean leaveSelected = dp.isReady() && dp.getChoice() == DPlayer.Choice.LEAVE;

        CustomItemStack continueItem = new CustomItemStack(Material.INK_SACK, 1, (byte) 10)
                .setDisplayName(continueSelected ? "§a§l✔ CONTINUER §7(Validé)" : "§a§lCONTINUER §7(Clic droit)")
                .setLore(
                        " §8§l| §7Descendre dans la prochaine salle.",
                        "",
                        continueSelected ? " §8» §aChoix validé !" : " §8» §eClic droit pour choisir"
                );
        if (continueSelected) {
            continueItem.addGlowEffect();
        }

        CustomItemStack leaveItem = new CustomItemStack(Material.INK_SACK, 1, (byte) 1)
                .setDisplayName(leaveSelected ? "§c§l✘ RENTRER §7(Validé)" : "§c§lRENTRER §7(Clic droit)")
                .setLore(
                        " §8§l| §7Remonter au campement et sécuriser le butin.",
                        "",
                        leaveSelected ? " §8» §cChoix validé !" : " §8» §eClic droit pour choisir"
                );
        if (leaveSelected) {
            leaveItem.addGlowEffect();
        }

        p.getInventory().setItem(CONTINUE_SLOT, continueItem.build());
        p.getInventory().setItem(LEAVE_SLOT, leaveItem.build());
        p.updateInventory();
    }

    void clearChoiceItems() {
        for (DPlayer dp : game.getPlayers()) {
            dp.setReady(false);
            Player p = dp.getPlayer();
            if (p != null) {
                ItemStack s3 = p.getInventory().getItem(CONTINUE_SLOT);
                if (s3 != null && s3.getType() == Material.INK_SACK) {
                    p.getInventory().setItem(CONTINUE_SLOT, null);
                }
                ItemStack s5 = p.getInventory().getItem(LEAVE_SLOT);
                if (s5 != null && s5.getType() == Material.INK_SACK) {
                    p.getInventory().setItem(LEAVE_SLOT, null);
                }
                p.updateInventory();
            }
        }
    }

    void hidePlayersFromEachOther() {
        for (DPlayer viewerDp : expedition.getPlayers()) {
            Player viewer = viewerDp.getPlayer();
            if (viewer == null) continue;
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (!target.equals(viewer)) {
                    viewer.hidePlayer(target);
                    NMSUtils.addToTabList(viewer, target);
                }
            }
        }
    }

    void showAllPlayers() {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (!target.equals(viewer)) {
                    viewer.showPlayer(target);
                }
            }
        }
    }

    void showAllToViewer(Player viewer) {
        if (viewer == null) return;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (!target.equals(viewer)) {
                viewer.showPlayer(target);
            }
        }
    }

    void hideTargetFromActiveExplorers(Player target) {
        if (target == null || expedition.getPhase() != Expedition.ExpeditionPhase.CHOICE) return;
        for (DPlayer active : expedition.getPlayers()) {
            Player activePlayer = active.getPlayer();
            if (activePlayer != null && !activePlayer.equals(target)) {
                activePlayer.hidePlayer(target);
                NMSUtils.addToTabList(activePlayer, target);
            }
        }
    }

    void cleanup() {
        clearChoiceItems();
        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        Bukkit.getOnlinePlayers().forEach(p -> abm.removePlayer(p, CHOICE_BAR_KEY));
        showAllPlayers();
    }
}
