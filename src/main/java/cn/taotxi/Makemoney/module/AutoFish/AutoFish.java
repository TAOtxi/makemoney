package cn.taotxi.Makemoney.module.AutoFish;

import com.mojang.brigadier.arguments.IntegerArgumentType;

import cn.taotxi.Makemoney.Makemoney;
import cn.taotxi.Makemoney.gui.GuiUtil;
import cn.taotxi.Makemoney.util.MLogger;
import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.help.HelpMenu;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FluidState;

public class AutoFish {
    public static final String MODULE_NAME = "autofish";
    private static final HelpMenu HELP = HelpMenu.of(MODULE_NAME, MODULE_NAME + ".help")
        .alias("fish")
        .entry("on", MODULE_NAME + ".help.on")
        .entry("off", MODULE_NAME + ".help.off")
        .runEntry("config", MODULE_NAME + ".help.config")
        .entry("throwDelay <tick>", MODULE_NAME + ".help.throwDelay")
        .entry("randomDelay <on|off>", MODULE_NAME + ".help.randomDelay")
        .entry("rotation <on|off>", MODULE_NAME + ".help.rotation")
        .entry("debug <on|off>", MODULE_NAME + ".help.debug")
        .build();
    public static final MLogger logger = new MLogger(MODULE_NAME);
    private static final Minecraft client = Minecraft.getInstance();
    private static final AutoFishConfig CONFIG = AutoFishConfig.getInstance();
    public static final String FISHING_STATUS_CHECK_TASK_ID = "fishingStatusCheck";
    public static final String THROW_FISHING_ROD_TASK_ID = "throwFishingRod";
    private static int outOfWaterTime = 0;
    private static boolean hasRotation;
    private static float lastYaw;
    private static float lastPitch;
    private static final int checkInterval = 40;
    private static int bobberId = -1;
    private static int reeledBobberId = -1;

    private static void resetFishing() {
        TaskUtil.removeTimeTask(THROW_FISHING_ROD_TASK_ID);
        hasRotation = false;
        bobberId = -1;
        reeledBobberId = -1;
        outOfWaterTime = 0;
    }

