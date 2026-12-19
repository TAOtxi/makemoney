package cn.taotxi.Makemoney.module.MenuClick;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonParseException;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import cn.taotxi.Makemoney.Makemoney;
import cn.taotxi.Makemoney.gui.GuiUtil;
import cn.taotxi.Makemoney.util.MLogger;
import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.help.HelpMenu;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.ChestMenu;

public class MenuClick {
    public static final String MODULE_NAME = "menuclick";
    private static final HelpMenu HELP = HelpMenu.of(MODULE_NAME, "menuClick.help")
        .alias("click")
        .runEntry("config", "menuClick.help.config")
        .entry("run <task>", "menuClick.help.run")
        .build();
    public static final MLogger logger = new MLogger(MODULE_NAME);
    private static final Minecraft client = Minecraft.getInstance();
    private static final MenuClickConfig CONFIG = MenuClickConfig.getInstance();
    private static final Set<String> runningTasks = new HashSet<>();
    private static final String CONTROL_LISTENER = "control_listener";


    public static void initialize() {
        CONFIG.loadConfig();
        registCommand();
    }

    private static void runTask(String taskName) {
        if (runningTasks.contains(taskName)) {
            Message.clientSideMsg(T.tl("menuClick.isRunning.message", taskName));
            return;
        }

        var player = client.player;
        var level = client.level;
        if (player == null || level == null || client.gameMode == null) return;

        // 先校验整份动作列表。中途失败不能留下运行标记、监听器或已执行的前半段动作。
        Playback playback;
        try {
            MenuClickTask task = CONFIG.getTask(taskName);
            if (task == null) {
                Message.clientSideMsg(T.tl("menuClick.notFound.message", taskName));
                return;
            }
            if (task.actions == null || task.actions.isEmpty()) {
                Message.clientSideMsg(T.tl("menuClick.noAction.message", taskName));
                return;
            }
            playback = new Playback(task);
        } catch (IllegalArgumentException | JsonParseException e) {
            logger.warn("Invalid menu task '{}': {}", taskName, e.getMessage());
            Message.clientSideMsg(T.tl("menuClick.break.message", taskName));
            return;
        }

        if (!TaskUtil.hasTimeTask(CONTROL_LISTENER)) {
            TaskUtil.createTimeTask(CONTROL_LISTENER, () -> {
                if (client.player != player || client.level != level || client.gameMode == null || client.hasControlDown()) {
                    cancelAllTask();
                }
            }, 1);
        }

        TaskUtil.createTimeTask(playback.id, playback, () -> playback.nextDelay);
        runningTasks.add(taskName);
        Message.clientSideMsg(T.tl("menuClick.start.message", taskName));
    }

    private static final class Playback implements Runnable {
        private final String name;
        private final String id;
        private final List<TaskAction> actions;
        private final boolean loop;
        private final int defaultDelay;
        private int nextDelay;
        private int index;

        Playback(MenuClickTask task) {
            name = task.name;
            id = createTaskName(name);
            loop = task.isLoop;
            defaultDelay = task.delay;
            nextDelay = Math.max(1, task.startDelay);
            actions = new ArrayList<>(task.actions.size());
            for (int i = 0; i < task.actions.size(); i++) {
                actions.add(task.getAction(i));
            }
        }

        @Override
        public void run() {
            try {
                TaskAction action;
                do {
                    action = actions.get(index++);
                    if (!execute(action, name)) {
                        cancelTask(name);
                        return;
                    }
                } while (action.delay == 0 && index < actions.size());

                if (index == actions.size()) {
                    if (!loop) {
                        cancelTask(name);
                        Message.clientSideMsg(T.tl("menuClick.finish.message", name));
                        return;
                    }
                    // 全部动作都零延迟时也必须让出当前 tick，避免无限循环。
                    index = 0;
                }

                nextDelay = Math.max(1, action.delay == -1 ? defaultDelay : action.delay);
                TaskUtil.resetNextRunTick(id);
            } catch (RuntimeException e) {
                cancelTask(name);
                throw e;
            }
        }
    }

    private static boolean execute(TaskAction action, String taskName) {
        if (client.player == null || client.level == null || client.gameMode == null) return false;
        if (action.isClick()) {
            // 小菜单后面紧接着玩家背包，不能只按双箱的最大槽位校验。
            if (!(client.player.containerMenu instanceof ChestMenu chestMenu)
                    || action.slot >= chestMenu.getContainer().getContainerSize()) {
                Message.clientSideMsg(T.tl("menuClick.break.message", taskName));
                return false;
            }

            client.gameMode.handleContainerInput(
                chestMenu.containerId, 
                action.slot, 
                action.button, 
                action.clickType, 
                client.player
            );
        } else if (action.isCommand()) {
            Message.sendMessage(action.command);
        } else {
            // 返回 false 由调用方取消任务，不要在 tick 回调里抛异常
            logger.error("Unknown action in task: {}", taskName);
            return false;
        }
        return true;
    }

    private static String createTaskName(String name) {
        return MODULE_NAME + "_" + name;
    }

    private static void cancelTask(String name) {
        runningTasks.remove(name);
        TaskUtil.removeTimeTask(createTaskName(name));

        if (runningTasks.isEmpty()) {
            TaskUtil.removeTimeTask(CONTROL_LISTENER);
        }
    }

    private static void cancelAllTask() {
        for (String taskName : new ArrayList<>(runningTasks)) {
            cancelTask(taskName);
            if (client.player != null) {
                Message.clientSideMsg(T.tl("menuClick.cancel.message", taskName));
            }
        }
    }

    private static void registCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var cmd = dispatcher.register(ClientCommands.literal(MODULE_NAME)
                .executes(HELP::executeFirstPage)
                .then(HELP.helpCommand())
                .then(ClientCommands.literal("config")
                    .executes(context -> {
                        GuiUtil.openYaclScreen(Makemoney.MOD_ID, MODULE_NAME);
                        return 1;
                    }))
                .then(ClientCommands.literal("run")
                    .then(ClientCommands.argument("task", StringArgumentType.string())
                        .suggests(MenuClick::suggestTaskNames)
                        .executes(context -> {
                            String task = context.getArgument("task", String.class);
                            runTask(task);
                            return 1;
                        }))
                    )
            );
            
            dispatcher.register(ClientCommands.literal("click")
                    .executes(HELP::executeFirstPage)
                    .redirect(cmd));
        });
    }

    private static CompletableFuture<Suggestions> suggestTaskNames(
        CommandContext<FabricClientCommandSource> context,
        SuggestionsBuilder builder
    ) {
        List<String> taskNameList = CONFIG.getTaskNameList();
        for (String name : taskNameList) {
            builder.suggest(name);
        }
        return builder.buildFuture();
    }

}
