package cn.taotxi.Makemoney.module.MessageCommand;

import java.util.List;
import java.util.regex.Pattern;

import com.google.gson.JsonObject;

import cn.taotxi.Makemoney.config.ConfigManager;
import cn.taotxi.Makemoney.config.type.ConfigArray;
import cn.taotxi.Makemoney.config.type.ConfigBoolean;

public class MessageCommandConfig extends ConfigManager {
    private static MessageCommandConfig instance = null;

    public static MessageCommandConfig getInstance() {
        if (instance == null) {
            instance = new MessageCommandConfig(MessageCommand.MODULE_NAME);
        }
        return instance;
    }

    public MessageCommandConfig(String moduleName) {
        super(moduleName);
    }

    public final ConfigBoolean  enabled                 = new ConfigBoolean("enabled", false, "开关", this);
    public final ConfigArray<MessageRule> messageRules  = new ConfigArray<MessageRule>("messageRules", "消息规则", this, MessageRule.class);

    public void cleanRule() {
        messageRules.clear();
    }

    public void removeRule(int index) {
        messageRules.remove(index);
    }

    public MessageRule getRule(int index) {
        return messageRules.get(index);
    }

    public List<MessageRule> getRules() {
        return messageRules.getValueAsList();
    }

    public void addRule(MessageRule rule) {
        try {
            Pattern.compile(rule.matcher);
        } catch (Exception e) {
            MessageCommand.logger.error("Invalid matcher: {}", rule.matcher);
            return;
        }

        messageRules.addTop(rule);
    }

    public void addRule() {
        addRule(new MessageRule());
    }

    public MessageRule getDefaultRule() {
        return new MessageRule();
    }

    // 手写或旧版规则可能缺少字段。读取时不回写，缺失开关的规则默认停用。
    private String readField(int index, String key) {
        JsonObject rule = messageRules.getValueAsObject(index);
        var field = rule.get(key);
        return field != null && field.isJsonPrimitive() ? field.getAsString() : "";
    }

    public boolean getRuleEnabled(int index) {
        return Boolean.parseBoolean(readField(index, "enabled"));
    }

    public void setRuleEnabled(int index, boolean enabled) {
        messageRules.getValueAsObject(index).addProperty("enabled", enabled);
    }

    public String getRuleMatcher(int index) {
        return readField(index, "matcher");
    }

    public void setRuleMatcher(int index, String matcher) {
        messageRules.getValueAsObject(index).addProperty("matcher", matcher);
    }

    public String getRuleCommand(int index) {
        return readField(index, "command");
    }

    public void setRuleCommand(int index, String command) {
        messageRules.getValueAsObject(index).addProperty("command", command);
    }

    public String getRuleDescription(int index) {
        return readField(index, "description");
    }

    public void setRuleDescription(int index, String description) {
        messageRules.getValueAsObject(index).addProperty("description", description);
    }
}

class MessageRule {
    public String description;
    public boolean enabled;
    public String matcher;
    public String command;

    public MessageRule() {
        this("", "");
    }

    public MessageRule(String matcher, String command) {
        this(matcher, command, "Match Rule");
    }

    public MessageRule(String matcher, String command, String description) {
        enabled = true;
        this.matcher = matcher;
        this.command = command;
        this.description = description;
    }
}