package cn.taotxi.Makemoney.module.AutoAFK;

import java.util.ArrayList;
import java.util.List;

import cn.taotxi.Makemoney.gui.ConfigScreen;
import cn.taotxi.Makemoney.module.AutoAFK.AutoAFKConfig.PositionCheckItem;
import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.TaskUtil;
import net.minecraft.client.Minecraft;


public class PositionChecker {
    private static final AutoAFKConfig CONFIG = AutoAFKConfig.getInstance();
    private static final Minecraft client = Minecraft.getInstance();
    private static List<PositionCheckItem> positionCheckItems = List.of();
    private static final String CHECK_TASK_NAME = "position_check";


    public static void initialize() {
        CONFIG.positionCheckItems.onChange((oldValue, newValue) -> {
            List<PositionCheckItem> active = new ArrayList<>();
            for (int i = 0; i < newValue.size(); i++) {
                PositionCheckItem item = CONFIG.readPositionCheckItem(i);
                if (item != null && item.isEnabled() && !item.getCommand().isBlank()) active.add(item);
            }
            positionCheckItems = active;
            updateTask();
        });
        CONFIG.positionCheckEnabled.onChange((oldValue, newValue) -> updateTask());
        CONFIG.positionCheckInterval.onChange((oldValue, newValue) -> {
            if (TaskUtil.hasTimeTask(CHECK_TASK_NAME)) TaskUtil.resetNextRunTick(CHECK_TASK_NAME);
        });
        CONFIG.positionCheckItems.triggerConfigChange();
    }

    private static void updateTask() {
        if (!CONFIG.positionCheckEnabled.getValue() || positionCheckItems.isEmpty()) {
            TaskUtil.removeTimeTask(CHECK_TASK_NAME);
        } else if (!TaskUtil.hasTimeTask(CHECK_TASK_NAME)) {
            TaskUtil.createTimeTask(CHECK_TASK_NAME, PositionChecker::tick,
                () -> Math.max(1, CONFIG.positionCheckInterval.getValue()));
        }
    }

    private static void tick() {
        if (client.player == null || !client.player.isAlive() || client.level == null) {
            return;
        }

        if (ConfigScreen.isOpenYaclScreen()) {
            return;
        }

        double x = client.player.getX();
        double y = client.player.getY();
        double z = client.player.getZ();

        String world = client.level.dimension().identifier().toString();
        for (PositionCheckItem item : positionCheckItems) {
            if (!item.isInSameWorld(world)) {
                continue;
            }
            if (item.isInArea(x, y, z)) {
                Message.sendMessage(item.getCommand());
            }
        }
    }
}

