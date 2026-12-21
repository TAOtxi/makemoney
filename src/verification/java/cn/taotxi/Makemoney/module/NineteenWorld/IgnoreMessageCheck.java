package cn.taotxi.Makemoney.module.NineteenWorld;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.google.gson.JsonNull;

public final class IgnoreMessageCheck {
    public static void run(Path file) throws IOException {
        // 升级前只有一个屏蔽列表。第一次打开后应保留开关和规则，默认仍使用黑名单。
        Files.createDirectories(file.getParent());
        Files.writeString(file, """
            {"ignoreEnabled":true,"ignoreList":["广告","^公告$"]}
            """);
        var config = NineteenWorldConfig.getInstance();
        config.loadConfig();
        IgnoreMessage.initialize();
        assert !config.ignoreWhitelistMode.getValue() && config.ignoreWhitelist.size() == 0;
        assert IgnoreMessage.hasActiveRules();
        check("一条广告", true);
        check("公告", true);
        check("公告更新", false);

        config.ignoreWhitelistMode.enable();
        assert IgnoreMessage.hasActiveRules();
        check("维护通知", true);
        config.ignoreWhitelist.setValue(List.of("", "["));
        config.ignoreWhitelist.add(JsonNull.INSTANCE);
        check("维护通知", true);
        config.ignoreWhitelist.setValue(List.of("维护", "^公告$"));
        check("维护通知", false);
        check("公告", false);
        check("一条广告", true);
        check("普通消息", true);

        config.saveConfig();
        config.ignoreWhitelistMode.disable();
        check("公告", true);
        check("普通消息", false);
        config.ignoreList.clear();
        config.ignoreWhitelist.clear();
        assert !IgnoreMessage.hasActiveRules();
        check("公告", false);

        config.reloadConfig();
        assert config.ignoreWhitelistMode.getValue();
        assert config.ignoreList.getValueAsList().equals(List.of("广告", "^公告$"));
        assert config.ignoreWhitelist.getValueAsList().equals(List.of("维护", "^公告$"));
        check("维护通知", false);
        check("普通消息", true);
        IgnoreMessage.addPresetIgnoreList();
        int size = config.ignoreList.size();
        IgnoreMessage.addPresetIgnoreList();
        assert size > 2 && config.ignoreList.size() == size;
        assert config.ignoreWhitelist.getValueAsList().equals(List.of("维护", "^公告$"));
        config.ignoreList.clear();
        check("公告", false);
        check("普通消息", true);
        config.ignoreEnabled.disable();
        assert !IgnoreMessage.hasActiveRules();
        check("普通消息", false);
        config.ignoreEnabled.enable();
        config.ignoreWhitelistMode.disable();
        config.ignoreList.add("广告");
        config.ignoreWhitelist.clear();
        check("一条广告", true);
        check("维护通知", false);
        config.ignoreEnabled.disable();
        check("一条广告", false);
    }

    private static void check(String message, boolean ignored) {
        var callback = new CallbackInfo("handleSystemChat", true);
        if (IgnoreMessage.hasActiveRules()) IgnoreMessage.handleChatMessage(message, callback);
        assert callback.isCancelled() == ignored : message;
        assert IgnoreMessage.isIgnored(message) == ignored : message;
    }
}
