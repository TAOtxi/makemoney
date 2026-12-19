package cn.taotxi.Makemoney.module.NineteenWorld;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import cn.taotxi.Makemoney.Makemoney;
import cn.taotxi.Makemoney.gui.GuiUtil;
import cn.taotxi.Makemoney.util.StringUtil;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.game.GameUtil;
import cn.taotxi.Makemoney.util.help.HelpMenu;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class AutoRide {
    public static final String MODULE_NAME = "autoride";
    private static final HelpMenu HELP = HelpMenu.of(MODULE_NAME, MODULE_NAME + ".help")
        .alias("ar")
        .entry("on", MODULE_NAME + ".help.on")
        .entry("off", MODULE_NAME + ".help.off")
        .runEntry("config", MODULE_NAME + ".help.config")
        .entry("target <player>", MODULE_NAME + ".help.target")
        .entry("interval <tick>", MODULE_NAME + ".help.interval")
        .entry("smoothHead <on|off>", MODULE_NAME + ".help.smoothHead")
        .entry("reset", MODULE_NAME + ".help.reset")
        .build();
    private static final Minecraft client = Minecraft.getInstance();
    private static final NineteenWorldConfig CONFIG = NineteenWorldConfig.getInstance();
    private static final String AUTORIDE_RUN_TASK = "autoRideRunTask";
    private static final String AUTORIDE_SHAKE_OFF_PLAYER_TASK = "autoRideShakeOffPlayerTask";
    private static final int SHAKE_OFF_PLAYER_INTERVAL = 5;
    private static String targetPlayer = "";

    public static void initialize() {
        registerCommand();
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((mc, level) ->
            TaskUtil.removeTimeTask(AUTORIDE_SHAKE_OFF_PLAYER_TASK));

        CONFIG.autoRideRunInterval.onChange(
            (oldValue, newValue) -> {
                if (TaskUtil.hasTimeTask(AUTORIDE_RUN_TASK)) {
                    TaskUtil.resetNextRunTick(AUTORIDE_RUN_TASK);
                }
            }
        );

        CONFIG.autoRideTargetPlayer.onChange(
            (oldValue, newValue) -> {
                targetPlayer = newValue;
            }
        );
        CONFIG.autoRideTargetPlayer.triggerConfigChange();

        CONFIG.autoRideEnableShakeOffPlayer.onChange((oldValue, newValue) ->
            updateShakeOff(newValue && client.player != null && client.player.isVehicle()));
        CONFIG.autoRideEnableShakeOffPlayer.triggerConfigChange();
    }

    public static boolean isEnabled() {
        return TaskUtil.hasTimeTask(AUTORIDE_RUN_TASK);
    }

    public static void setEnabled(boolean enabled) {
        if (isEnabled() == enabled) return;

        if (enabled) {
            TaskUtil.createTimeTask(AUTORIDE_RUN_TASK, AutoRide::tick, () -> Math.max(1, CONFIG.autoRideRunInterval.getValue()));
        } else {
            TaskUtil.removeTimeTask(AUTORIDE_RUN_TASK);
        }
    }

    private static void tick() {
        LocalPlayer player = client.player;
        if (player == null || !player.isAlive() || client.level == null || client.gameMode == null) return;

        if (player.isCrouching()) return;
        if (player.getVehicle() != null) return;

        if (!player.getMainHandItem().isEmpty()) return;
        if (client.level.players().size() < 2) return;

        Player target = findTargetPlayer();
        if (target == null) return;

        rideTargetPlayer(target);
    }

    private static void updateShakeOff(boolean hasPassengers) {
        if (!hasPassengers) {
            TaskUtil.removeTimeTask(AUTORIDE_SHAKE_OFF_PLAYER_TASK);
            return;
        }

        // 首次收到骑乘包就尝试，玩家正在潜行、飞行时保留重试，乘客离开后即停。
        if (!TaskUtil.hasTimeTask(AUTORIDE_SHAKE_OFF_PLAYER_TASK)) {
            TaskUtil.createTimeTask(AUTORIDE_SHAKE_OFF_PLAYER_TASK, () -> {
                if (client.player == null || !client.player.isVehicle()) {
                    TaskUtil.removeTimeTask(AUTORIDE_SHAKE_OFF_PLAYER_TASK);
                    return;
                }
                shakeOffPlayer();
            }, SHAKE_OFF_PLAYER_INTERVAL);
        }
        shakeOffPlayer();
    }

    private static void shakeOffPlayer() {
        LocalPlayer player = client.player;
        if (player == null || !player.isAlive() || client.level == null) return;
        
        if (player.isCrouching()) return;
        if (player.getVehicle() != null) return;
        
        if (player.getAbilities().flying) return;   // 飞行状态下无法潜行

        // TODO: 找到比较优雅让玩家潜行的方法
        Input input = player.input.keyPresses;
        if (input.shift()) return;
        Input shiftInput = new Input(
            input.forward(), input.backward(), input.left(), input.right(),
            input.jump(), true, input.sprint()
        );
        player.connection.send(new ServerboundPlayerInputPacket(shiftInput));
        player.connection.send(new ServerboundPlayerInputPacket(input));
    }

    public static void onEntityRidePlayer(ClientboundSetPassengersPacket packet) {
        if (client.player == null || packet.getVehicle() != client.player.getId()) return;
        if (!CONFIG.autoRideEnableShakeOffPlayer.getValue()) return;
        // 注入点在 vanilla 更新本地乘客列表之前，此时以包内数据为准。
        updateShakeOff(packet.getPassengers().length > 0);
    }

    private static Player findTargetPlayer() {
        LocalPlayer player = client.player;
        double range = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) * 1.5;
        double bestDistance = range * range;
        Player nearest = null;
        for (Player candidate : client.level.players()) {
            if (candidate == player || !candidate.isAlive()) continue;
            double distance = candidate.distanceToSqr(player);
            if (distance >= bestDistance) continue;

            String name = candidate.getPlainTextName();
            if (targetPlayer.isEmpty()) {
                // 仅检查更近的候选人，沿用合法名称过滤，并按 UUID 排除已从在线列表移除的 NPC。
                if (!StringUtil.isValidName(name) || player.connection.getPlayerInfo(candidate.getUUID()) == null) continue;
            } else if (!name.equals(targetPlayer)) {
                continue;
            }
            bestDistance = distance;
            nearest = candidate;
        }
        return nearest;
    }

    private static void rideTargetPlayer(Player playerCow) {
        client.gameMode.interact(client.player, playerCow, 
                new EntityHitResult(playerCow), InteractionHand.MAIN_HAND);
        client.gameMode.interact(client.player, playerCow, 
                new EntityHitResult(playerCow), InteractionHand.OFF_HAND);
    }

    public static void resetConfig() {
        CONFIG.autoRideTargetPlayer.resetValue();
        CONFIG.autoRideRunInterval.resetValue();
        CONFIG.autoRideEnableShakeOffPlayer.resetValue();
        setEnabled(false);
        CONFIG.saveConfig();
    }

    // TODO: BUG: 插入的变量颜色是白色，即使设置为§e也无效。
    private static void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var command = dispatcher.register(ClientCommands.literal("autoride")
                .executes(HELP::executeFirstPage)
                .then(HELP.helpCommand())
                .then(ClientCommands.literal("target")
                    .then(ClientCommands.argument("player", StringArgumentType.string())
                        .suggests((context, builder) -> suggestPlayerNames(context, builder))
                        .executes(context -> {
                            String target = context.getArgument("player", String.class);
                            CONFIG.autoRideTargetPlayer.setValue(target);
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autoride.target.message", target));
                            return 1;
                        })))
                .then(ClientCommands.literal("interval")
                    .then(ClientCommands.argument("interval", IntegerArgumentType.integer(1))
                        .executes(context -> {
                            int interval = context.getArgument("interval", Integer.class);
                            CONFIG.autoRideRunInterval.setValue(interval);
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autoride.interval.message", interval));
                            return 1;
                        })))
                .then(ClientCommands.literal("reset").executes(context -> {
                    resetConfig();
                    context.getSource().sendFeedback(T.tl("autoride.reset.message"));
                    return 1;
                }))
                .then(ClientCommands.literal("smoothHead")
                    .then(ClientCommands.literal("on")
                        .executes(context -> {
                            CONFIG.autoRideEnableShakeOffPlayer.enable();
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autoride.enableShakeOffPlayer.message", true));
                            return 1;
                        }))
                    .then(ClientCommands.literal("off")
                        .executes(context -> {
                            CONFIG.autoRideEnableShakeOffPlayer.disable();
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autoride.enableShakeOffPlayer.message", false));
                            return 1;
                        }))
                )
                .then(ClientCommands.literal("on").executes(context -> {
                    setEnabled(true);
                    context.getSource().sendFeedback(T.tl("autoride.enabled.message"));
                    return 1;
                }))
                .then(ClientCommands.literal("off").executes(context -> {
                    setEnabled(false);
                    context.getSource().sendFeedback(T.tl("autoride.disabled.message"));
                    return 1;
                }))
                .then(ClientCommands.literal("config").executes(context -> {
                    GuiUtil.openYaclScreen(Makemoney.MOD_ID, MODULE_NAME);
                    return 1;
                }))
            );

            dispatcher.register(ClientCommands.literal("ar")
                    .executes(HELP::executeFirstPage)
                    .redirect(command));
        });

    }

    private static CompletableFuture<Suggestions> suggestPlayerNames(
        CommandContext<FabricClientCommandSource> context,
        SuggestionsBuilder builder
    ) {
        List<String> playerNameList = GameUtil.getOnlinePlayerNames();
        for (String name : playerNameList) {
            builder.suggest(name);
        }
        return builder.buildFuture();
    }
}
