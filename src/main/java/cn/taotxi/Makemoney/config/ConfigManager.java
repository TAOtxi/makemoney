package cn.taotxi.Makemoney.config;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import cn.taotxi.Makemoney.Makemoney;
import cn.taotxi.Makemoney.config.type.IConfigBase;

// TODO: 配置文件不再存储为JsonElement的形式
public class ConfigManager {
    public String MODULE_NAME;
    private final List<IConfigBase<?>> options;
    private JsonObject config;
    private JsonObject savedConfig;

    public ConfigManager(String moduleName) {
        MODULE_NAME = moduleName;
        options = new ArrayList<>();
    }

    public ConfigManager addOption(IConfigBase<?> option) {
        options.add(option);
        return this;
    }

    private JsonObject createDefaultConfig() {
        JsonObject defaultConfig = new JsonObject();
        for (IConfigBase<?> option : options) {
            defaultConfig.add(option.getKey(), getGson().toJsonTree(option.getDefaultValue()));
        }
        return defaultConfig;
    };

    public void loadConfig() {
        JsonObject defaultConfig = createDefaultConfig();
        config = ConfigMaker
            .loadConfig(MODULE_NAME, defaultConfig)
            .getAsJsonObject();

        savedConfig = config.deepCopy();

        boolean invalid = false;
        for (IConfigBase<?> option : options) {
            String key = option.getKey();
            JsonElement value = config.get(key);
            if (value == null) {
                config.add(key, defaultConfig.get(key).deepCopy());
            } else if (!accepts(option.getDefaultValue(), value) || !isValidOption(key, value)) {
                invalid = true;
                Makemoney.LOGGER.warn("Invalid value for {}.{}, using fallback", MODULE_NAME, key);
                config.add(key, invalidValue(key, defaultConfig.get(key).deepCopy()));
            }
        }

        pruneUnusedFields(defaultConfig);
        if (!invalid || ConfigMaker.backupBrokenConfig(MODULE_NAME)) {
            saveIfChanged();
        }
    }

    // 通过通用类型检查后，模块还可以校验枚举等有明确取值范围的选项。
    protected boolean isValidOption(String key, JsonElement value) {
        return true;
    }

    // 安全相关的选项可以提供比新安装时更保守的恢复值。
    protected JsonElement invalidValue(String key, JsonElement defaultValue) {
        return defaultValue;
    }

    private static boolean accepts(Object defaultValue, JsonElement value) {
        if (defaultValue instanceof JsonArray) return value.isJsonArray();
        if (defaultValue instanceof JsonObject) return value.isJsonObject();
        if (!value.isJsonPrimitive()) return false;
        // 兼容旧文件中以字符串保存的布尔值和数值，拒绝溢出和非有限数。
        try {
            return switch (defaultValue) {
                case Boolean ignored -> "true".equalsIgnoreCase(value.getAsString())
                    || "false".equalsIgnoreCase(value.getAsString());
                case Integer ignored -> {
                    if (value.getAsJsonPrimitive().isString()) Integer.parseInt(value.getAsString());
                    else value.getAsBigDecimal().intValueExact();
                    yield true;
                }
                case Float ignored -> Float.isFinite(value.getAsFloat());
                case Double ignored -> Double.isFinite(value.getAsDouble());
                default -> true;
            };
        } catch (NumberFormatException | ArithmeticException e) {
            return false;
        }
    }

    // 清理配置文件里已经没有对应 option 的字段（旧版本遗留）
    private void pruneUnusedFields(JsonObject defaultConfig) {
        // 没有注册任何 option 时不做清理，避免把整个配置文件清空
        if (options.isEmpty()) {
            return;
        }

        List<String> unusedKeys = new ArrayList<>();
        for (String key : config.keySet()) {
            if (!defaultConfig.has(key)) {
                unusedKeys.add(key);
            }
        }
        if (unusedKeys.isEmpty()) {
            return;
        }

        unusedKeys.forEach(config::remove);
        Makemoney.LOGGER.info("Removed unused config field of {}: {}", MODULE_NAME, unusedKeys);
    }

    public void reloadConfig() {
        loadConfig();

        for (IConfigBase<?> option : options) {
            option.triggerConfigChange();
        }
    }
    
    public void saveConfig() {
        if (ConfigMaker.saveConfig(MODULE_NAME, config)) {
            savedConfig = config.deepCopy();
        }
    }

    public boolean saveIfChanged() {
        // 嵌套数组和对象允许原地修改，不能只靠顶层 setter 的调用判定改动。
        if (config.equals(savedConfig)) return false;
        saveConfig();
        return true;
    }

    public void resetConfig() {
        JsonObject defaultConfig = createDefaultConfig();
        config = defaultConfig.deepCopy();
        saveConfig();

        for (IConfigBase<?> option : options) {
            option.triggerConfigChangeDefault();
        }
    }

    public static Gson getGson() {
        return ConfigMaker.gson;
    }

    public boolean has(String key) {
        return config.has(key);
    }

    public JsonElement get(String key) {
        return config.get(key);
    }

    public ConfigManager set(String key, JsonElement value) {
        config.add(key, value);
        return this;
    }

    public static List<String> jsonArrayToListStr(JsonArray jsonArray) {
        return jsonArray.asList().stream().map(JsonElement::getAsString).collect(Collectors.toList());
    }

    public static List<Integer> jsonIntToList(JsonArray jsonArray) {
        return jsonArray.asList().stream().map(JsonElement::getAsInt).collect(Collectors.toList());
    }

    public static <T> List<T> jsonToList(JsonArray jsonArray, Class<T> type) {
        return jsonArray.asList().stream().map(jsonElement -> getGson().fromJson(jsonElement, type)).collect(Collectors.toList());
    }
}
