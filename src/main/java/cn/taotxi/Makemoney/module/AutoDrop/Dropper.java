package cn.taotxi.Makemoney.module.AutoDrop;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import cn.taotxi.Makemoney.config.type.ConfigString;
import cn.taotxi.Makemoney.gui.ConfigScreen;
import cn.taotxi.Makemoney.util.StringUtil;
import cn.taotxi.Makemoney.util.game.InventoryUtil;
import cn.taotxi.Makemoney.util.game.ItemStackUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;


public class Dropper {
    private static final AutoDropConfig CONFIG = AutoDropConfig.getInstance();
    private static Set<Integer> ignoreSlots;
    private static DropRules rules;
    private static boolean incompleteRules;
    private static Predicate<ItemStack> heldIdFilter;
    private static Predicate<ItemStack> heldNameFilter;
    private static final Minecraft client = Minecraft.getInstance();

    public static void initialize() {
        CONFIG.ignoreSlots.onChange((oldValue, newValue) -> reloadIgnoreSlots(newValue));
        CONFIG.ignoreSlots.triggerConfigChange();

        CONFIG.matchItemLists.onChange((oldValue, newValue) -> reloadRules());
        CONFIG.matchItemLists.triggerConfigChange();

        CONFIG.stopWhenNotHoldingItemId.onChange((oldValue, newValue) ->
            heldIdFilter = compileTrigger(CONFIG.stopWhenNotHoldingItemId, true));
        CONFIG.stopWhenNotHoldingItemName.onChange((oldValue, newValue) ->
            heldNameFilter = compileTrigger(CONFIG.stopWhenNotHoldingItemName, false));
        CONFIG.stopWhenNotHoldingItemId.triggerConfigChange();
        CONFIG.stopWhenNotHoldingItemName.triggerConfigChange();
    }

    private static void reloadIgnoreSlots(JsonArray values) {
        // 先校验整张列表。逐个更新会在中途失败时丢失后面槽位的保护。
        Set<Integer> next = new HashSet<>();
        for (JsonElement value : values) {
            try {
                // 兼容旧配置中的数字字符串，避免 getAsInt 截断小数或超大整数。
                if (!value.isJsonPrimitive()) throw new NumberFormatException();
                int slot = Integer.parseInt(value.getAsString());
                if (slot < InventoryMenu.INV_SLOT_START || slot >= InventoryMenu.USE_ROW_SLOT_END) {
                    throw new NumberFormatException();
                }
                next.add(slot);
            } catch (NumberFormatException e) {
                ignoreSlots = null;
                AutoDrop.LOGGER.error("Invalid ignoreSlots value {}, suspending item cleanup", value);
                return;
            }
        }
        ignoreSlots = next;
    }

