package cn.taotxi.Makemoney.module.NineteenWorld;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import cn.taotxi.Makemoney.util.MLogger;

public class IgnoreMessage {
    public static final String MODULE_NAME = "ignoremessage";
    private static final MLogger logger = new MLogger(MODULE_NAME);
    private static final NineteenWorldConfig CONFIG = NineteenWorldConfig.getInstance();
    private static List<Pattern> blacklist = List.of();
    private static List<Pattern> whitelist = List.of();

    public static void initialize() {
        CONFIG.ignoreList.onChange((oldValue, rules) -> blacklist = compile(CONFIG.ignoreList.getKey(), rules));
        CONFIG.ignoreWhitelist.onChange((oldValue, rules) -> whitelist = compile(CONFIG.ignoreWhitelist.getKey(), rules));
        CONFIG.ignoreList.triggerConfigChange();
        CONFIG.ignoreWhitelist.triggerConfigChange();
    }

    private static List<Pattern> compile(String key, JsonArray rules) {
        List<Pattern> patterns = new ArrayList<>();
        for (int i = 0; i < rules.size(); i++) {
            JsonElement rule = rules.get(i);
            if (!rule.isJsonPrimitive() || rule.getAsString().isEmpty()) continue;
            try {
                patterns.add(Pattern.compile(rule.getAsString()));
            } catch (PatternSyntaxException e) {
                logger.warn("Invalid regular expression in {}: {}", key + "[" + i + "]", e.getMessage());
            }
        }
        return patterns;
    }

    public static boolean hasActiveRules() {
        // 空白名单也必须进入过滤流程，否则 Mixin 的快速返回会放行全部消息。
        return CONFIG.ignoreEnabled.getValue() && (CONFIG.ignoreWhitelistMode.getValue() || !blacklist.isEmpty());
    }

    public static boolean isIgnored(String message) {
        if (!CONFIG.ignoreEnabled.getValue()) return false;
        boolean whitelistMode = CONFIG.ignoreWhitelistMode.getValue();
        for (Pattern pattern : whitelistMode ? whitelist : blacklist) {
            if (pattern.matcher(message).find()) return !whitelistMode;
        }
        return whitelistMode;
    }

    public static void handleChatMessage(String message, CallbackInfo ci) {
        if (isIgnored(message)) {
            ci.cancel();
        }
    }
    
    public static void addPresetIgnoreList() {
        List<String> list = List.of(
            "^\\[拾玖福彩\\]",
            "^Server\\s?已为你打开了",
            "^【猜单词游戏】|^拾玖喵不太认识这个单词|^提示：|^用 /word|^当前词库：|^-----------",
            "^地震|^ 20\\d{2}年\\d{2}月\\d{2}日 \\d{2}时\\d{2}分\\d{2}秒 发生|^ (?:震中|震级|深度|最大震度|海啸信息|最大烈度|更新时间)|^紧急地震|^中国地震|^台湾地震",
            "^拾玖喵小道消息",
            "^拾玖喵次元口袋",
            "^别忘了去看看，奖励多多别错过喵~",
            "^$",
            "^输入/show来向大家炫耀你的物品吧喵~",
            "^\\[.\\] (?:拾玖型扫地机器人|深渊已|东西被扫走了|垃圾桶清空了)",
            "^\\w{1,16} 从 \\w+ 切换到 \\w+",
            "^\\w{1,16}(?:(?:退出|加入)了游戏| joined \\w+| was disconnected| 离开了 \\w+)",
            "^<\\w{1,16}> (?:\\d+(?:\\.\\d+)?|all)$"
        );
        // 一次加入全部预设，避免每追加一条就重新编译整个列表。
        var existing = new HashSet<>(CONFIG.ignoreList.getValueAsList());
        var merged = CONFIG.ignoreList.getValue().deepCopy();
        for (String pattern : list) {
            if (existing.add(pattern)) merged.add(pattern);
        }
        if (merged.size() != CONFIG.ignoreList.size()) CONFIG.ignoreList.setValue(merged);
    }
}
