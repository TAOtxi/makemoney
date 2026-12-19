package cn.taotxi.Makemoney.module.AutoAFK;

import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonElement;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.help.HelpMenu;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public class AutoAttack {
    private static final HelpMenu HELP =
        HelpMenu.of(AutoAFK.MODULE_NAME + " attack", "autoAFK.autoAttack.help")
            .entry("on", "autoAFK.autoAttack.help.on")
            .entry("off", "autoAFK.autoAttack.help.off")
            .entry("interval <tick>", "autoAFK.autoAttack.help.interval")
            .runEntry("info", "autoAFK.autoAttack.help.info")
            .build();
    private static final AutoAFKConfig CONFIG = AutoAFKConfig.getInstance();
    private static final String AUTO_ATTACK_TASK = "autoAttack";
    private static final String AUTO_ATTACK_SHOW_INFO = "autoAttackShowInfo";
    private static final Minecraft client = Minecraft.getInstance();
    private static final Set<String> attackList = new HashSet<>();

    public static void initialize() {
        CONFIG.attackList.onChange(
            (oldValue, newValue) -> {
                attackList.clear();
                for (JsonElement el : newValue) {
                    if (el.isJsonPrimitive()) attackList.add(el.getAsString());
                }
            }
        );
        CONFIG.attackList.triggerConfigChange();

        CONFIG.autoAttackEnabled.onChange((oldValue, newValue) -> onConfigChange());
        CONFIG.showInfo.onChange((oldValue, newValue) -> onConfigChange());
        CONFIG.attackInterval.onChange((oldValue, newValue) -> resetInterval());
        onConfigChange();
    }

    static void resetInterval() {
        if (TaskUtil.hasTimeTask(AUTO_ATTACK_TASK)) {
            TaskUtil.resetNextRunTick(AUTO_ATTACK_TASK);
        }
    }

    private static void onConfigChange() {
        boolean enabled = CONFIG.autoAttackEnabled.getValue();
        if (!enabled) {
            TaskUtil.removeTimeTask(AUTO_ATTACK_TASK);
        } else if (!TaskUtil.hasTimeTask(AUTO_ATTACK_TASK)) {
            TaskUtil.createTimeTask(AUTO_ATTACK_TASK, AutoAttack::attack, AutoAttack::getAttackInterval, true);
        }

        if (!enabled || !CONFIG.showInfo.getValue()) {
            TaskUtil.removeTimeTask(AUTO_ATTACK_SHOW_INFO);
        } else if (!TaskUtil.hasTimeTask(AUTO_ATTACK_SHOW_INFO)) {
            TaskUtil.createTimeTask(AUTO_ATTACK_SHOW_INFO, AutoAttack::showInfo, 20, true);
        }
    }

    private static void showInfo() {
        if (client.player == null) return;
        float tps = calcServerTps.getTps();
        int interval = getAttackInterval();
        Message.actionBarMsg(T.tl("autoAFK.autoAttack.info.message", tps, interval));
    }

    private static void attack() {
        if (client.player == null || client.level == null || client.gameMode == null
                || !client.player.isAlive() || client.player.isSpectator()) return;
        if (!(client.crosshairPickEntity instanceof LivingEntity target)
                || !target.isAlive() || target == client.player || target.level() != client.level) return;
        if (CONFIG.attackMode.getValue() != attackList.contains(target.getType().toShortString())) return;

        ItemStack item = client.player.getItemInHand(InteractionHand.MAIN_HAND);
        if (
            !client.player.isCreative() &&
            !item.isEmpty() && 
            CONFIG.durabilityCheck.getValue() && 
            item.nextDamageWillBreak()
        ) {
            return;
        }

        client.gameMode.attack(client.player, target);
        client.player.swing(InteractionHand.MAIN_HAND);
    }

    private static int getAttackInterval() {
        int rawInterval = CONFIG.attackInterval.getValue();
        // 显示精度为 0.1，极低 TPS 舍入到 0 会使下次攻击推迟到 Integer.MAX_VALUE tick。
        float currentTps = Math.max(0.1f, calcServerTps.getTps());

        return Math.max(1, (int) (rawInterval / (currentTps / 20)));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> attackCommand() {
        return ClientCommands.literal("attack")
            .executes(HELP::executeFirstPage)
            .then(HELP.helpCommand())
            .then(ClientCommands.literal("on")
                .executes(context -> {
                    CONFIG.autoAttackEnabled.enable();
                    CONFIG.saveConfig();
                    context.getSource().sendFeedback(T.tl("autoAFK.autoAttack.enabled.message"));
                    return 1;
                }))
            .then(ClientCommands.literal("off")
                .executes(context -> {
                    CONFIG.autoAttackEnabled.disable();
                    CONFIG.saveConfig();
                    context.getSource().sendFeedback(T.tl("autoAFK.autoAttack.disabled.message"));
                    return 1;
                }))
            .then(ClientCommands.literal("interval")
                .then(ClientCommands.argument("interval", IntegerArgumentType.integer(1))
                .executes(context -> {
                    int interval = context.getArgument("interval", Integer.class);
                    CONFIG.attackInterval.setValue(interval);
                    CONFIG.saveConfig();
                    context.getSource().sendFeedback(T.tl("autoAFK.autoAttack.interval.message", interval));
                    return 1;
                })))
            .then(ClientCommands.literal("info")
                .executes(context -> {
                    float tps = calcServerTps.getTps();
                    int attackInterval = getAttackInterval();
                    context.getSource().sendFeedback(T.tl("autoAFK.autoAttack.info.message", tps, attackInterval));
                    return 1;
                }));
    }

}
