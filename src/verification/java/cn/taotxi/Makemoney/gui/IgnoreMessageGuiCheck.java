package cn.taotxi.Makemoney.gui;

import java.util.List;

import cn.taotxi.Makemoney.module.NineteenWorld.IgnoreMessage;
import cn.taotxi.Makemoney.module.NineteenWorld.NineteenWorldConfig;
import cn.taotxi.Makemoney.util.T;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;

public final class IgnoreMessageGuiCheck {
    private ConfigCategory page;

    public static void run() {
        new IgnoreMessageGuiCheck().checkSwitching();
    }

    private void open() {
        page = new IgnoreMessageCategory();
    }

    private Option<?> control(String key) {
        return page.groups().stream().filter(group -> group.name().equals(T.tl("ignore")))
                .flatMap(group -> group.options().stream())
                .filter(option -> option.name().equals(T.tl(key))).findFirst().orElse(null);
    }

    private void click(String key) {
        var button = (ButtonOption) control(key);
        button.action().accept(null, button);
    }

    @SuppressWarnings("unchecked")
    private ListOption<String> editor(boolean whitelist) {
        var lists = page.groups().stream().filter(ListOption.class::isInstance).toList();
        assert lists.size() == 1;
        assert lists.getFirst().name().equals(T.tl("ignore.rules"));
        assert (control("ignore.clearBlacklist") == null) == whitelist;
        assert (control("ignore.clearWhitelist") != null) == whitelist;
        assert (control("ignore.preset") == null) == whitelist;
        return (ListOption<String>) lists.getFirst();
    }

    @SuppressWarnings("unchecked")
    private void checkSwitching() {
        var config = NineteenWorldConfig.getInstance();
        config.resetConfig();
        open();
        ((Option<Boolean>) control("ignore.enabled")).requestSet(true);
        editor(false).requestSet(List.of("广告"));
        click("ignore.mode");
        assert config.ignoreWhitelistMode.getValue() && IgnoreMessage.isIgnored("公告");
        assert editor(true).pendingValue().isEmpty();

        editor(true).requestSet(List.of("公告"));
        click("ignore.mode");
        assert !config.ignoreWhitelistMode.getValue();
        assert IgnoreMessage.isIgnored("广告") && !IgnoreMessage.isIgnored("普通消息");
        assert editor(false).pendingValue().equals(List.of("广告"));
        click("ignore.clearBlacklist");
        assert editor(false).pendingValue().isEmpty();
        editor(false).forgetPendingValue();
        assert editor(false).pendingValue().equals(List.of("广告"));

        editor(false).requestSet(List.of("促销"));
        click("ignore.mode");
        assert !IgnoreMessage.isIgnored("公告") && IgnoreMessage.isIgnored("普通消息");
        config.reloadConfig();
        open();
        assert config.ignoreWhitelistMode.getValue();
        assert config.ignoreList.getValueAsList().equals(List.of("促销"));
        assert editor(true).pendingValue().equals(List.of("公告"));
        click("ignore.clearWhitelist");
        assert editor(true).pendingValue().isEmpty();
        click("ignore.mode");
        assert config.ignoreWhitelist.size() == 0;
        assert editor(false).pendingValue().equals(List.of("促销"));
        assert IgnoreMessage.isIgnored("促销") && !IgnoreMessage.isIgnored("广告");
        click("ignore.preset");
        assert editor(false).pendingValue().contains("促销") && config.ignoreWhitelist.size() == 0;
    }
}