    public static void initialize() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((mc, level) -> resetFishing());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> resetFishing());
        CONFIG.loadConfig();
        registerCommand();

        CONFIG.rotation.onChange((oldValue, newValue) -> {
            if (!newValue) hasRotation = false;
        });
        CONFIG.enabled.onChange((oldValue, newValue) -> {
            if (!newValue) {
                resetFishing();
                TaskUtil.removeTimeTask(FISHING_STATUS_CHECK_TASK_ID);
            } else if (!TaskUtil.hasTimeTask(FISHING_STATUS_CHECK_TASK_ID)) {
                TaskUtil.createTimeTask(FISHING_STATUS_CHECK_TASK_ID, AutoFish::fishingStatusCheck, checkInterval);
            }
        });
        CONFIG.enabled.triggerConfigChange();
    }

    // TODO: 优雅地保存配置文件
    private static void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var cmd = dispatcher.register(ClientCommands.literal("autofish")
                .executes(HELP::executeFirstPage)
                .then(HELP.helpCommand())
                .then(ClientCommands.literal("on")
                    .executes(context -> {
                        CONFIG.enabled.enable();
                        CONFIG.saveConfig();
                        context.getSource().sendFeedback(T.tl("autofish.enabled.message"));
                        return 1;
                    }))
                .then(ClientCommands.literal("off")
                    .executes(context -> {
                        CONFIG.enabled.disable();
                        CONFIG.saveConfig();
                        context.getSource().sendFeedback(T.tl("autofish.disabled.message"));
                        return 1;
                    }))
                .then(ClientCommands.literal("rotation")
                    .then(ClientCommands.literal("on")
                        .executes(context -> {
                            CONFIG.rotation.enable();
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autofish.rotation.enabled.message"));
                            return 1;
                        }))
                    .then(ClientCommands.literal("off")
                        .executes(context -> {
                            CONFIG.rotation.disable();
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autofish.rotation.disabled.message"));
                            return 1;
                        })))
                .then(ClientCommands.literal("randomDelay")
                    .then(ClientCommands.literal("on")
                        .executes(context -> {
                            CONFIG.randomDelay.enable();
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autofish.randomDelay.enabled.message"));
                            return 1;
                        }))
                    .then(ClientCommands.literal("off")
                        .executes(context -> {
                            CONFIG.randomDelay.disable();
                            CONFIG.saveConfig();
                            context.getSource().sendFeedback(T.tl("autofish.randomDelay.disabled.message"));
                            return 1;
                        })))
                .then(ClientCommands.literal("debug")
                    .then(ClientCommands.literal("on")
                        .executes(context -> {
                            logger.setDebug(true);
                            context.getSource().sendFeedback(T.l("[AutoFish] Debug mode enabled"));
                            return 1;
                        }))
                    .then(ClientCommands.literal("off")
                        .executes(context -> {
                            logger.setDebug(false);
                            context.getSource().sendFeedback(T.l("[AutoFish] Debug mode disabled"));
                            return 1;
                        })))
                .then(ClientCommands.literal("throwDelay")
                    .then(ClientCommands.argument("delay", IntegerArgumentType.integer(0))
                    .executes(context -> {
                        int delay = context.getArgument("delay", Integer.class);
                        CONFIG.throwDelay.setValue(delay);
                        CONFIG.saveConfig();
                        context.getSource().sendFeedback(T.tl("autofish.throwDelay.message", delay));

                        return 1;
                    })))
                .then(ClientCommands.literal("config")
                    .executes(context -> {
                        GuiUtil.openYaclScreen(Makemoney.MOD_ID, MODULE_NAME);
                        return 1;
                    }))
            );

            dispatcher.register(ClientCommands.literal("fish")
                .executes(HELP::executeFirstPage)
                .redirect(cmd)
            );
        });
    }

    private static void fishingStatusCheck() {
        if (client.player == null || !client.player.isAlive() || client.level == null || client.gameMode == null) {
            resetFishing();
            return;
        }
        InteractionHand hand = getFishingHand();
        if (hand == null) {
            resetFishing();
            return;
        }

        if (TaskUtil.hasTimeTask(THROW_FISHING_ROD_TASK_ID)) return;
        // 如服务器未接受收竿，允许同一鱼钩在下次咬钩时重试。
        reeledBobberId = -1;
        FishingHook bobber = client.player.fishing;

        if (bobber == null || bobber.isRemoved()) {
            // 旧鱼钩移除时可能清掉新钩的引用，缓存的实体 ID 也可能已被复用。
            Entity entity = bobberId == -1 ? null : client.level.getEntity(bobberId);
            if (entity instanceof FishingHook hook && !hook.isRemoved() && hook.getPlayerOwner() == client.player) {
                bobber = hook;
                client.player.fishing = bobber;
            } else {
                bobberId = -1;
                client.player.fishing = null;
                logger.info("Fishing bobber is null, throw rod");
                throwRod(hand);
                return;
            }
        }

        // 计算鱼钩不在水中的时间，超过 2*检查周期 tick则重新抛竿，这里是 2 * 40 tick，也就是4秒
        BlockPos blockPos = bobber.blockPosition();
        FluidState fluidState = client.level.getFluidState(blockPos);
        if (!fluidState.is(FluidTags.WATER)) {
            outOfWaterTime++;
        } else {
            outOfWaterTime = 0;
        }

        if (outOfWaterTime >= 2) {
            logger.info("Out of water for long time, throw rod");
            client.gameMode.useItem(client.player, hand);
            throwRod(hand);
        }
    }

    public static boolean throwRod(InteractionHand hand) {
        outOfWaterTime = 0;
        ItemStack fishingRod = client.player.getItemInHand(hand);

        if (fishingRod.getMaxDamage() - fishingRod.getDamageValue() <= 5) {
            Message.clientSideMsg(T.tl("autofish.warn.message"));
            CONFIG.enabled.disable();
            CONFIG.saveConfig();
            return false;
        };

        client.gameMode.useItem(client.player, hand);
        client.player.swing(hand);
        return true;
    }

    public static void initRotaion(Player player, InteractionHand interactionHand) {
        if (!hasRotation && player == client.player && CONFIG.enabled.getValue()
                && CONFIG.rotation.getValue() && getFishingHand() == interactionHand) {
            hasRotation = true;
            lastYaw = player.getYRot();
            lastPitch = player.getXRot();
        }
    }

    public static void onEntityAdd(ClientboundAddEntityPacket packet) {
        if (packet.getType() != EntityTypes.FISHING_BOBBER || client.level == null
                || client.player == null || !CONFIG.enabled.getValue()) return;
        if (client.level.getEntity(packet.getId()) instanceof FishingHook bobber && bobber.getPlayerOwner() == client.player) {
            // 延迟期间玩家已自行抛竿，不能再收走新钩。
            TaskUtil.removeTimeTask(THROW_FISHING_ROD_TASK_ID);
            bobberId = bobber.getId();
            reeledBobberId = -1;
            outOfWaterTime = 0;
        }
    }

    public static void onEntitySetData(ClientboundSetEntityDataPacket packet) {
        if (client.player == null || client.player.fishing == null
                || packet.id() != client.player.fishing.getId() || packet.id() == reeledBobberId
                || !CONFIG.enabled.getValue() || client.level == null || client.gameMode == null
                || !client.player.isAlive() || client.player.fishing.isRemoved()) return;

        for (DataValue<?> dataValue : packet.packedItems()) {
            // 26.2 鱼钩的 metadata 8 为挂住的实体，9 为咬钩状态。一次上钩可能收到多个更新。
            boolean biting = dataValue.id() == 9 && Boolean.TRUE.equals(dataValue.value());
            boolean hooked = dataValue.id() == 8 && dataValue.value() instanceof Integer id && id != 0;
            if (!biting && !hooked) continue;

            InteractionHand hand = getFishingHand();
            if (hand == null) return;
            logger.info("Catch a fish or hook in entity");
            reeledBobberId = packet.id();
            client.gameMode.useItem(client.player, hand);
            throwRodAfterDelay(biting);
            return;
        }
    }

    private static InteractionHand getFishingHand() {
        Item mainHandItem = client.player.getMainHandItem().getItem();
        if (mainHandItem == Items.FISHING_ROD) {
            return InteractionHand.MAIN_HAND;
        }
        Item offHandItem = client.player.getOffhandItem().getItem();
        if (offHandItem == Items.FISHING_ROD) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    private static void throwRodAfterDelay(boolean rotation) {
        TaskUtil.removeTimeTask(THROW_FISHING_ROD_TASK_ID);

        int throwDelay = CONFIG.throwDelay.getValue();
        if (CONFIG.randomDelay.getValue()) {
            int extraDelay = (int) (Math.random() * 20) + 1;
            throwDelay = (int) Math.min(Integer.MAX_VALUE, (long) throwDelay + extraDelay);
        }

        var player = client.player;
        TaskUtil.createOnceTimeTask(THROW_FISHING_ROD_TASK_ID, () -> {
            if (client.player != player || !player.isAlive() || client.level == null
                    || client.gameMode == null || !CONFIG.enabled.getValue()) return;
            InteractionHand hand = getFishingHand();
            if (hand == null) return;

            logger.info("Throw rod after delay");

            boolean success = throwRod(hand);
            if (!success) return;

            TaskUtil.resetNextRunTick(FISHING_STATUS_CHECK_TASK_ID);

            if (!CONFIG.rotation.getValue() || !rotation) {
                return;
            }

            if (!hasRotation) return;
            float yaw = player.getYRot();
            float pitch = player.getXRot();
            player.setYRot(lastYaw);
            player.setXRot(lastPitch);
            lastYaw = yaw;
            lastPitch = pitch;
        }, throwDelay);
    }
}
