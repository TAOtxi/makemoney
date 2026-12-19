package cn.taotxi.Makemoney.module.AutoDrop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import cn.taotxi.Makemoney.util.StringUtil;
import cn.taotxi.Makemoney.util.game.EnchantmentHelper;
import cn.taotxi.Makemoney.util.game.ItemStackUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/** 只在配置变化时构建索引。精确 ID 规则和通用规则均为“任意一条通过”。 */
final class DropRules {
    private final Map<String, List<Rule>> byId = new HashMap<>();
    private final List<Rule> general = new ArrayList<>();

    boolean isEmpty() {
        return byId.isEmpty() && general.isEmpty();
    }

    void add(Item item) {
        Rule rule = new Rule(item);
        if (item.id.equals("*") || rule.idPattern != null) {
            general.add(rule);
        } else {
            byId.computeIfAbsent(item.id, id -> new ArrayList<>()).add(rule);
        }
    }

    boolean matches(ItemStack stack) {
        String id = ItemStackUtil.getId(stack);
        List<Rule> exact = byId.get(id);
        if (exact == null && general.isEmpty()) return false;
        Candidate candidate = new Candidate(stack);
        return (exact != null && candidate.matches(id, exact)) || candidate.matches(id, general);
    }

    private record Rule(Item item, Pattern idPattern, Pattern namePattern,
                        List<TagKey<net.minecraft.world.item.Item>> tags) {
        Rule(Item item) {
            this(item, compile(item.id), compile(item.name), item.tags.stream()
                .map(tag -> TagKey.create(Registries.ITEM, Identifier.parse(tag.substring(1))))
                .toList());
        }

        private static Pattern compile(String value) {
            return StringUtil.isRegex(value) ? Pattern.compile(StringUtil.getRawRegex(value)) : null;
        }

        boolean matchesTags(ItemStack stack) {
            if (tags.isEmpty()) return true;
            for (var tag : tags) {
                if (stack.is(tag)) return true;
            }
            return false;
        }

        boolean matchesDurability(ItemStack stack) {
            if (item.durability == 0) return true;
            if (!stack.isDamageableItem()) return false;
            return switch (item.durability) {
                case -1 -> stack.getDamageValue() == 0;
                case -2 -> stack.getDamageValue() > 0;
                default -> stack.getMaxDamage() - stack.getDamageValue() >= item.durability;
            };
        }
    }

    // 同一个栈的名称和附魔只在需要时读取一次，不跨槽位、世界或配置变化缓存。
    private static final class Candidate {
        private final ItemStack stack;
        private String name;
        private Map<String, Integer> enchantments;

        Candidate(ItemStack stack) {
            this.stack = stack;
        }

        boolean matches(String id, List<Rule> rules) {
            for (Rule rule : rules) {
                if (rule.idPattern != null && !rule.idPattern.matcher(id).matches()) continue;
                if (!rule.matchesDurability(stack) || !rule.matchesTags(stack)) continue;
                if (!rule.item.name.equals("*")) {
                    if (name == null) name = ItemStackUtil.getName(stack);
                    if (rule.namePattern == null ? !name.equals(rule.item.name) : !rule.namePattern.matcher(name).matches()) {
                        continue;
                    }
                }
                if (matchesEnchantments(rule.item)) return true;
            }
            return false;
        }

        private boolean matchesEnchantments(Item item) {
            if (item.enchantments.isEmpty() || item.minEnchantRequir == 0) return true;
            int remaining = item.minEnchantRequir == -1 ? item.enchantments.size() : item.minEnchantRequir;
            if (remaining > item.enchantments.size()) return false;
            if (enchantments == null) enchantments = EnchantmentHelper.getEnchantments(stack);
            if (remaining > enchantments.size()) return false;
            for (var entry : enchantments.entrySet()) {
                Integer minLevel = item.enchantments.get(entry.getKey());
                if (minLevel != null && entry.getValue() >= minLevel && --remaining == 0) return true;
            }
            return false;
        }
    }
}
