package cn.taotxi.Makemoney.module.MendingHelper;

import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.game.EnchantmentHelper;
import cn.taotxi.Makemoney.util.game.InventoryUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

public class AutoEnchantMending implements Runnable {
    private static final Minecraft client = Minecraft.getInstance();
    private static final MendingHelperConfig CONFIG = MendingHelperConfig.getInstance();
    private static final String AUTO_ENCHANT_MENDING_TASK = "autoEnchantMendingTask";
    private static final int RESULT_TIMEOUT_TICKS = 100;

    private final AnvilMenu menu;
    private final boolean repairing;
    private final boolean keepResult;
    private final Enchantment mending;
    private boolean receivedContents;
    private int waitingTicks;

    private AutoEnchantMending(AnvilMenu menu, boolean repairing) {
        this.menu = menu;
        this.repairing = repairing;
        // 自动修补打开铁砧的响应可能晚于请求超时，仍需保护成品。
        keepResult = repairing || CONFIG.autoRepairEnabled.getValue();
        // 附魔注册表随世界变化，只在本次铁砧操作中复用。
        mending = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
            .getOrThrow(Enchantments.MENDING).value();
    }

    public static void onOpenAnvil() {
        if (client.player == null || client.level == null || client.gameMode == null
                || !(client.player.containerMenu instanceof AnvilMenu menu)) return;

        TaskUtil.removeTimeTask(AUTO_ENCHANT_MENDING_TASK);
        boolean repairing = AutoRepair.claimAnvil();
        if (CONFIG.autoEnchantEnabled.getValue()) {
            TaskUtil.createTimeTask(AUTO_ENCHANT_MENDING_TASK, new AutoEnchantMending(menu, repairing), 1);
        }
    }

    static boolean onContents(AnvilMenu menu) {
        if (!TaskUtil.hasTimeTask(AUTO_ENCHANT_MENDING_TASK)
                || !(TaskUtil.getCallBack(AUTO_ENCHANT_MENDING_TASK) instanceof AutoEnchantMending task)
                || task.menu != menu) return false;
        if (!task.receivedContents) {
            task.receivedContents = true;
            task.waitingTicks = 0;
        }
        return true;
    }

    @Override
    public void run() {
        if (client.player == null || client.level == null || client.gameMode == null
                || client.player.containerMenu != menu || !client.player.isAlive()
                || !CONFIG.autoEnchantEnabled.getValue()
                || (repairing && (!CONFIG.autoRepairEnabled.getValue() || !CONFIG.autoReplaceEnabled.getValue()))
                || !menu.getCarried().isEmpty()) {
            TaskUtil.removeTimeTask(AUTO_ENCHANT_MENDING_TASK);
            return;
        }
        // 开屏包和内容包可以跨 tick 到达，内容同步前不移动背包物品。
        if (!receivedContents) {
            if (++waitingTicks >= RESULT_TIMEOUT_TICKS) TaskUtil.removeTimeTask(AUTO_ENCHANT_MENDING_TASK);
            return;
        }

        ItemStack input = menu.getSlot(AnvilMenu.INPUT_SLOT).getItem();
        ItemStack addition = menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem();
        // 不丢弃用户手动放入的物品，也不向空槽发送 THROW。
        if ((!input.isEmpty() && !isEquipment(input)) || (!addition.isEmpty() && !AutoRepair.isMendingBook(addition))) {
            TaskUtil.removeTimeTask(AUTO_ENCHANT_MENDING_TASK);
            return;
        }
        if (input.isEmpty() || addition.isEmpty()) {
            if (!fillInputs(input.isEmpty(), addition.isEmpty())) {
                closeAnvil();
                return;
            }
        }

        if (menu.getCost() > client.player.experienceLevel) {
            closeAnvil();
            return;
        }
        ItemStack result = menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
        // 服务端可能稍后才同步结果；不对无效组合连续发包。
        if (result.isEmpty() || !EnchantmentHelper.hasEnchantment(result, Enchantments.MENDING)) {
            if (++waitingTicks >= RESULT_TIMEOUT_TICKS) closeAnvil();
            return;
        }
        waitingTicks = 0;
        if (keepResult && !InventoryUtil.inventoryHasEmptySlot()) {
            closeAnvil();
            return;
        }
        // 保留独立附魔任务丢出成品的行为，自动修补的成品始终回到背包。
        client.gameMode.handleContainerInput(menu.containerId, AnvilMenu.RESULT_SLOT, keepResult ? 0 : 1,
            keepResult ? ContainerInput.QUICK_MOVE : ContainerInput.THROW, client.player);
        if (!menu.getSlot(AnvilMenu.RESULT_SLOT).getItem().isEmpty()) {
            TaskUtil.removeTimeTask(AUTO_ENCHANT_MENDING_TASK);
        }
    }

    private boolean fillInputs(boolean needEquipment, boolean needBook) {
        int equipmentSlot = -1;
        int bookSlot = -1;
        for (int i = AnvilMenu.RESULT_SLOT + 1; i < menu.slots.size(); i++) {
            ItemStack item = menu.getSlot(i).getItem();
            if (needEquipment && equipmentSlot < 0 && isEquipment(item)) equipmentSlot = i;
            if (needBook && bookSlot < 0 && AutoRepair.isMendingBook(item)) bookSlot = i;
            if ((!needEquipment || equipmentSlot >= 0) && (!needBook || bookSlot >= 0)) break;
        }
        if ((needEquipment && equipmentSlot < 0) || (needBook && bookSlot < 0)) return false;
        if (needEquipment) {
            client.gameMode.handleContainerInput(menu.containerId, equipmentSlot, 0, ContainerInput.QUICK_MOVE, client.player);
            if (!isEquipment(menu.getSlot(AnvilMenu.INPUT_SLOT).getItem())) return false;
        }
        if (needBook) {
            client.gameMode.handleContainerInput(menu.containerId, bookSlot, 0, ContainerInput.QUICK_MOVE, client.player);
            if (!AutoRepair.isMendingBook(menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem())) return false;
        }
        return true;
    }

    private void closeAnvil() {
        TaskUtil.removeTimeTask(AUTO_ENCHANT_MENDING_TASK);
        client.player.closeContainer();
    }

    private boolean isEquipment(ItemStack item) {
        if (repairing) return AutoRepair.isNeedRepairNetheriteEquipment(item);
        return !item.isEmpty() && !item.is(Items.ENCHANTED_BOOK) && mending.canEnchant(item)
            && !EnchantmentHelper.hasEnchantment(item, Enchantments.MENDING);
    }
}
