package fr.neyuux.minigames.tasks;

import fr.neyuux.minigames.GameManager;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.enums.GameState;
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

    private final Map<Integer, String> messages = new HashMap<>();
    private final Map<Integer, Title> titles = new HashMap<>();
    private final Map<Integer, Runnable> sounds = new HashMap<>();
    private BooleanSupplier cancelCondition;

    private BukkitTask task;

    public WaitTask(int timer, Runnable onFinish) {
        this.timer = timer;
        this.currentTimer = timer;
        this.gameManager = Plugin.getInstance().getGameManager();
        this.onFinish = onFinish;
    }

    public WaitTask start() {
        this.task = new BukkitRunnable() {
            @Override
            public void run() {
                if (gameManager.getCurrentState() != GameState.STARTING
                        || (cancelCondition != null && cancelCondition.getAsBoolean())) {
                    WaitTask.this.cancel();
                    return;
                }

                if (expChange) {
                    for (Player pls : Bukkit.getOnlinePlayers()) {
                        pls.setLevel(currentTimer);
                        pls.setExp(timer > 0 ? Math.max(0f, Math.min(1f, (float) currentTimer / (float) timer)) : 0f);
                    }
                }

                if (messages.containsKey(currentTimer)) {
                    Bukkit.broadcastMessage(Plugin.getPrefix() + messages.get(currentTimer));
                }

                if (titles.containsKey(currentTimer)) {
                    titles.get(currentTimer).sendAll();
                }

                if (sounds.containsKey(currentTimer)) {
                    sounds.get(currentTimer).run();
                }

                if (currentTimer <= 0) {
                    this.cancel();
                    resetExp();
                    if (WaitTask.this.onFinish != null) {
                        WaitTask.this.onFinish.run();
                    }
                    return;
                }

                currentTimer--;
            }
        }.runTaskTimer(Plugin.getInstance(), 0L, 20L);

        return this;
    }

    public void cancel() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        resetExp();
        if (this.onCancel != null) {
            this.onCancel.run();
        }
    }

    private void resetExp() {
        if (!expChange) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setLevel(0);
            player.setExp(0f);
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

    public WaitTask title(int timer, Title title) {
        this.titles.put(timer, title);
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

    public WaitTask cancelIf(BooleanSupplier condition) {
        this.cancelCondition = condition;
        return this;
    }
}