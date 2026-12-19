package cn.taotxi.Makemoney.module.MendingHelper;

import cn.taotxi.Makemoney.util.game.EnchantmentHelper;
import cn.taotxi.Makemoney.util.game.InventoryUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

public class AutoMendingReplace {
    private static final Minecraft client = Minecraft.getInstance();
    private static final MendingHelperConfig CONFIG = MendingHelperConfig.getInstance();
    private static final int CHECK_INTERVAL = 20;
    private static int lastCheckTick = -CHECK_INTERVAL;
    public static boolean enable = true;

    public static void initialize() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((minecraft, level) -> lastCheckTick = -CHECK_INTERVAL);
        CONFIG.autoReplaceEnabled.onChange((oldValue, newValue) -> {
            enable = newValue;
            lastCheckTick = -CHECK_INTERVAL;
        });
        CONFIG.autoReplaceEnabled.triggerConfigChange();
    }

    public static void tryToReplaceOffHand() {
        if (!enable || !MendingHelper.canUseInventory(client)) return;
        // 只在收到经验球事件时检查间隔，复活后玩家 tick 计数可能变小。
        int elapsed = client.player.tickCount - lastCheckTick;
        if (elapsed >= 0 && elapsed < CHECK_INTERVAL) return;
        lastCheckTick = client.player.tickCount;
        
        ItemStack offhandItem = client.player.getOffhandItem();
        if (shouldAtOffhand(offhandItem)) {
            return;
        }

        InventoryMenu inventoryMenu = client.player.inventoryMenu;
        int mainHandSlot = client.player.getInventory().getSelectedSlot() + InventoryMenu.USE_ROW_SLOT_START;

        int minDamageSlot = -1;
        int minDamage = Integer.MAX_VALUE;

        for (int i = InventoryMenu.INV_SLOT_START; i < InventoryMenu.USE_ROW_SLOT_END; i++) {
            if (i == mainHandSlot) continue;
            ItemStack item = inventoryMenu.getSlot(i).getItem();
            if (shouldAtOffhand(item) && item.getDamageValue() < minDamage) {
                minDamageSlot = i;
                minDamage = item.getDamageValue();
                if (minDamage == 1) break;
            }
        }
        if (minDamageSlot == -1) return;

        InventoryUtil.swapItemToHand(InteractionHand.OFF_HAND, minDamageSlot);
        if (!MendingHelper.canUseInventory(client) || !isOffhandSuitable()) return;

        client.level.playPlayerSound(
            SoundEvents.ARMOR_EQUIP_LEATHER.value(),
            net.minecraft.sounds.SoundSource.PLAYERS,
            0.5F,
            1.0F
        );
    }

    public static boolean shouldAtOffhand(ItemStack item) {
        return !item.isEmpty() && item.isDamaged() && !item.is(Items.ENCHANTED_BOOK)
            && EnchantmentHelper.hasEnchantment(item, Enchantments.MENDING);
    }

    public static boolean isOffhandSuitable() {
        return client.player != null && shouldAtOffhand(client.player.getOffhandItem());
    }
}
