package cn.taotxi.Makemoney.module.AutoDrop;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

import com.google.gson.JsonArray;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import cn.taotxi.Makemoney.gui.GuiUtil;
import cn.taotxi.Makemoney.util.MLogger;
import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.StringUtil;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.game.InventoryUtil;
import cn.taotxi.Makemoney.util.help.HelpMenu;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

// TODO: 添加在容器中也可以应用此功能的选项
public class AutoDrop {
    public static final String MODULE_NAME = "autodrop";
    private static final HelpMenu HELP = HelpMenu.of(MODULE_NAME, MODULE_NAME + ".help")
        .alias("ad")
        .entry("on", MODULE_NAME + ".help.on")
        .entry("off", MODULE_NAME + ".help.off")
        .runEntry("config", MODULE_NAME + ".help.config")
        .runEntry("reload", MODULE_NAME + ".help.reload")
        .entry("timeTrigger <on|off>", MODULE_NAME + ".help.timeTrigger")
        .entry("interval <tick>", MODULE_NAME + ".help.interval")
        .entry("itemTrigger <on|off>", MODULE_NAME + ".help.itemTrigger")
        .entry("containerTrigger <on|off>", MODULE_NAME + ".help.containerTrigger")
        .entry("ignore current", MODULE_NAME + ".help.ignoreCurrent")
        .entry("ignore set 9,10,11", MODULE_NAME + ".help.ignoreSet")
        .entry("ignore clear", MODULE_NAME + ".help.ignoreClear")
        .entry("test", MODULE_NAME + ".help.test")
        .entry("clean", MODULE_NAME + ".help.clean")
        .entry("debug <on|off>", MODULE_NAME + ".help.debug")
        .build();
    public static final MLogger LOGGER = new MLogger(MODULE_NAME);
    public static boolean enabled = false;
    private static Predicate<ItemStack> pickupFilter;
    private static final Minecraft client = Minecraft.getInstance();
    private static final AutoDropConfig CONFIG = AutoDropConfig.getInstance();
    private static final String TIME_TRIGGER_TASK_NAME = "autoDropTimeTrigger";
    private static final String SHOW_ATTENTION_MSG_TASK_NAME = "autoDropShowAttentionMsg";
    private static final String PICK_UP_DROP_TASK_NAME = "autoDropPickUpDrop";

    public static void initialize() {
        CONFIG.loadConfig();

        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((mc, level) -> {
            TaskUtil.removeTimeTask(PICK_UP_DROP_TASK_NAME);
            if (CONFIG.turnOffWhenChangeWorld.getValue()) {
                toggleSwitch(false);
            }
        });

        CONFIG.isShowAttentionMsg.onChange((oldValue, newValue) -> onConfigChange());
        CONFIG.isTimeTrigger.onChange((oldValue, newValue) -> onConfigChange());
        CONFIG.timeTriggerInterval.onChange((oldValue, newValue) -> {
            // 修改间隔后从当前 tick 开始重新计时，避免仍按旧间隔触发下一次清理。
            TaskUtil.removeTimeTask(TIME_TRIGGER_TASK_NAME);
            onConfigChange();
        });
        CONFIG.isPickUpItemTrigger.onChange((oldValue, newValue) -> {
            if (!newValue) TaskUtil.removeTimeTask(PICK_UP_DROP_TASK_NAME);
        });
        CONFIG.triggerItemId.onChange((oldValue, newValue) -> {
            TaskUtil.removeTimeTask(PICK_UP_DROP_TASK_NAME);
            pickupFilter = Dropper.compileTrigger(CONFIG.triggerItemId, true);
        });
        CONFIG.triggerItemId.triggerConfigChange();

        Dropper.initialize();
    }

    public static void toggleSwitch(boolean enable) {
        if (AutoDrop.enabled == enable) return;

        AutoDrop.enabled = enable;
        onConfigChange();
    }

    private static void onPickUpDrop() {
        if (TaskUtil.hasTimeTask(TIME_TRIGGER_TASK_NAME)) {
            TaskUtil.resetNextRunTick(TIME_TRIGGER_TASK_NAME);
        }

        TaskUtil.createOnceTimeTask(PICK_UP_DROP_TASK_NAME, Dropper::tryToDropItems, 4);
    }

