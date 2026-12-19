package cn.taotxi.Makemoney.util;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntSupplier;

import com.mojang.brigadier.context.CommandContext;

import cn.taotxi.Makemoney.Makemoney;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class TaskUtil {
    private static int ticker = 0;
    private static final Map<String, TimeTask> timeTasks = new LinkedHashMap<>();
    private static final Map<String, TickTask> tickTasks = new HashMap<>();
    private static TimeTask[] snapshot;

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
        registerCommand();
    }

    static void tick() {
        if (timeTasks.isEmpty()) return;
        ticker++;
        // 只在增删后重建快照。回调新增的任务从下一 tick 起参与调度。
        if (snapshot == null) {
            snapshot = timeTasks.values().toArray(TimeTask[]::new);
        }
        for (TimeTask task : snapshot) {
            // 本轮前面的回调可能已取消或替换同名任务。
            if (snapshot == null && timeTasks.get(task.getId()) != task) continue;
            try {
                task.tick(ticker);
            } catch (Exception e) {
                Makemoney.LOGGER.error("Time task '{}' threw an exception", task.getId(), e);
                if (timeTasks.remove(task.getId(), task)) {
                    snapshot = null;
                }
            }
        }
    }

    public static void createTimeTask(String id, Runnable callback, int interval) {
        createTimeTask(id, callback, interval, false);
    }

    public static void createTimeTask(String id, Runnable callback, IntSupplier intervalSupplier) {
        createTimeTask(id, callback, intervalSupplier, false);
    }

    public static void createTimeTask(String id, Runnable callback, int interval, boolean runImmediately) {
        createTimeTask(id, callback, () -> interval, runImmediately);
    }

    public static void createTimeTask(String id, Runnable callback, IntSupplier intervalSupplier, boolean runImmediately) {
        TimeTask task = new TimeTask(id, callback, intervalSupplier, ticker + intervalSupplier.getAsInt());
        createTimeTask(task, runImmediately);
    }

    public static void createTimeTask(TimeTask task) {
        createTimeTask(task, false);
    }

    public static void createTimeTask(TimeTask task, boolean runImmediately) {
        if (timeTasks.putIfAbsent(task.getId(), task) != null) {
            throw new IllegalArgumentException("Time task with id " + task.getId() + " already exists");
        }
        snapshot = null;

        if (runImmediately) {
            task.run();
        }
    }

    public static void createOnceTimeTask(String id, Runnable callback, int delay) {
        if (delay <= 0) {
            callback.run();
            return;
        }
        createTimeTask(id, () -> {
            // 回调可安全地安排下一次同名任务。
            removeTimeTask(id);
            callback.run();
        }, delay);
    }

    public static boolean hasTimeTask(String id) {
        return timeTasks.containsKey(id);
    }

    private static TimeTask requireTimeTask(String id) {
        TimeTask task = timeTasks.get(id);
        if (task == null) {
            throw new IllegalArgumentException("Time task with id " + id + " not found");
        }
        return task;
    }

    public static int getNextRunTick(String id) {
        return requireTimeTask(id).getNextRunTick();
    }

    public static Runnable getCallBack(String id) {
        return requireTimeTask(id).getCallback();
    }

    public static void resetNextRunTick(String id) {
        requireTimeTask(id).resetNextRunTick(ticker);
    }

    public static void updateTimeTask(String id, int interval) {
        requireTimeTask(id).updateTask(interval);
    }

    public static TimeTask removeTimeTask(String id) {
        TimeTask task = timeTasks.remove(id);
        if (task != null) snapshot = null;
        return task;
    }

    public static void createTickTask(String id, Runnable callback, int interval) {
        if (hasTickTask(id)) {
            throw new IllegalArgumentException("Tick task with id " + id + " already exists");
        }
        tickTasks.put(id, new TickTask(interval, callback));
    }

    public static boolean hasTickTask(String id) {
        return tickTasks.containsKey(id);
    }

    public static void updateTickTask(String id, int interval) {
        if (!hasTickTask(id)) {
            throw new IllegalArgumentException("Tick task with id " + id + " not found");
        }
        tickTasks.get(id).updateTask(interval);
    }

    public static TickTask removeTickTask(String id) {
        return tickTasks.remove(id);
    }

    public static void tickTask(String id) {
        if (!hasTickTask(id)) {
            throw new IllegalArgumentException("Tick task with id " + id + " not found");
        }
        tickTasks.get(id).tick();
    }

    public static int getTicker() {
        return ticker;
    }

    private static int listTimeTasks(CommandContext<FabricClientCommandSource> context) {
        context.getSource().sendFeedback(T.l("§7========== §6Task List§7 =========="));
        int count = 0;
        for (TimeTask task : timeTasks.values()) {
            context.getSource().sendFeedback(T.l("§7[§a" + task.getId() + "§7]"));
            context.getSource().sendFeedback(T.l(task.toString()));
            if (++count < timeTasks.size()) {
                context.getSource().sendFeedback(T.l());
            }
        }
        return 1;
    }

    private static void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("taskUtil")
                .then(ClientCommands.literal("list")
                    .executes(TaskUtil::listTimeTasks)));
        });
    }
}

class TimeTask {
    private final String id;
    private final Runnable callback;
    private int nextRunTick;
    private IntSupplier intervalSupplier;

    public TimeTask(String id, Runnable callback, int interval, int nextRunTick) {
        this.id = id;
        this.callback = callback;
        this.nextRunTick = nextRunTick;
        this.intervalSupplier = () -> interval;
    }

    public TimeTask(String id, Runnable callback, IntSupplier intervalSupplier, int nextRunTick) {
        this.id = id;
        this.callback = callback;
        this.intervalSupplier = intervalSupplier;
        this.nextRunTick = nextRunTick;
    }

    public void run() {
        callback.run();
    }

    public String toString() {
        return "§7NextRunTick: §e" + nextRunTick + 
                "  §7Interval: §e" + intervalSupplier.getAsInt();
    }

    public void setIntervalSupplier(IntSupplier intervalSupplier) {
        this.intervalSupplier = intervalSupplier;
    }

    public void resetNextRunTick(int ticker) {
        nextRunTick = ticker + intervalSupplier.getAsInt();
    }

    public boolean tick(int currentTick) {
        if (currentTick - nextRunTick >= 0) {
            nextRunTick = currentTick + intervalSupplier.getAsInt();
            callback.run();
            return true;
        }
        return false;
    }

    public void updateTask(int interval) {
        intervalSupplier = () -> interval;
    }

    public void updateTask(IntSupplier intervalSupplier) {
        this.intervalSupplier = intervalSupplier;
    }

    public int getNextRunTick() {
        return nextRunTick;
    }

    public boolean is(String id) {
        return this.id.equals(id);
    }

    public String getId() {
        return id;
    }

    public Runnable getCallback() {
        return callback;
    }
}

class TickTask {
    private int ticker;
    private final Runnable callback;
    private int interval;

    public TickTask(int interval, Runnable callback) {
        this.ticker = 0;
        this.callback = callback;
        this.interval = interval;
    }

    public void tick() {
        ticker++;
        if (ticker >= interval) {
            callback.run();
            ticker = 0;
        }
    }

    public void updateTask(int interval) {
        this.interval = interval;
    }
}