    static Predicate<ItemStack> compileTrigger(ConfigString option, boolean byId) {
        String value = option.getValue();
        if (value.isEmpty()) return stack -> false;
        if (value.equals("*")) return stack -> true;

        Predicate<String> matches;
        if (StringUtil.isRegex(value)) {
            try {
                matches = Pattern.compile(StringUtil.getRawRegex(value)).asMatchPredicate();
            } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
                AutoDrop.LOGGER.warn("Invalid pattern for {}, disabling this trigger", option.getKey(), e);
                return stack -> false;
            }
        } else {
            String literal = byId ? ItemStackUtil.withDefaultNamespace(value) : value;
            matches = literal::equals;
        }
        return stack -> !stack.isEmpty()
            && matches.test(byId ? ItemStackUtil.getId(stack) : ItemStackUtil.getName(stack));
    }

    private static void reloadRules() {
        DropRules next = new DropRules();
        incompleteRules = false;
        for (int i = 0; i < CONFIG.matchItemLists.size(); i++) {
            try {
                if (!CONFIG.isMatchItemEnabled(i)) continue;
                Item item = CONFIG.getStdMatchItem(i);
                if (item == null) {
                    incompleteRules = true;
                } else {
                    next.add(item);
                }
            } catch (RuntimeException e) {
                // 忽略损坏的白名单规则会误丢物品，修正配置前暂停整个匹配器。
                rules = null;
                AutoDrop.LOGGER.error("Invalid matchItemLists[{}], suspending item cleanup", i, e);
                return;
            }
        }
        rules = next;
    }

    static String pauseReason() {
        if (ignoreSlots == null) return "autodrop.paused.ignoreSlots";
        if (rules == null) return "autodrop.paused.invalidRules";
        // 白名单时忽略未填完的规则，可能把本想保留的物品丢掉。
        if (CONFIG.whiteListMode.getValue() && (rules.isEmpty() || incompleteRules)) {
            return "autodrop.paused.whiteList";
        }
        return null;
    }

    static boolean canInteract(LocalPlayer player) {
        return player != null && player == client.player && client.level != null && client.gameMode != null
            && player.isAlive() && !player.isSpectator() && player.containerMenu != null
            && player.containerMenu.getCarried().isEmpty();
    }

    private static boolean canDrop() {
        if (!AutoDrop.enabled || pauseReason() != null || !canInteract(client.player)) return false;

        if (CONFIG.stopWhenCrouch.getValue() && client.player.isCrouching()) return false;
        if (CONFIG.stopWhenOpenConfigGui.getValue() && ConfigScreen.isOpenYaclScreen()) return false;

        if (CONFIG.stopWhenNotHoldingItem.getValue()) {
            ItemStack heldItem = client.player.getMainHandItem();
            return heldIdFilter.test(heldItem) && heldNameFilter.test(heldItem);
        }

        return true;
    }

    public static void tryToDropItems() {
        if (!canDrop() || client.player.hasContainerOpen()) return;
        int minimum = CONFIG.triggerMinCount.getValue();
        if (minimum > 0 && notEmptySlotCount() < minimum) return;
        drop();
    }

    public static void drop() {
        // /ad test 可绕过自动触发条件，但只能操作当前玩家的背包。
        if (pauseReason() != null || !canInteract(client.player) || client.player.hasContainerOpen()) return;
        List<Integer> slots = collectSlots(client.player.inventoryMenu,
            InventoryMenu.INV_SLOT_START, InventoryMenu.USE_ROW_SLOT_END);
        if (!slots.isEmpty()) startToDropItems(slots);
    }

    private static List<Integer> collectSlots(AbstractContainerMenu menu, int start, int endExclusive) {
        List<Integer> slots = new ArrayList<>();
        boolean whiteList = CONFIG.whiteListMode.getValue();
        for (int slot = start; slot < endExclusive; slot++) {
            if (menu instanceof InventoryMenu && ignoreSlots.contains(slot)) continue;
            ItemStack stack = menu.getSlot(slot).getItem();
            if (!stack.isEmpty() && rules.matches(stack) != whiteList) slots.add(slot);
        }
        return slots;
    }

    public static void startToDropItems(List<Integer> dropSlots) {
        ThrowWay throwWay = ThrowWay.valueOf(CONFIG.throwWay.getValue());
        if (throwWay.equals(ThrowWay.DIRECTION)) {
            dropItemAnywhere(dropSlots, Direction.valueOf(CONFIG.throwDirection.getValue()));
        } else if (throwWay.equals(ThrowWay.ROTATION)) {
            dropItemAnywhere(dropSlots, CONFIG.throwYaw.getValue(), CONFIG.throwPitch.getValue());
        } else {
            throw new IllegalArgumentException("Unknown throwWay: " + throwWay +". Please use DIRECTION or ROTATION."); 
        }
    }

    public static int notEmptySlotCount() {
        return InventoryMenu.USE_ROW_SLOT_END - InventoryMenu.INV_SLOT_START - InventoryUtil.getInventoryEmptySlotCount();
    }

    public static boolean isEqualItem(ItemStack item) {
        return rules != null && rules.matches(item);
    }

    public static boolean isEqualItem(ItemStack item, List<Item> matchLists) {
        DropRules customRules = new DropRules();
        matchLists.forEach(customRules::add);
        return customRules.matches(item);
    }

    private static void dropItems(List<Integer> slots) {
        LocalPlayer player = client.player;
        InventoryMenu inventoryMenu = player.inventoryMenu;
        for (int slot: slots) {
            client.gameMode.handleContainerInput(inventoryMenu.containerId, slot, 1, ContainerInput.THROW, player);
        }
    }

    private static void dropItemAnywhere(List<Integer> slots, float yaw, float pitch) {
        float xRot = client.player.getXRot();
        float yRot = client.player.getYRot();

        // 时间间隔太短了，以至于客户端上看不见转向
        setPlayerRotation(yaw, pitch);
        dropItems(slots);
        setPlayerRotation(yRot, xRot);
    }

    // TODO: Bug: 创造模式会丢弃两个物品，但背包实际减少的是一个
    private static void dropItemAnywhere(List<Integer> slots, Direction direction) {
        if (direction == Direction.LOOKING) {
          dropItems(slots);
          return;
        }

        float xRot = client.player.getXRot();
        float yRot = client.player.getYRot();
        setPlayerRotation(direction);
        dropItems(slots);
        setPlayerRotation(yRot, xRot);
    }

    private static void setPlayerRotation(Direction direction) {
        switch (direction) {
            case LOOKING:
                break;
            case UP:
                setPlayerRotation(0, -90);
                break;
            case DOWN:
                setPlayerRotation(0, 90);
                break;
            case EAST:
                setPlayerRotation(-90, 0);
                break;
            case WEST:
                setPlayerRotation(90, 0);
                break;
            case NORTH:
                setPlayerRotation(-180, 0);
                break;
            case SOUTH:
                setPlayerRotation(0, 0);
                break;
            default:
                // should never happen
                throw new IllegalArgumentException("Unknown direction: " + direction);
        }
    }

    private static void setPlayerRotation(float yaw, float pitch) {
        LocalPlayer player = client.player;
        player.setYRot(yaw);
        player.setXRot(pitch);

        player.connection.send(
            new ServerboundMovePlayerPacket.Rot(
                yaw, pitch,
                player.onGround(),
                false
            )
        );
    }

    public static void onOpenContainerDrop() {
        if (!CONFIG.dropWhenOpenContainer.getValue() || !canDrop() || !client.player.hasContainerOpen()) return;

        AbstractContainerMenu containerMenu = client.player.containerMenu;
        Map.Entry<Integer, Integer> slotRange = InventoryUtil.getContainerSlotRange(containerMenu);
        if (slotRange == null) return;

        List<Integer> slots = collectSlots(containerMenu, slotRange.getKey(), slotRange.getValue() + 1);
        boolean move = CONFIG.putItemInInventoryWhenOpenContainer.getValue();
        ContainerInput action = move ? ContainerInput.QUICK_MOVE : ContainerInput.THROW;
        for (int slot : slots) {
            client.gameMode.handleContainerInput(containerMenu.containerId, slot, move ? 0 : 1, action, client.player);
        }
        client.player.closeContainer();
    }
}
