package cn.taotxi.Makemoney.module.AutoDrop;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import cn.taotxi.Makemoney.config.type.ConfigArray;
import cn.taotxi.Makemoney.config.type.ConfigBoolean;
import cn.taotxi.Makemoney.config.type.ConfigFloat;
import cn.taotxi.Makemoney.config.type.ConfigInteger;
import cn.taotxi.Makemoney.config.type.ConfigString;

import cn.taotxi.Makemoney.config.ConfigManager;
import cn.taotxi.Makemoney.util.StringUtil;
import cn.taotxi.Makemoney.util.game.ItemStackUtil;
import net.minecraft.world.inventory.InventoryMenu;

public class AutoDropConfig extends ConfigManager {
    private static AutoDropConfig instance = null;

    public static AutoDropConfig getInstance() {
        if (instance == null) {
            instance = new AutoDropConfig(AutoDrop.MODULE_NAME);
        }
        return instance;
    }

    public AutoDropConfig(String moduleName) {
        super(moduleName);
    }

    public final ConfigBoolean  isShowAttentionMsg        = new ConfigBoolean("isShowAttentionMsg", true, "是否显示注意信息", this);
    public final ConfigArray<Integer> ignoreSlots         = new ConfigArray<>("ignoreSlots", "忽略的背包槽位列表", this, Integer.class);
    public final ConfigString   throwWay                  = new ConfigString("throwWay", ThrowWay.DIRECTION.name(), "丢弃方式", this);
    public final ConfigString   throwDirection            = new ConfigString("throwDirection", Direction.LOOKING.name(), "丢弃方向", this);
    public final ConfigFloat    throwYaw                  = new ConfigFloat("throwYaw", 0.0f, "yaw", this);
    public final ConfigFloat    throwPitch                = new ConfigFloat("throwPitch", 0.0f, "pitch", this);

    public final ConfigBoolean  isTimeTrigger             = new ConfigBoolean("isTimeTrigger", true, "定时触发丢弃功能开关", this);
    public final ConfigInteger  timeTriggerInterval       = new ConfigInteger("timeTriggerInterval", 180 * 20, "定时触发时间间隔（tick）", this);
    public final ConfigBoolean  isPickUpItemTrigger       = new ConfigBoolean("isPickUpItemTrigger", false, "拾取到指定掉落物触发丢弃功能开关", this);
    public final ConfigString   triggerItemId             = new ConfigString("triggerItemId", "*", "拾取到掉落物ID", this);
    public final ConfigBoolean  dropWhenOpenContainer     = new ConfigBoolean("dropWhenOpenContainer", false, "打开容器时是否丢弃容器内物品", this);
    public final ConfigBoolean  putItemInInventoryWhenOpenContainer = new ConfigBoolean("putItemInInventoryWhenOpenContainer", false, "清理容器时是否将物品放入背包", this);

    public final ConfigBoolean  turnOffWhenChangeWorld    = new ConfigBoolean("turnOffWhenChangeWorld", true, "切换世界时是否关闭自动丢弃功能", this);
    public final ConfigInteger  triggerMinCount           = new ConfigInteger("triggerMinCount", 0, "允许丢弃所需最少物品槽位数量", this);
    public final ConfigBoolean  stopWhenCrouch            = new ConfigBoolean("stopWhenCrouch", true, "潜行时是否禁用丢弃功能", this);
    public final ConfigBoolean  stopWhenOpenConfigGui     = new ConfigBoolean("stopWhenOpenConfigGui", true, "打开配置GUI时是否禁用丢弃功能", this);   

    public final ConfigBoolean  stopWhenNotHoldingItem    = new ConfigBoolean("stopWhenNotHoldingItem", false, "未手持指定物品时是否禁用丢弃功能", this);
    public final ConfigString   stopWhenNotHoldingItemName= new ConfigString("stopWhenNotHoldingItemName", "", "指定手持指定物品的名字", this);
    public final ConfigString   stopWhenNotHoldingItemId  = new ConfigString("stopWhenNotHoldingItemId", "", "指定手持指定物品的ID", this);

