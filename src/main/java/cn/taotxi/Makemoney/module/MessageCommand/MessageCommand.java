package cn.taotxi.Makemoney.module.MessageCommand;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cn.taotxi.Makemoney.util.MLogger;
import cn.taotxi.Makemoney.util.Message;

public class MessageCommand {
    public static final String MODULE_NAME = "messagecommand";
    public static final MLogger logger = new MLogger(MODULE_NAME);
    private static final MessageCommandConfig CONFIG = MessageCommandConfig.getInstance();

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{(\\d+)(?::([^}]*))?\\}");
    private static List<CompiledRule> rules = List.of();

    public static void initialize() {
        CONFIG.loadConfig();
        CONFIG.messageRules.onChange((oldValue, newValue) -> reloadRules());
        reloadRules();
    }

    private static void reloadRules() {
        List<CompiledRule> next = new ArrayList<>();
        for (int i = 0; i < CONFIG.messageRules.size(); i++) {
            if (!CONFIG.messageRules.getRaw(i).isJsonObject() || !CONFIG.getRuleEnabled(i)) continue;
            String regex = CONFIG.getRuleMatcher(i);
            String command = CONFIG.getRuleCommand(i);
            // 空正则能命中所有消息，未填完的规则不能意外执行命令。
            if (regex.isEmpty() || command.isEmpty()) continue;
            try {
                next.add(CompiledRule.compile(regex, command));
            } catch (IllegalArgumentException e) {
                // 单条错误不能阻止其他规则加载，也不能让客户端启动失败。
                logger.warn("Skipping messageRules[{}]: {}", i, e.getMessage());
            }
        }
        rules = List.copyOf(next);
    }

    public static boolean hasActiveRules() {
        return !rules.isEmpty() && CONFIG.enabled.getValue();
    }

    public static void onMessage(String message) {
        if (!hasActiveRules()) return;
        for (CompiledRule rule : rules) {
            Matcher match = rule.pattern.matcher(message);
            if (!match.find()) continue;
            try {
                String command = rule.render(match);
                if (!command.isEmpty()) Message.sendMessage(command);
            } catch (RuntimeException e) {
                logger.error("Failed to execute message rule '{}'", rule.pattern, e);
            }
        }
    }

    private record Placeholder(int start, int end, int group, String fallback) {}

    record CompiledRule(Pattern pattern, String template, List<Placeholder> placeholders) {
        static CompiledRule compile(String regex, String template) {
            Pattern pattern = Pattern.compile(regex);
            int groups = pattern.matcher("").groupCount();
            List<Placeholder> placeholders = new ArrayList<>();
            Matcher matcher = PLACEHOLDER.matcher(template);
            while (matcher.find()) {
                int group = Integer.parseInt(matcher.group(1));
                if (group > groups) {
                    throw new IllegalArgumentException("No group " + group + " in pattern " + regex);
                }
                String fallback = matcher.group(2);
                placeholders.add(new Placeholder(matcher.start(), matcher.end(), group, fallback == null ? "" : fallback));
            }
            return new CompiledRule(pattern, template, List.copyOf(placeholders));
        }

        String render(Matcher match) {
            if (placeholders.isEmpty()) return template;
            StringBuilder result = new StringBuilder(template.length());
            int start = 0;
            for (Placeholder slot : placeholders) {
                String value = match.group(slot.group);
                // 捕获内容按原文插入，美元符号和反斜线不再参与替换语法。
                result.append(template, start, slot.start).append(value == null ? slot.fallback : value);
                start = slot.end;
            }
            return result.append(template, start, template.length()).toString();
        }
    }
}
