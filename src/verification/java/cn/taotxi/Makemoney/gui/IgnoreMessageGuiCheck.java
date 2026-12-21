package cn.taotxi.Makemoney.gui;

import java.util.List;

import cn.taotxi.Makemoney.module.NineteenWorld.IgnoreMessage;
import cn.taotxi.Makemoney.module.NineteenWorld.NineteenWorldConfig;
import cn.taotxi.Makemoney.util.T;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;

public final class IgnoreMessageGuiCheck {
    @SuppressWarnings("unchecked")
    public static void run() {
        var config = NineteenWorldConfig.getInstance();
        config.resetConfig();
        config.ignoreEnabled.enable();
        var groups = ConfigScreen.createIgnoreMessageCategory(null).build().groups();
        var controls = groups.stream().filter(g -> g.name().equals(T.tl("ignore"))).findFirst().orElseThrow().options();
        var mode = (Option<Boolean>) controls.stream()
            .filter(o -> o.name().equals(T.tl("ignore.mode"))).findFirst().orElseThrow();
        var blacklist = (ListOption<String>) groups.stream()
            .filter(g -> g.name().equals(T.tl("ignore.blacklist"))).findFirst().orElseThrow();
        var whitelist = (ListOption<String>) groups.stream()
            .filter(g -> g.name().equals(T.tl("ignore.whitelist"))).findFirst().orElseThrow();

        // 在两次列表编辑之间切换模式，统一应用后核对实际磁盘内容。
        blacklist.requestSet(List.of("广告"));
        mode.requestSet(true);
        whitelist.requestSet(List.of("公告"));
        assert !config.ignoreWhitelistMode.getValue();
        mode.applyValue();
        blacklist.applyValue();
        whitelist.applyValue();
        config.saveIfChanged();
        config.reloadConfig();
        assert config.ignoreList.getValueAsList().equals(List.of("广告"));
        assert config.ignoreWhitelist.getValueAsList().equals(List.of("公告"));
        assert !IgnoreMessage.isIgnored("公告") && IgnoreMessage.isIgnored("普通消息");

        var clearBlack = (ButtonOption) controls.stream()
            .filter(o -> o.name().equals(T.tl("ignore.clearBlacklist"))).findFirst().orElseThrow();
        clearBlack.action().accept(null, clearBlack);
        assert blacklist.pendingValue().isEmpty() && whitelist.pendingValue().equals(List.of("公告"));
        blacklist.forgetPendingValue();
        assert blacklist.pendingValue().equals(List.of("广告"));

        var clearWhite = (ButtonOption) controls.stream()
            .filter(o -> o.name().equals(T.tl("ignore.clearWhitelist"))).findFirst().orElseThrow();
        clearWhite.action().accept(null, clearWhite);
        assert whitelist.pendingValue().isEmpty() && blacklist.pendingValue().equals(List.of("广告"));
        whitelist.applyValue();
        assert IgnoreMessage.isIgnored("公告") && config.ignoreList.size() == 1;
    }
}