    public final ConfigBoolean  whiteListMode             = new ConfigBoolean("whiteListMode", true, "是否开启白名单模式", this);
    public final ConfigBoolean  foldMatchItemLists        = new ConfigBoolean("foldMatchItemLists", false, "是否折叠物品匹配条件列表", this);
    public final ConfigArray<Item> matchItemLists         = new ConfigArray<>("matchItemLists", "物品匹配条件列表", this, Item.class);

    @Override
    protected boolean isValidOption(String key, JsonElement value) {
        if (throwWay.getKey().equals(key)) {
            return ThrowWay.DIRECTION.name().equals(value.getAsString())
                || ThrowWay.ROTATION.name().equals(value.getAsString());
        }
        if (throwDirection.getKey().equals(key)) {
            return getAllThrowDirections().contains(value.getAsString());
        }
        return true;
    }

    @Override
    protected JsonElement invalidValue(String key, JsonElement defaultValue) {
        if (whiteListMode.getKey().equals(key)) {
            // 模式损坏时无法判断原规则要保留还是丢弃。原文件会备份，恢复后要手动启用规则。
            JsonElement rules = get(matchItemLists.getKey());
            if (rules != null && rules.isJsonArray()) {
                for (JsonElement rule : rules.getAsJsonArray()) {
                    if (rule.isJsonObject()) rule.getAsJsonObject().addProperty("enabled", false);
                }
            }
            return defaultValue;
        }
        if (!ignoreSlots.getKey().equals(key)) return super.invalidValue(key, defaultValue);

        // 无法恢复原保护槽位时，先保护整个背包，等玩家重新指定。
        JsonArray slots = new JsonArray();
        for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
            slots.add(slot);
        }
        return slots;
    }

    public List<String> getAllThrowDirections() {
        return Arrays.stream(Direction.values()).map(Enum::name).collect(Collectors.toList());
    }

    public Item getDefaultMatchItem() {
        // 只在创建新匹配组时分配编号，Gson 反序列化已有规则也会调用 Item 的无参构造。
        Set<String> descriptions = new HashSet<>();
        for (int i = 0; i < matchItemLists.size(); i++) {
            descriptions.add(getMatchItemDescription(i));
        }
        int index = 0;
        while (descriptions.contains("Group " + index)) {
            index++;
        }
        Item item = new Item();
        item.description = "Group " + index;
        return item;
    }

    public String getThrowYawPitch() {
        return StringUtil.posToString(List.of(throwYaw.getValue(), throwPitch.getValue()));
    }

    public void setThrowYawPitch(String yawPitch) {
        List<Float> rotation = StringUtil.parseFloatPos(yawPitch);
        if (rotation.size() != 2 || !Float.isFinite(rotation.get(0)) || !Float.isFinite(rotation.get(1))) return;

        throwYaw.setValue(rotation.get(0));
        throwPitch.setValue(rotation.get(1));
    }

    public void addMatchItem() {
        Item defaultItem = getDefaultMatchItem();
        JsonObject item = getGson().toJsonTree(defaultItem).getAsJsonObject();

        // add to top
        JsonArray newMatchLists = new JsonArray();
        newMatchLists.add(item);
        newMatchLists.addAll(matchItemLists.getValue());
        matchItemLists.setValue(newMatchLists);

        // add to tail
        // matchLists.getValue().add(item);
    }

    public Item getStdMatchItem(int index) {
        JsonObject raw = matchItemLists.getValueAsObject(index);
        if (!hasValidFields(raw)) {
            throw new IllegalArgumentException("Invalid fields in matchItemLists[" + index + "]");
        }
        Item matchItem = getGson().fromJson(raw, Item.class);

        if (matchItem.name.isBlank() || matchItem.id.isBlank()) {
            return null;
        }

        if (!matchItem.id.equals("*") && !StringUtil.isRegex(matchItem.id)) {
            matchItem.id = ItemStackUtil.withDefaultNamespace(matchItem.id);
        }
        Map<String, Integer> withDefaultNameSpaceMap = new HashMap<>();
        for (Map.Entry<String, Integer> entry: matchItem.enchantments.entrySet()) {
            String enchantmentName = ItemStackUtil.withDefaultNamespace(entry.getKey());
            withDefaultNameSpaceMap.put(enchantmentName, entry.getValue());
        }
        matchItem.enchantments = withDefaultNameSpaceMap;
        
        if (matchItem.tags.contains("*")) {
            matchItem.tags.clear();
        } else {
            List<String> withNamespaceTags = new ArrayList<>(matchItem.tags.size());
            for (String tag: matchItem.tags) {
                if (!tag.startsWith("#")) {
                    throw new IllegalArgumentException("Tag must start with #, but got " + tag);
                };
                withNamespaceTags.add(ItemStackUtil.tagWithDefaultNamespace(tag));
            }
            matchItem.tags = withNamespaceTags;
        }

        return matchItem;
    }

    public List<Item> getStdMatchItemLists() {
        int size = matchItemLists.getValue().size();
        List<Item> lists = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            Item matchItem = getStdMatchItem(i);
            if (matchItem == null) continue;
            lists.add(matchItem);
        }
        
        return lists;
    }

    public void removeMatchItem(int index) {
        matchItemLists.remove(index);
    }

    public void addPresetItems() {
        JsonArray newMatchLists = new JsonArray();

        Item swordPreset = new Item();
        swordPreset.description = "包含2个或以上冲突附魔的钻石、合金武器";
        swordPreset.name = "*";
        swordPreset.id = "/^minecraft:(?:diamond|netherite)_.*$/";
        swordPreset.tags = List.of("#enchantable/sharp_weapon");
        swordPreset.minEnchantRequir = 2;
        swordPreset.enchantments.put("sharpness", 5);
        swordPreset.enchantments.put("smite", 5);
        swordPreset.enchantments.put("bane_of_arthropods", 5);
        newMatchLists.add(getGson().toJsonTree(swordPreset));

        Item armorPreset = new Item();
        armorPreset.description = "包含3个或以上冲突附魔的钻石、合金盔甲";
        armorPreset.name = "*";
        armorPreset.id = "/^minecraft:(?:diamond|netherite)_.*$/";
        armorPreset.tags.add("#enchantable/armor");
        armorPreset.minEnchantRequir = 3;
        armorPreset.enchantments.put("protection", 4);
        armorPreset.enchantments.put("fire_protection", 4);
        armorPreset.enchantments.put("projectile_protection", 4);
        armorPreset.enchantments.put("blast_protection", 4);
        newMatchLists.add(getGson().toJsonTree(armorPreset));

        Item swordFullPreset = new Item();
        swordFullPreset.description = "三冲突附魔武器";
        swordFullPreset.name = "*";
        swordFullPreset.id = "*";
        swordFullPreset.tags = List.of("#enchantable/sharp_weapon");
        swordFullPreset.minEnchantRequir = -1;
        swordFullPreset.enchantments.put("sharpness", 5);
        swordFullPreset.enchantments.put("smite", 5);
        swordFullPreset.enchantments.put("bane_of_arthropods", 5);
        newMatchLists.add(getGson().toJsonTree(swordFullPreset));

        Item armorFullPreset = new Item();
        armorFullPreset.description = "四冲突附魔盔甲";
        armorFullPreset.name = "*";
        armorFullPreset.id = "*";
        armorFullPreset.tags.add("#enchantable/armor");
        armorFullPreset.minEnchantRequir = -1;
        armorFullPreset.enchantments.put("protection", 4);
        armorFullPreset.enchantments.put("fire_protection", 4);
        armorFullPreset.enchantments.put("projectile_protection", 4);
        armorFullPreset.enchantments.put("blast_protection", 4);
        newMatchLists.add(getGson().toJsonTree(armorFullPreset));

        Item bowPreset = new Item();
        bowPreset.description = "冲突弓";
        bowPreset.name = "*";
        bowPreset.id = "bow";
        bowPreset.minEnchantRequir = -1;
        bowPreset.enchantments.put("infinity", 1);
        bowPreset.enchantments.put("mending", 1);
        newMatchLists.add(getGson().toJsonTree(bowPreset));

        Item paperPreset = new Item();
        paperPreset.description = "点卷、拾玖币、装备兑换卷（无法排除普通纸）";
        paperPreset.name = "*";
        paperPreset.id = "paper";
        newMatchLists.add(getGson().toJsonTree(paperPreset));

        Item diamondPreset = new Item();
        diamondPreset.description = "钻石和钻石块";
        diamondPreset.name = "*";
        diamondPreset.id = "/^minecraft:diamond(?:_block)?$/";
        newMatchLists.add(getGson().toJsonTree(diamondPreset));

        Item netheritePreset = new Item();
        netheritePreset.description = "所有的合金物品";
        netheritePreset.name = "*";
        netheritePreset.id = "/^minecraft:netherite.*$/";
        newMatchLists.add(getGson().toJsonTree(netheritePreset));

        Item fishRodPreset = new Item();
        fishRodPreset.description = "鱼竿";
        fishRodPreset.name = "*";
        fishRodPreset.id = "fishing_rod";
        newMatchLists.add(getGson().toJsonTree(fishRodPreset));

        JsonArray originMatchLists = matchItemLists.getValue();
        newMatchLists.addAll(originMatchLists);
        matchItemLists.setValue(newMatchLists);
    }

    public void setMatchItemEnabled(int index, boolean enabled) {
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("enabled");
        item.addProperty("enabled", enabled);
    }

    public boolean isMatchItemEnabled(int index) {
        JsonElement enabled = matchItemLists.getValueAsObject(index).get("enabled");
        if (enabled != null && enabled.isJsonPrimitive()) {
            String value = enabled.getAsString();
            if ("true".equalsIgnoreCase(value)) return true;
            if ("false".equalsIgnoreCase(value)) return false;
        }
        throw new IllegalArgumentException("Invalid enabled flag in matchItemLists[" + index + "]");
    }

    // 旧配置允许省略可选字段。显式写入的错误值不能被 Gson 强转或当成默认值。
    private static boolean hasValidFields(JsonObject item) {
        if (!isString(item.get("name")) || !isString(item.get("id"))) return false;
        if (item.has("tags")) {
            if (!item.get("tags").isJsonArray()) return false;
            for (JsonElement tag : item.getAsJsonArray("tags")) {
                if (!isString(tag)) return false;
            }
        }
        if (item.has("enchantments")) {
            if (!item.get("enchantments").isJsonObject()) return false;
            for (var entry : item.getAsJsonObject("enchantments").entrySet()) {
                if (!isIntegerAtLeast(entry.getValue(), 0)) return false;
            }
        }
        return (!item.has("durability") || isIntegerAtLeast(item.get("durability"), -2))
            && (!item.has("minEnchantRequir") || isIntegerAtLeast(item.get("minEnchantRequir"), -1));
    }

    private static boolean isString(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
    }

    private static boolean isIntegerAtLeast(JsonElement value, int min) {
        if (!value.isJsonPrimitive()) return false;
        try {
            return Integer.parseInt(value.getAsString()) >= min;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    boolean canEditMatchItem(int index) {
        try {
            isMatchItemEnabled(index);
            return hasValidFields(matchItemLists.getValueAsObject(index));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return false;
        }
    }

    public String getMatchItemName(int index) {
        return matchItemLists.getValue().get(index).getAsJsonObject()
            .get("name").getAsString();
    }

    public void setMatchItemName(int index, String name) {
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("name");
        item.addProperty("name", name);
    }

    public String getMatchItemId(int index) {
        return matchItemLists.getValue().get(index).getAsJsonObject()
            .get("id").getAsString();
    }

    public void setMatchItemId(int index, String id) {
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("id");
        item.addProperty("id", id);
    }

    public int getMatchItemDurability(int index) {
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();

        return item.has("durability") ? item.get("durability").getAsInt() : 0;
    }

    public void setMatchItemDurability(int index, int durability) {
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("durability");
        item.addProperty("durability", durability);
    }

    public List<String> getMatchItemTags(int index) {
        JsonObject item = matchItemLists.getValueAsObject(index);
        return item.has("tags") ? jsonArrayToListStr(item.getAsJsonArray("tags")) : List.of();
    }

    public String getMatchTagsStr(int index) {
        return StringUtil.join(getMatchItemTags(index));
    }

    public void setMatchItemTags(int index, String tagsStr) {
        JsonArray tags = Item.parseTagsJsonArray(tagsStr);
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("tags");
        item.add("tags", tags);
    }

    public int getMatchItemMinEnchantRequir(int index) {
        JsonObject item = matchItemLists.getValueAsObject(index);
        return item.has("minEnchantRequir") ? item.get("minEnchantRequir").getAsInt() : -1;
    }

    public void setMatchItemMinEnchantRequir(int index, int minEnchantRequir) {
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("minEnchantRequir");
        item.addProperty("minEnchantRequir", minEnchantRequir);
    }

    public Map<String, Integer> getMatchItemEnchantments(int index) {
        JsonObject item = matchItemLists.getValueAsObject(index);
        if (!item.has("enchantments")) return Map.of();
        Map<String, JsonElement> enchantments = item.getAsJsonObject("enchantments").asMap();
        Map<String, Integer> enchantmentsMap = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry: enchantments.entrySet()) {
            enchantmentsMap.put(entry.getKey(), entry.getValue().getAsInt());
        }
        return enchantmentsMap;
    }

    public List<String> getEnchantList(int index) {
        Map<String, Integer> enchantmentsMap = getMatchItemEnchantments(index);
        return Item.getEnchantmentsListStr(enchantmentsMap);
    } 

    public void setMatchItemEnchantments(int index, List<String> enchantments) {
        Map<String, Integer> enchantmentsMap = Item.parseEnchantments(enchantments);
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("enchantments");
        item.add("enchantments", getGson().toJsonTree(enchantmentsMap));
    }

    public String getMatchItemDescription(int index) {
        JsonElement item = matchItemLists.getRaw(index);
        if (!item.isJsonObject()) return "";
        JsonElement description = item.getAsJsonObject().get("description");
        return description != null && description.isJsonPrimitive() ? description.getAsString() : "";
    }

    public void setMatchItemDescription(int index, String description) {
        JsonObject item = matchItemLists.getValue().get(index).getAsJsonObject();
        item.remove("description");
        item.addProperty("description", description);
    }
}

