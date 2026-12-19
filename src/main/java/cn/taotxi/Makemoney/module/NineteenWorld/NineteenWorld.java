package cn.taotxi.Makemoney.module.NineteenWorld;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import cn.taotxi.Makemoney.module.Task.DropItemInShulkerBox;
import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.TaskUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.HitResult;

public class NineteenWorld {
    private static final Minecraft client = Minecraft.getInstance();
    private static final NineteenWorldConfig CONFIG = NineteenWorldConfig.getInstance();
    private static final String RESTORE_INPUT_TASK = "restoreShulkerBoxInput";
    public static final String MODULE_NAME = "nineteenworld";

    public static void initialize() {
        NineteenWorldConfig.getInstance().loadConfig();
        AutoRide.initialize();
        TabListSort.initialize();
        IgnoreMessage.initialize();
    }

    public static void onUseItem(InteractionHand interactionHand) {
        LocalPlayer player = client.player;
        if (
            !CONFIG.rightClickOpenShulkerBoxEnabled.getValue() ||
            player == null || client.level == null || !player.isAlive() ||
            client.hitResult == null ||
            client.hitResult.getType() == HitResult.Type.BLOCK
        ) {
            return;
        }
        if (!player.getItemInHand(interactionHand).is(ItemTags.SHULKER_BOXES)) return;
        // 清盒任务已自行模拟和恢复潜行。同 tick 连续使用时也只需恢复一次。
        if (TaskUtil.hasTimeTask(DropItemInShulkerBox.TASK_NAME) || TaskUtil.hasTimeTask(RESTORE_INPUT_TASK)) return;

        Input input = player.input.keyPresses;
        if (player.isCrouching() || input.shift()) return;
        Input shiftInput = new Input(
            input.forward(), input.backward(), input.left(), input.right(),
            input.jump(), true, input.sprint()
        );
        player.connection.send(new ServerboundPlayerInputPacket(shiftInput));

        // 原版仅在按键变化后同步输入。等使用物品包发出后，还原此刻的真实按键。
        var level = client.level;
        TaskUtil.createOnceTimeTask(RESTORE_INPUT_TASK, () -> {
            if (client.player != player || client.level != level) return;
            player.connection.send(new ServerboundPlayerInputPacket(player.input.keyPresses));
        }, 1);
    }

    public static void onPlayerDeath(int playerId, CallbackInfo ci) {
        if (
            client.player != null && client.level != null && client.player.getId() == playerId &&
            client.player.shouldShowDeathScreen() &&
            CONFIG.autorespawnEnabled.getValue()
        ) {
            client.player.respawn();
            ci.cancel();
        }
    }

    public static void onPlayerRespawn() {
        if (
            client.player != null && client.level != null &&
            CONFIG.runCommandWhenRespawn.getValue() &&
            !CONFIG.commandWhenRespawnToRun.isEmpty()
        ) {
            Message.sendMessage(CONFIG.commandWhenRespawnToRun.getValue());
        }
    }
}
