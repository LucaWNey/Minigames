package fr.neyuux.minigames.tasks;

import fr.neyuux.minigames.ActionBarManager;
import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.utils.Title;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;

public class WaitTask {

    @Getter @Setter
    private int timer;

    @Getter @Setter
    private int currentTimer;

    private Runnable onCancel;
    private final Runnable onFinish;
    private final GameManager gameManager;
    private boolean expChange;
    private boolean finished = false;

    private final Map<Integer, String> messages = new HashMap<>();
    private final Map<Integer, Title> titles = new HashMap<>();
    private final Map<Integer, BiFunction<GamePlayer, Integer, Title>> playerTitles = new HashMap<>();
    private final Map<Integer, Runnable> sounds = new HashMap<>();
    private final Map<Integer, Runnable> actions = new HashMap<>();

    private String actionBarKey;
    private IntFunction<String> actionBarFormatter;
    private BiFunction<GamePlayer, Integer, String> playerActionBarFormatter;

    private BooleanSupplier cancelCondition;
    private BooleanSupplier finishCondition;
    private BukkitTask task;

    public WaitTask(int timer, Runnable onFinish) {
        this.timer = timer;
        this.currentTimer = timer;
        this.gameManager = Plugin.getInstance().getGameManager();
        this.onFinish = onFinish;
    }

    public WaitTask start() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        this.finished = false;
        this.task = new BukkitRunnable() {
            @Override
            public void run() {
                if (cancelCondition != null && cancelCondition.getAsBoolean()) {
                    WaitTask.this.cancel();
                    return;
                }

                if (finishCondition != null && finishCondition.getAsBoolean()) {
                    WaitTask.this.finish();
                    return;
                }

                if (currentTimer <= 0) {
                    WaitTask.this.finish();
                    return;
                }

                if (expChange) {
                    for (Player pls : Bukkit.getOnlinePlayers()) {
                        pls.setLevel(currentTimer);
                        pls.setExp(timer > 0 ? Math.max(0f, Math.min(1f, (float) currentTimer / (float) timer)) : 0f);
                    }
                }

                if (actionBarKey != null) {
                    ActionBarManager abm = Plugin.getInstance().getActionBarManager();
                    if (playerActionBarFormatter != null) {
                        for (GamePlayer gp : gameManager.getPlayers()) {
                            Player p = gp.getPlayer();
                            if (p != null) {
                                abm.setPlayer(p, actionBarKey, playerActionBarFormatter.apply(gp, currentTimer));
                            }
                        }
                    } else if (actionBarFormatter != null) {
                        abm.setGlobal(actionBarKey, actionBarFormatter.apply(currentTimer));
                    }
                }

                if (messages.containsKey(currentTimer)) {
                    Bukkit.broadcastMessage(Plugin.getPrefix() + messages.get(currentTimer));
                }

                if (titles.containsKey(currentTimer)) {
                    titles.get(currentTimer).sendAll();
                }

                if (playerTitles.containsKey(currentTimer)) {
                    BiFunction<GamePlayer, Integer, Title> formatter = playerTitles.get(currentTimer);
                    for (GamePlayer gp : gameManager.getPlayers()) {
                        Player p = gp.getPlayer();
                        if (p != null) {
                            Title title = formatter.apply(gp, currentTimer);
                            if (title != null) title.send(p);
                        }
                    }
                }

                if (sounds.containsKey(currentTimer)) {
                    sounds.get(currentTimer).run();
                }

                if (actions.containsKey(currentTimer)) {
                    actions.get(currentTimer).run();
                }

                currentTimer--;
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, 20L);

        return this;
    }

    public void cancel() {
        if (this.finished) return;
        this.finished = true;

        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        resetExp();
        clearActionBar();
        if (this.onCancel != null) {
            this.onCancel.run();
        }
    }

    public void finish() {
        if (this.finished) return;
        this.finished = true;

        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        resetExp();
        clearActionBar();
        if (this.onFinish != null) {
            this.onFinish.run();
        }
    }

    private void resetExp() {
        if (!expChange) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setLevel(0);
            player.setExp(0f);
        }
    }

    private void clearActionBar() {
        if (actionBarKey == null) return;
        ActionBarManager abm = Plugin.getInstance().getActionBarManager();
        if (playerActionBarFormatter != null) {
            Bukkit.getOnlinePlayers().forEach(p -> abm.removePlayer(p, actionBarKey));
        } else {
            abm.removeGlobal(actionBarKey);
        }
    }

    public WaitTask onCancel(Runnable onCancel) {
        this.onCancel = onCancel;
        return this;
    }

    public WaitTask messages(IntFunction<String> formatter, int... timers) {
        for (int t : timers) this.messages.put(t, formatter.apply(t));
        return this;
    }

    public WaitTask message(int timer, String message) {
        this.messages.put(timer, message);
        return this;
    }

    public WaitTask changeExp() {
        this.expChange = true;
        return this;
    }

    public WaitTask titles(IntFunction<Title> formatter, int... timers) {
        for (int t : timers) this.titles.put(t, formatter.apply(t));
        return this;
    }

    public WaitTask titles(BiFunction<GamePlayer, Integer, Title> formatter, int... timers) {
        for (int t : timers) this.playerTitles.put(t, formatter);
        return this;
    }

    public WaitTask title(int timer, Title title) {
        this.titles.put(timer, title);
        return this;
    }

    public WaitTask actionBar(String key, IntFunction<String> formatter) {
        this.actionBarKey = key;
        this.actionBarFormatter = formatter;
        this.playerActionBarFormatter = null;
        return this;
    }

    public WaitTask actionBar(String key, BiFunction<GamePlayer, Integer, String> formatter) {
        this.actionBarKey = key;
        this.playerActionBarFormatter = formatter;
        this.actionBarFormatter = null;
        return this;
    }

    public WaitTask sound(int timer, Sound sound, float volume, float pitch) {
        this.sounds.put(timer, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.playSound(p.getLocation(), sound, volume, pitch);
            }
        });
        return this;
    }

    public WaitTask action(int timer, Runnable action) {
        this.actions.put(timer, action);
        return this;
    }

    public WaitTask cancelIf(BooleanSupplier condition) {
        this.cancelCondition = condition;
        return this;
    }

    public WaitTask finishIf(BooleanSupplier condition) {
        this.finishCondition = condition;
        return this;
    }
}