class Item {
    public static final Pattern enchantmentPattern = Pattern.compile("^(?:minecraft:)?([^:]+)(?::(\\d+))?$");
    public String description = "";
    public boolean enabled = true;
    public String name = "";
    public String id = "";
    public int durability = 0;
    public List<String> tags = new ArrayList<>();
    public int minEnchantRequir = -1;
    public Map<String, Integer> enchantments = new HashMap<>();

    public Item(boolean enabled, String description, String name, String id, int durability, List<String> tags, int minEnchantRequir, Map<String, Integer> enchantments) {
        this.enabled = enabled;
        this.description = description;
        this.name = name;
        this.id = id;
        this.durability = durability;
        this.tags = tags;
        this.minEnchantRequir = minEnchantRequir;
        this.enchantments = enchantments;
    }

    public Item() {}

    public static List<String> parseTags(String tagsStr) {
        List<String> tags = StringUtil.strToList(tagsStr);
        tags.removeIf(tag -> !tag.equals("*") && !tag.startsWith("#"));
        return tags;
    }

    public static JsonArray parseTagsJsonArray(String tagsStr) {
        List<String> tags = StringUtil.strToList(tagsStr);
        JsonArray jsonArray = new JsonArray();
        for (String tag : tags) {
            if (tag.equals("*") || tag.startsWith("#")) {
                jsonArray.add(tag);
            }
        }
        return jsonArray;
    }

    public static Map<String, Integer> parseEnchantments(List<String> enchantments) {
        Map<String, Integer> enchantmentsMap = new HashMap<>();
        for (String ent: enchantments) {
            Matcher matcher = enchantmentPattern.matcher(ent);
            if (!matcher.find()) {
                AutoDrop.LOGGER.warn("invalidFormat: `{}`", ent);
                continue;
            }
            String name = matcher.group(1);
            String levelStr = matcher.group(2);
            int level = levelStr != null ? Integer.valueOf(levelStr) : 1;

            enchantmentsMap.put(name, level);
        }
        return enchantmentsMap;
    }

    public static List<String> getEnchantmentsListStr(Map<String, Integer> enchantments) {
        List<String> list = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : enchantments.entrySet()) {
            list.add(entry.getKey() + ":" + entry.getValue());
        }
        return list;
    }
}

enum ThrowWay {
    ROTATION,
    DIRECTION,
    PLAYER
}

enum Direction {
    UP, DOWN,
    EAST, WEST, NORTH, SOUTH,
    LOOKING
}
