package cn.taotxi.Makemoney.module.MendingHelper;

import java.util.Map;

import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.game.EnchantmentHelper;
import cn.taotxi.Makemoney.util.game.InventoryUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class AutoRepair {
    private static final Minecraft client = Minecraft.getInstance();
    private static final MendingHelperConfig CONFIG = MendingHelperConfig.getInstance();
    private static final String AUTO_REPAIR_CHECK = "autoRepairCheck";
    private static final double BLOCK_INTERACTION_RANGE = 4.5d;
    private static final int OPEN_TIMEOUT_TICKS = 100;
    private static BlockPos mendingBookPos;
    private static BlockPos anvilPos;
    private static PendingOpen pending;

    // bookCount 为零表示等待铁砧，否则表示等待取书容器。一次只发送一个打开请求。
    private record PendingOpen(LocalPlayer player, int tick, int bookCount) {
        boolean isCurrent() {
            return player == client.player && TaskUtil.getTicker() - tick < OPEN_TIMEOUT_TICKS;
        }
    }

    public static void initialize() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((minecraft, level) -> {
            pending = null;
            anvilPos = null;
        });
        CONFIG.mendingBookPositions.onChange((oldValue, newValue) -> {
            pending = null;
            mendingBookPos = newValue.size() == 3 ? new BlockPos(
                newValue.get(0).getAsInt(),
                newValue.get(1).getAsInt(),
                newValue.get(2).getAsInt()
            ) : null;
        });
        CONFIG.mendingBookPositions.triggerConfigChange();

        CONFIG.autoRepairEnabled.onChange((oldValue, newValue) -> {
            pending = null;
            if (newValue && !TaskUtil.hasTimeTask(AUTO_REPAIR_CHECK)) {
                TaskUtil.createTimeTask(AUTO_REPAIR_CHECK, AutoRepair::tick, 20);
            } else if (!newValue) {
                TaskUtil.removeTimeTask(AUTO_REPAIR_CHECK);
            }
        });
        CONFIG.autoRepairEnabled.triggerConfigChange();
    }

    private static void disableAutoRepair() {
        CONFIG.autoRepairEnabled.disable();
        CONFIG.saveConfig();
    }

    private static boolean isAnvilBlock(BlockPos pos) {
        BlockState blockState = client.level.getBlockState(pos);
        return blockState.is(Blocks.ANVIL) || 
            blockState.is(Blocks.CHIPPED_ANVIL) || 
            blockState.is(Blocks.DAMAGED_ANVIL);
    }

    private static BlockPos findAnvilPos() {
        Vec3 eyePos = client.player.getEyePosition();
        double maxDistance2 = BLOCK_INTERACTION_RANGE * BLOCK_INTERACTION_RANGE;
        int searchRadius = (int) Math.ceil(BLOCK_INTERACTION_RANGE);
        for (BlockPos pos : BlockPos.withinManhattan(
            BlockPos.containing(eyePos), searchRadius, searchRadius, searchRadius)
        ) {
            if (eyePos.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) > maxDistance2) continue;

            if (isAnvilBlock(pos)) {
                return pos.immutable();
            }
        }

        return null;
    }

    public static boolean isNeedRepairNetheriteEquipment(ItemStack itemStack) {
        if (!itemStack.isDamaged()) return false;
        if (
            !itemStack.is(Items.NETHERITE_SWORD) &&
            !itemStack.is(Items.NETHERITE_AXE) &&
            !itemStack.is(Items.NETHERITE_PICKAXE) &&
            !itemStack.is(Items.NETHERITE_SHOVEL) &&
            !itemStack.is(Items.NETHERITE_HOE) &&
            !itemStack.is(Items.NETHERITE_HELMET) &&
            !itemStack.is(Items.NETHERITE_CHESTPLATE) &&
            !itemStack.is(Items.NETHERITE_LEGGINGS) &&
            !itemStack.is(Items.NETHERITE_BOOTS)
        ) {
            return false;
        }

        return !EnchantmentHelper.hasEnchantment(itemStack, Enchantments.MENDING);
    }

    static boolean isMendingBook(ItemStack itemStack) {
        if (!itemStack.is(Items.ENCHANTED_BOOK)) return false;
        return EnchantmentHelper.hasEnchantment(itemStack, Enchantments.MENDING);
    }

    static boolean claimAnvil() {
        boolean repairing = pending != null && pending.bookCount == 0 && pending.isCurrent();
        pending = null;
        return repairing;
    }

    public static boolean onOpenContainer() {
        if (client.player != null && client.player.containerMenu instanceof AnvilMenu menu) {
            return AutoEnchantMending.onContents(menu);
        }

        PendingOpen request = pending;
        if (request == null) return false;
        pending = null;
        if (request.bookCount == 0 || !request.isCurrent() || !CONFIG.autoRepairEnabled.getValue()
                || client.player == null || client.level == null || client.gameMode == null
                || !client.player.isAlive() || !client.player.hasContainerOpen()
                || mendingBookPos == null || !canInteract(mendingBookPos)) return false;

        AbstractContainerMenu menu = client.player.containerMenu;
        BlockState block = client.level.getBlockState(mendingBookPos);
        Map.Entry<Integer, Integer> range = InventoryUtil.getContainerSlotRange(menu);
        // 内容包不含方块坐标，只在菜单类型和容量都对应时取书。
        if (range == null || !range.equals(InventoryUtil.getContainerSlotRange(block))
                || !matchesStorage(menu, block)) return false;
        if (!menu.getCarried().isEmpty() || !CONFIG.autoEnchantEnabled.getValue()
                || !CONFIG.autoReplaceEnabled.getValue()) return true;

        int remaining = request.bookCount;
        for (int i = range.getKey(); i <= range.getValue() && remaining > 0; i++) {
            if (isMendingBook(menu.getSlot(i).getItem())) {
                client.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, client.player);
                remaining--;
            }
        }
        client.player.closeContainer();
        if (remaining == request.bookCount) {
            Message.clientSideMsg(T.tl("mendingHelper.mendingBookPos.noMendingBook.message"));
            disableAutoRepair();
        }
        return true;
    }

    private static boolean matchesStorage(AbstractContainerMenu menu, BlockState block) {
        return switch (menu) {
            case ChestMenu ignored -> block.getBlock() instanceof ChestBlock
                || block.is(Blocks.BARREL) || block.is(Blocks.ENDER_CHEST);
            case ShulkerBoxMenu ignored -> block.getBlock() instanceof ShulkerBoxBlock;
            case HopperMenu ignored -> block.is(Blocks.HOPPER);
            case DispenserMenu ignored -> block.is(Blocks.DISPENSER) || block.is(Blocks.DROPPER);
            case CrafterMenu ignored -> block.is(Blocks.CRAFTER);
            default -> false;
        };
    }

    private static void tryToOpenMendingBookContainer(int bookCount) {
        if (bookCount <= 0) return;

        if (mendingBookPos == null) {
            Message.clientSideMsg(T.tl("mendingHelper.mendingBookPos.notSet.message"));
            disableAutoRepair();
            return;
        }

        if (!canInteract(mendingBookPos)) {
            return;
        }

        BlockState blockState = client.level.getBlockState(mendingBookPos);
        Map.Entry<Integer, Integer> slotRange = InventoryUtil.getContainerSlotRange(blockState);
        if (slotRange == null) {
            Message.clientSideMsg(
                T.tl("mendingHelper.mendingBookPos.notContainer.message", 
                mendingBookPos.getX(), mendingBookPos.getY(), mendingBookPos.getZ())
            );
            disableAutoRepair();
            return;
        }

        openBlock(mendingBookPos, bookCount);
    }

    private static void openBlock(BlockPos pos, int bookCount) {
        pending = new PendingOpen(client.player, TaskUtil.getTicker(), bookCount);
        BlockHitResult hit = new BlockHitResult(new Vec3(pos), Direction.UP, pos, false);
        client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
    }

    private static boolean canInteract(BlockPos pos) {
        return client.player.getEyePosition().distanceToSqr(pos.getX(), pos.getY(), pos.getZ())
            <= BLOCK_INTERACTION_RANGE * BLOCK_INTERACTION_RANGE;
    }

    private static void tick() {
        if (client.player == null || client.level == null || client.gameMode == null || !client.player.isAlive()) {
            pending = null;
            anvilPos = null;
            return;
        }
        if (pending != null && !pending.isCurrent()) pending = null;
        if (pending != null || client.player.hasContainerOpen() || !client.player.inventoryMenu.getCarried().isEmpty()) return;

        int level = client.player.experienceLevel;
        if (level < 5) return;
        if (!CONFIG.autoEnchantEnabled.getValue() || !CONFIG.autoReplaceEnabled.getValue()) {
            Message.clientSideMsg(T.tl("mendingHelper.mendingBookPos.noOpenOtherFunction.message"));
            disableAutoRepair();
            return;
        }

        int equipment = 0;
        int emptySlots = 0;
        boolean hasBook = false;
        for (int i = InventoryMenu.INV_SLOT_START; i < InventoryMenu.USE_ROW_SLOT_END; i++) {
            ItemStack item = client.player.inventoryMenu.getSlot(i).getItem();
            if (item.isEmpty()) emptySlots++;
            else if (isNeedRepairNetheriteEquipment(item)) equipment++;
            else if (isMendingBook(item)) hasBook = true;
            if (hasBook && equipment > 0) break;
        }
        if (equipment == 0) return;
        if (!hasBook) {
            tryToOpenMendingBookContainer(Math.min(Math.min(equipment, level / 2), emptySlots));
            return;
        }

        if (anvilPos == null || !canInteract(anvilPos) || !isAnvilBlock(anvilPos)) {
            anvilPos = findAnvilPos();
            if (anvilPos == null) return;
        }
        openBlock(anvilPos, 0);
    }
}
