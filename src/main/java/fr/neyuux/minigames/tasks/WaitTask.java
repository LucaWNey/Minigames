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

    @Getter
    @Setter
    private int timer;

    @Getter
    @Setter
    private int currentTimer;

    private Runnable onCancel;

    private final Runnable onFinish;

    private final GameManager gameManager;

    private boolean expChange;

    private Map<Integer, String> messages = new HashMap<>();

    private Map<Integer, Title> titles = new HashMap<>();

    private final Map<Integer, Runnable> sounds = new HashMap<>();

    private BooleanSupplier cancelCondition;


    private BukkitTask task;

    public WaitTask(int timer, Runnable onFinish) {
        this.timer = timer;
        this.gameManager = Plugin.getInstance().getGameManager();
        this.onFinish = onFinish;

        this.currentTimer = timer;
    }

    public BukkitTask start() {
        this.task = new BukkitRunnable() {
            @Override
            public void run() {

                if (gameManager.getPlayingPlayers().size() + gameManager.getSpectators().size() != Bukkit.getOnlinePlayers().size()) {
                    this.cancel();
                    WaitTask.this.onCancel.run();
                    return;
                }

                if (gameManager.getCurrentState() != GameState.STARTING) {
                    this.cancel();
                    WaitTask.this.onCancel.run();
                    return;
                }

                if (expChange) {
                    for (Player pls : Bukkit.getOnlinePlayers()) {
                        pls.setLevel(Math.toIntExact(currentTimer));
                        pls.setExp((float) currentTimer / (float)timer);
                    }
                }


                if (messages.containsKey(currentTimer)) {
                    Bukkit.broadcastMessage(Plugin.getPrefix() + messages.get(currentTimer));
                }

                if (titles.containsKey(currentTimer)) {
                    titles.get(currentTimer).sendAll();
                }

                if (currentTimer == 0) {
                    this.cancel();
                    WaitTask.this.onFinish.run();
                }

                currentTimer--;
            }
        }.runTaskTimer(Plugin.getInstance(), 0, this.timer * 20L);

        return this.task;
    }

    public void cancel() {
        this.task.cancel();
        this.onCancel.run();
    }


    public WaitTask onCancel(Runnable onCancel) {
        this.onCancel = () -> {
            if (expChange) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.setLevel(0);
                    player.setExp(0);
                }
            }
            onCancel.run();
        };
        return this;
    }

    public WaitTask messages(IntFunction<String> formatter, int... timers) {
        for (int timer : timers) {
            this.messages.put(timer, formatter.apply(timer));
        }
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
        for (int timer : timers) {
            this.titles.put(timer, formatter.apply(timer));
        }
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