    public static void onConfigChange() {
        if (!enabled) TaskUtil.removeTimeTask(PICK_UP_DROP_TASK_NAME);

        if (!enabled || !CONFIG.isShowAttentionMsg.getValue()) {
            TaskUtil.removeTimeTask(SHOW_ATTENTION_MSG_TASK_NAME);
        } else if (!TaskUtil.hasTimeTask(SHOW_ATTENTION_MSG_TASK_NAME)) {
            createShowAttentionMsgTask();
        }

        if (!enabled || !CONFIG.isTimeTrigger.getValue() || CONFIG.timeTriggerInterval.getValue() < 1) {
            TaskUtil.removeTimeTask(TIME_TRIGGER_TASK_NAME);
        } else if (!TaskUtil.hasTimeTask(TIME_TRIGGER_TASK_NAME)) {
            createTimeTriggerTask();
        }
    }

    private static void createShowAttentionMsgTask() {
        TaskUtil.createTimeTask(
            SHOW_ATTENTION_MSG_TASK_NAME, 
            AutoDrop::showAttentionMsg, 
            20
        );
    }

    private static void createTimeTriggerTask() {
        TaskUtil.createTimeTask(
            TIME_TRIGGER_TASK_NAME, 
            Dropper::tryToDropItems, 
            CONFIG.timeTriggerInterval::getValue
        );
    }

    private static void showAttentionMsg() {
        if (client.player == null) return;
        boolean isTimeTrigger = TaskUtil.hasTimeTask(TIME_TRIGGER_TASK_NAME);
        boolean isPickUpItemTrigger = CONFIG.isPickUpItemTrigger.getValue();
        boolean isDropWhenOpenContainer = CONFIG.dropWhenOpenContainer.getValue();

        String triggerItemId = CONFIG.triggerItemId.getValue();
        if (
            !isTimeTrigger && 
            (!isPickUpItemTrigger || triggerItemId.isEmpty()) && 
            !isDropWhenOpenContainer
        ) {
            return;
        }
        
        String reason = Dropper.pauseReason();
        if (reason != null) {
            Message.actionBarMsg(T.tl(reason));
            return;
        }
        MutableComponent showMessage = T.tl("autodrop.message.prefix");
        
        MutableComponent seperator = T.l(" | ").withStyle(ChatFormatting.GREEN);

        if (isTimeTrigger) {
            int pendingTick = TaskUtil.getNextRunTick(TIME_TRIGGER_TASK_NAME) - TaskUtil.getTicker();
            int pendingSeconds = pendingTick / 20;
            showMessage.append(T.tl("autodrop.message.attention.timeTrigger", pendingSeconds));
        }

        if (isPickUpItemTrigger && !triggerItemId.isEmpty()) {
            if (isTimeTrigger) {
                showMessage.append(seperator);
            }
            if (triggerItemId.equals("*")) {
                showMessage.append(T.tl("autodrop.message.attention.pickUpItemTrigger"));
            } else {
                showMessage.append(T.tl("autodrop.message.attention.pickUpItemTriggerWithItem", triggerItemId));
            }
        }

        if (isDropWhenOpenContainer) {
            if (
                isTimeTrigger ||
                (isPickUpItemTrigger && !triggerItemId.isEmpty())
            ) {
                showMessage.append(seperator);
            }
            showMessage.append(T.tl("autodrop.message.attention.dropWhenOpenContainer"));
        }

        Message.actionBarMsg(showMessage);
    }

    public static void onTakeItemEntity(ItemEntity itemEntity) {
        if (!enabled || !CONFIG.isPickUpItemTrigger.getValue()) return;
        if (TaskUtil.hasTimeTask(PICK_UP_DROP_TASK_NAME)) return;
        if (pickupFilter.test(itemEntity.getItem())) onPickUpDrop();
    }

