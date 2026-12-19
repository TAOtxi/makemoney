package cn.taotxi.Makemoney.module.Task;

import com.mojang.brigadier.context.CommandContext;

import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.TaskUtil;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

public class DropItemInShulkerBox implements Runnable {
    private static final Minecraft client = Minecraft.getInstance();
    public static final String TASK_NAME = "dropAllItemFromShulkerBox";
    private static final int TIMEOUT_TICKS = 100;

    private final LocalPlayer player = client.player;
    private final ClientLevel level = client.level;
    private ItemStack pendingBox;
    private int handSlot;
    private int startedAt;
    private boolean waitingForEmpty;

    public static int enable(CommandContext<FabricClientCommandSource> context) {
        if (!TaskUtil.hasTimeTask(TASK_NAME)) {
            TaskUtil.createTimeTask(TASK_NAME, new DropItemInShulkerBox(), 2);
        }
        Message.actionBarMsg(T.tl("task.dropItemInShulkerBox.on"));
        return 1;
    }

    public static int disable(CommandContext<FabricClientCommandSource> context) {
        cancel();
        return 1;
    }

    private static void cancel() {
        TaskUtil.removeTimeTask(TASK_NAME);
        if (client.player != null) {
            Message.actionBarMsg(T.tl("task.dropItemInShulkerBox.off"));
        }
    }

    private boolean isCurrentPlayer() {
        return player != null && player == client.player && level != null && level == client.level
            && client.gameMode != null && player.isAlive();
    }

    public static boolean onOpenContainer() {
        if (!TaskUtil.hasTimeTask(TASK_NAME)
                || !(TaskUtil.getCallBack(TASK_NAME) instanceof DropItemInShulkerBox task)
                || task.pendingBox == null || task.waitingForEmpty) return false;

        if (!task.isCurrentPlayer() || !(task.player.containerMenu instanceof ShulkerBoxMenu menu)) {
            cancel();
            return false;
        }

        task.emptyBox(menu);
        return true;
    }

    private void emptyBox(ShulkerBoxMenu menu) {
        // 服务端没有提供盒子与菜单的关联 ID，先核对主手和所有槽位，避免误清空手动打开的容器。
        int size = ShulkerBoxBlockEntity.CONTAINER_SIZE;
        if (!isExpectedHand() || !menu.getCarried().isEmpty()
                || !ItemStack.matches(pendingBox, player.getMainHandItem())
                || !ItemContainerContents.fromItems(menu.getItems().subList(0, size))
                    .equals(pendingBox.get(DataComponents.CONTAINER))) {
            cancel();
            return;
        }

        waitingForEmpty = true;
        startedAt = TaskUtil.getTicker();
        for (int i = 0; i < size; i++) {
            if (!menu.getSlot(i).getItem().isEmpty()) {
                client.gameMode.handleContainerInput(menu.containerId, i, 1, ContainerInput.THROW, player);
            }
        }
        player.closeContainer();
    }

    private boolean isExpectedHand() {
        return player.getInventory().getSelectedSlot() == handSlot
            && TaskUtil.getTicker() - startedAt < TIMEOUT_TICKS;
    }

    @Override
    public void run() {
        if (!isCurrentPlayer() || !player.containerMenu.getCarried().isEmpty()) {
            cancel();
            return;
        }

        if (pendingBox != null) {
            if (!isExpectedHand() || (player.hasContainerOpen()
                    && (waitingForEmpty || !(player.containerMenu instanceof ShulkerBoxMenu)))) {
                cancel();
                return;
            }
            if (waitingForEmpty) {
                tryDropEmptyBox();
            }
            return;
        }

        // 始终使用玩家背包槽号，绝不关闭或扫描用户正在操作的其他菜单。
        if (player.hasContainerOpen()) {
            cancel();
            return;
        }
        for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
            ItemStack item = player.inventoryMenu.getSlot(slot).getItem();
            if (!item.is(ItemTags.SHULKER_BOXES) || !hasContents(item)) continue;
            pendingBox = item.copy();
            startedAt = TaskUtil.getTicker();
            handSlot = player.getInventory().getSelectedSlot();
            if (slot != InventoryMenu.USE_ROW_SLOT_START + handSlot) {
                client.gameMode.handleContainerInput(player.inventoryMenu.containerId, slot, handSlot, ContainerInput.SWAP, player);
            }
            if (!ItemStack.matches(pendingBox, player.getMainHandItem())) {
                cancel();
                return;
            }
            openBox();
            return;
        }
        cancel();
    }

    private static boolean hasContents(ItemStack item) {
        ItemContainerContents contents = item.get(DataComponents.CONTAINER);
        return contents != null && contents.nonEmptyItems().iterator().hasNext();
    }

    private void openBox() {
        Input input = player.input.keyPresses;
        if (!input.shift()) {
            Input shiftInput = new Input(input.forward(), input.backward(), input.left(), input.right(),
                input.jump(), true, input.sprint());
            player.connection.send(new ServerboundPlayerInputPacket(shiftInput));
        }
        try {
            client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        } finally {
            if (!input.shift()) {
                player.connection.send(new ServerboundPlayerInputPacket(input));
            }
        }
    }

    private void tryDropEmptyBox() {
        // 客户端预测丢弃成功不代表服务端已保存空盒，等背包同步后再检查其余组件。
        ItemStack hand = player.getMainHandItem();
        if (hasContents(hand)) return;
        pendingBox.set(DataComponents.CONTAINER, hand.get(DataComponents.CONTAINER));
        if (!ItemStack.matches(pendingBox, hand)) {
            cancel();
            return;
        }

        pendingBox = null;
        waitingForEmpty = false;
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        player.connection.send(new ServerboundMovePlayerPacket.Rot(0, 0, player.onGround(), false));
        try {
            client.gameMode.handleContainerInput(player.inventoryMenu.containerId,
                InventoryMenu.USE_ROW_SLOT_START + handSlot, 1, ContainerInput.THROW, player);
        } finally {
            player.connection.send(new ServerboundMovePlayerPacket.Rot(yaw, pitch, player.onGround(), false));
        }
    }
}
