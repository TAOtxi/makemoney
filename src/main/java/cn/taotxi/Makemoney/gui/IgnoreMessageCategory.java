package cn.taotxi.Makemoney.gui;

import java.util.List;

import com.google.common.collect.ImmutableList;

import cn.taotxi.Makemoney.config.type.ConfigArray;
import cn.taotxi.Makemoney.module.NineteenWorld.IgnoreMessage;
import cn.taotxi.Makemoney.module.NineteenWorld.NineteenWorldConfig;
import cn.taotxi.Makemoney.util.T;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import dev.isxander.yacl3.gui.OptionListWidget;
import dev.isxander.yacl3.gui.YACLScreen;
import net.minecraft.network.chat.Component;

final class IgnoreMessageCategory implements ConfigCategory {
    private final NineteenWorldConfig config = NineteenWorldConfig.getInstance();
    private ConfigArray<String> active = config.ignoreWhitelistMode.getValue() ? config.ignoreWhitelist : config.ignoreList;
    private final Option<Boolean> enabled = Factory.addToggleOption(
            T.tl("ignore.enabled"), T.tl("ignore.enabled.desc"),
            config.ignoreEnabled.getDefaultValue(), config.ignoreEnabled::getValue, config.ignoreEnabled::setValue);

    // YACL 在创建屏幕时注册编辑监听器，切换时保留同一个编辑器，只更换读写目标。
    private final ListOption<String> rules = ListOption.<String>createBuilder()
            .name(T.tl("ignore.rules"))
            .description(OptionDescription.of(
                    T.tl("ignore.blacklist"), T.tl("ignore.blacklist.desc"),
                    T.tl("ignore.whitelist"), T.tl("ignore.whitelist.desc")))
            .binding(List.of(), () -> active.getValueAsList(), values -> active.setValue(values))
            .initial("")
            .controller(StringControllerBuilder::create)
            .build();
    private final ImmutableList<OptionGroup> blacklist = createGroups(false);
    private final ImmutableList<OptionGroup> whitelist = createGroups(true);

    @Override
    public Component name() {
        return T.tl("ignore");
    }

    @Override
    public Component tooltip() {
        return T.tl("ignore.desc");
    }

    @Override
    public ImmutableList<OptionGroup> groups() {
        return active == config.ignoreWhitelist ? whitelist : blacklist;
    }

    private ImmutableList<OptionGroup> createGroups(boolean useWhitelist) {
        var controls = OptionGroup.createBuilder()
                .name(name())
                .description(OptionDescription.of(tooltip()))
                .option(enabled)
                .option(ButtonOption.createBuilder()
                        .name(T.tl("ignore.mode"))
                        .text(T.tl(useWhitelist ? "ignore.whitelist" : "ignore.blacklist"))
                        .description(OptionDescription.of(T.tl("ignore.mode.desc")))
                        .action((screen, option) -> {
                            applyEdits();
                            config.ignoreWhitelistMode.setValue(!useWhitelist);
                            active = useWhitelist ? config.ignoreList : config.ignoreWhitelist;
                            refresh(screen);
                        })
                        .build());
        if (!useWhitelist) {
            controls.option(ButtonOption.createBuilder()
                    .name(T.tl("ignore.preset"))
                    .description(OptionDescription.of(T.tl("ignore.preset.desc")))
                    .action((screen, option) -> {
                        applyEdits();
                        IgnoreMessage.addPresetIgnoreList();
                        refresh(screen);
                    })
                    .build());
        }
        String clear = useWhitelist ? "ignore.clearWhitelist" : "ignore.clearBlacklist";
        controls.option(ButtonOption.createBuilder()
                .name(T.tl(clear))
                .description(OptionDescription.of(T.tl(clear + ".desc")))
                .action((screen, option) -> rules.requestSetDefault())
                .build());
        return ImmutableList.of(controls.build(), rules);
    }

    private void applyEdits() {
        // 在切换绑定前只提交本页，避免保存其他分页的草稿。
        enabled.applyValue();
        rules.applyValue();
    }

    private void refresh(YACLScreen screen) {
        config.saveIfChanged();
        rules.forgetPendingValue();
        // 列表自身只刷新规则行，还需让当前分页重读模式按钮、预设和清空操作。
        if (screen != null) {
            screen.tabManager.getCurrentTab().visitChildren(widget -> {
                if (widget instanceof OptionListWidget list) list.refreshOptions();
            });
        }
    }
}