    public static void registerCommand(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandBuildContext registryAccess) {
        var command = dispatcher.register(ClientCommands.literal(MODULE_NAME).executes(HELP::executeFirstPage)
                .then(HELP.helpCommand())
                .then(ClientCommands.literal("reload").executes(AutoDrop::reloadConfig))
                .then(ClientCommands.literal("config").executes(AutoDrop::openConfigGui))
                .then(ClientCommands.literal("test").executes(AutoDrop::test))
                .then(ClientCommands.literal("clean").executes(AutoDrop::cleanInventory))
                .then(ClientCommands.literal("on")
                    .executes(context -> toggleAutoDrop(context, true)))
                .then(ClientCommands.literal("off")
                    .executes(context -> toggleAutoDrop(context, false)))
                .then(ClientCommands.literal("ignore")
                    .then(ClientCommands.literal("clear")
                        .executes(AutoDrop::resetIgnoreSlots))
                    .then(ClientCommands.literal("set")
                        .then(ClientCommands.argument("slots", StringArgumentType.greedyString())
                            .suggests(AutoDrop::suggestIgnoreSlots)
                            .executes(AutoDrop::setIgnoreSlots)))
                    .then(ClientCommands.literal("current")
                        .executes(AutoDrop::ignoreNotEmptySlots))
                )
                .then(ClientCommands.literal("interval")
                    .then(ClientCommands.argument("interval", IntegerArgumentType.integer(1))
                        .executes(AutoDrop::setTimeTriggerInterval)))
                .then(ClientCommands.literal("debug")
                    .then(ClientCommands.literal("on")
                        .executes(context -> setDebug(context, true)))
                    .then(ClientCommands.literal("off")
                        .executes(context -> setDebug(context, false))))
                .then(ClientCommands.literal("itemTrigger")
                    .then(ClientCommands.literal("on")
                        .executes(context -> setItemTrigger(context, true)))
                    .then(ClientCommands.literal("off")
                        .executes(context -> setItemTrigger(context, false))))
                .then(ClientCommands.literal("timeTrigger")
                    .then(ClientCommands.literal("on")
                        .executes(context -> setTimeTrigger(context, true)))
                    .then(ClientCommands.literal("off")
                        .executes(context -> setTimeTrigger(context, false))))
                .then(ClientCommands.literal("containerTrigger")
                    .then(ClientCommands.literal("on")
                        .executes(context -> setDropWhenOpenContainer(context, true)))
                    .then(ClientCommands.literal("off")
                        .executes(context -> setDropWhenOpenContainer(context, false))))
            );

        dispatcher.register(ClientCommands.literal("ad")
                .executes(HELP::executeFirstPage)
                .redirect(command));
    }

    private static int test(CommandContext<FabricClientCommandSource> context) {
        String reason = Dropper.pauseReason();
        if (reason != null) {
            context.getSource().sendError(T.tl(reason));
            return 0;
        }
        if (!canCleanInventory(context.getSource())) return 0;

        if (TaskUtil.hasTimeTask(TIME_TRIGGER_TASK_NAME)) {
            TaskUtil.resetNextRunTick(TIME_TRIGGER_TASK_NAME);
        }
        Dropper.drop();
        return 1;
    }

    private static int setDebug(CommandContext<FabricClientCommandSource> context, boolean debug) {
        LOGGER.setDebug(debug);
        context.getSource().sendFeedback(
            debug ? 
                T.tl("autodrop.debug.enabled.message") : 
                T.tl("autodrop.debug.disabled.message")
        );
        return 1;
    }

    private static int reloadConfig(CommandContext<FabricClientCommandSource> context) {
        CONFIG.reloadConfig();
        onConfigChange();
        context.getSource().sendFeedback(T.tl("autodrop.reload.message"));
        return 1;
    }

    private static int toggleAutoDrop(CommandContext<FabricClientCommandSource> context, boolean enable) {
        context.getSource().sendFeedback(
            enable ? 
                T.tl("autodrop.enabled.message") : 
                T.tl("autodrop.disabled.message")
        );
        toggleSwitch(enable);
        if (enable) {
            String reason = Dropper.pauseReason();
            if (reason != null) context.getSource().sendFeedback(T.tl(reason));
        }
        return 1;
    }

    private static boolean canCleanInventory(FabricClientCommandSource source) {
        LocalPlayer player = source.getPlayer();
        if (Dropper.canInteract(player) && !player.hasContainerOpen()) return true;
        source.sendError(T.tl("autodrop.paused.inventory"));
        return false;
    }

    private static int cleanInventory(CommandContext<FabricClientCommandSource> context) {
        // clean 明确要求清空背包，不应用白名单和忽略槽位。
        if (!canCleanInventory(context.getSource())) return 0;
        LocalPlayer player = context.getSource().getPlayer();

        InventoryMenu inventoryMenu = player.inventoryMenu;
        for (int i = InventoryMenu.INV_SLOT_START; i < InventoryMenu.USE_ROW_SLOT_END; i++) {

            ItemStack item = inventoryMenu.getSlot(i).getItem();
            if (item.isEmpty()) continue;
            client.gameMode.handleContainerInput(
                inventoryMenu.containerId, i, 1, ContainerInput.THROW, player
            );
        };
        return 1;
    }

