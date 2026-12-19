package cn.taotxi.Makemoney.util.game;

import java.util.List;

import cn.taotxi.Makemoney.util.StringUtil;
import net.minecraft.world.item.ItemStack;

public class ItemStackUtil {
    public static String getId(ItemStack item) {
        return item.typeHolder().getRegisteredName();
    }

    public static String getName(ItemStack item) {
        // 沿用原版自定义名、成书标题、翻译名的回退顺序，保留组件参数和字面文本。
        return item.getHoverName().getString();
    }

    public static boolean equalName(ItemStack item, String name) {
        if (item.isEmpty()) return false;
        return StringUtil.regMatch(getName(item), name);
    }

    public static boolean equalId(ItemStack item, String id) {
        if (item.isEmpty()) return false;
        return StringUtil.regMatch(getId(item), id);
    }

    public static boolean equalIdWithDefaultNamespace(ItemStack item, String id) {
        if (item.isEmpty()) return false;
        return StringUtil.regMatch(getId(item), withDefaultNamespace(id));
    }

    public static boolean IdStartsWithName(ItemStack item, String id) {
        return getId(item).startsWith(id);
    }

    public static boolean IdEndsWithName(ItemStack item, String id) {
        return getId(item).endsWith(id);
    }

    public static List<String> getTags(ItemStack item) {
        return item.tags().map(tagKey -> "#" + tagKey.location().toString()).toList();
    }

    public static boolean isTag(String tag) {
        return tag.startsWith("#");
    }

    public static boolean hasNamespace(String namespace, String id) {
        return id.startsWith(namespace + ":");
    }

    public static boolean hasDefaultNamespace(String id) {
        return hasNamespace("minecraft", id);
    }

    public static String withNamespace(String namespace, String id) {
        if (StringUtil.isRegex(id)) {
            return id;
        };

        if (hasNamespace(namespace, id)) {
            return id;
        }
        return namespace + ":" + id;
    }

    public static String withDefaultNamespace(String id) {
        int index = id.indexOf(":");
        if (index != -1 && index != 0 && index != id.length() - 1) {
            return id;
        }
        return withNamespace("minecraft", id);
    }

    public static String tagWithDefaultNamespace(String tag) {
        String rawTag = tag.substring(1);
        return "#" + withDefaultNamespace(rawTag);
    }

    public static String withoutDefaultNamespace(String id) {
        return id.replace("minecraft:", "");
    }

    
}