    private static int setTimeTrigger(CommandContext<FabricClientCommandSource> context, boolean enable) {
        CONFIG.isTimeTrigger.setValue(enable);
        CONFIG.saveConfig();
        context.getSource().sendFeedback(
            enable ? 
                T.tl("autodrop.timeTrigger.enabled.message") : 
                T.tl("autodrop.timeTrigger.disabled.message")
        );
        return 1;
    }

    private static int setItemTrigger(CommandContext<FabricClientCommandSource> context, boolean enable) {
        CONFIG.isPickUpItemTrigger.setValue(enable);
        CONFIG.saveConfig();
        context.getSource().sendFeedback(
            enable ? 
                T.tl("autodrop.itemTrigger.enabled.message") : 
                T.tl("autodrop.itemTrigger.disabled.message")
        );
        return 1;
    }

    private static int setDropWhenOpenContainer(CommandContext<FabricClientCommandSource> context, boolean enable) {
        CONFIG.dropWhenOpenContainer.setValue(enable);
        CONFIG.saveConfig();
        context.getSource().sendFeedback(
            enable ? 
                T.tl("autodrop.dropWhenOpenContainer.enabled.message") : 
                T.tl("autodrop.dropWhenOpenContainer.disabled.message")
        );
        return 1;
    }

    private static int openConfigGui(CommandContext<FabricClientCommandSource> context) {
        GuiUtil.openYaclScreen(MODULE_NAME);
        return 1;
    }

    private static int setTimeTriggerInterval(CommandContext<FabricClientCommandSource> context) {
        int interval = context.getArgument("interval", Integer.class);
        CONFIG.timeTriggerInterval.setValue(interval);
        CONFIG.saveConfig();
        context.getSource().sendFeedback(T.tl("autodrop.timeTriggerInterval.message", interval));
        return 1;
    }

    private static int ignoreNotEmptySlots(CommandContext<FabricClientCommandSource> context) {
        List<Integer> slots = InventoryUtil.getInventoryNotEmptySlots();
        CONFIG.ignoreSlots.setValue(slots);
        CONFIG.saveConfig();
        String slotsStr = slots.toString();
        context.getSource().sendFeedback(T.tl("autodrop.ignore.current.message", slotsStr));
        return 1;
    }

    private static int resetIgnoreSlots(CommandContext<FabricClientCommandSource> context) {
        CONFIG.ignoreSlots.resetValue();
        CONFIG.saveConfig();
        context.getSource().sendFeedback(T.tl("autodrop.ignore.reset.message"));
        return 1;
    }

    /** 把当前的忽略槽位作为补全项给出，方便玩家在现有基础上增删 */
    private static CompletableFuture<Suggestions> suggestIgnoreSlots(
            CommandContext<FabricClientCommandSource> context, SuggestionsBuilder builder) {
        JsonArray current = CONFIG.ignoreSlots.getValue();
        if (!current.isEmpty()) {
            builder.suggest(StringUtil.join(current.asList(), ","));
        }
        return builder.buildFuture();
    }

    static List<Integer> parseIgnoreSlots(String value) {
        List<Integer> slots = StringUtil.strToIntList(value).stream()
            .filter(slot -> slot >= InventoryMenu.INV_SLOT_START && slot < InventoryMenu.USE_ROW_SLOT_END)
            .distinct()
            .sorted()
            .toList();
        // 仅显式清空允许移除全部保护槽位，输错一串槽号时保留原有配置。
        if (slots.isEmpty() && !value.isBlank()) throw new NumberFormatException(value);
        return slots;
    }

    private static int setIgnoreSlots(CommandContext<FabricClientCommandSource> context) {
        String value = context.getArgument("slots", String.class);

        List<Integer> slots;
        try {
            slots = parseIgnoreSlots(value);
        } catch (NumberFormatException e) {
            context.getSource().sendError(T.tl("autodrop.ignore.invalid.message", value));
            return 0;
        }

        CONFIG.ignoreSlots.setValue(slots);
        CONFIG.saveConfig();
        String slotsStr = slots.toString();
        context.getSource().sendFeedback(T.tl("autodrop.ignore.current.message", slotsStr));
        return 1;
    }
}
