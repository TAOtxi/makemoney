package cn.taotxi.Makemoney.gui;


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.lwjgl.glfw.GLFW;
import com.google.common.base.Function;

import cn.taotxi.Makemoney.Makemoney;
import cn.taotxi.Makemoney.config.MakemoneyConfig;
import cn.taotxi.Makemoney.config.type.ConfigArray;
import cn.taotxi.Makemoney.module.AutoDrop.AutoDropConfigGui;
import cn.taotxi.Makemoney.module.AutoFish.AutoFishConfig;
import cn.taotxi.Makemoney.module.MendingHelper.MendingHelperConfig;
import cn.taotxi.Makemoney.module.MenuClick.MenuClickConfig;
import cn.taotxi.Makemoney.module.MenuClick.MenuClickConfigGui;
import cn.taotxi.Makemoney.module.MessageCommand.MessageCommandConfig;
import cn.taotxi.Makemoney.module.MessageCommand.MessageCommandGui;
import cn.taotxi.Makemoney.module.NineteenWorld.AutoRide;
import cn.taotxi.Makemoney.module.NineteenWorld.IgnoreMessage;
import cn.taotxi.Makemoney.module.NineteenWorld.NineteenWorldConfig;
import cn.taotxi.Makemoney.module.AutoAFK.AutoAFKConfig;
import cn.taotxi.Makemoney.module.AutoAFK.AutoAFKGui;
import cn.taotxi.Makemoney.util.T;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionFlag;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import dev.isxander.yacl3.api.utils.OptionUtils;
import dev.isxander.yacl3.gui.YACLScreen;
import dev.isxander.yacl3.gui.YACLScreen.CategoryTab;
import dev.isxander.yacl3.gui.utils.GuiUtils;
import dev.isxander.yacl3.impl.utils.YACLConstants;

// TODO: 设置验证字符串字段的提示信息
public class ConfigScreen {
    private static final NineteenWorldConfig NINETEEN_WORLD_CONFIG = NineteenWorldConfig.getInstance();
    private static final AutoFishConfig AUTOFISH_CONFIG = AutoFishConfig.getInstance();
    private static final MendingHelperConfig MENDING_HELPER_CONFIG = MendingHelperConfig.getInstance();
    private static final MakemoneyConfig MAKEMONEY_CONFIG = MakemoneyConfig.getInstance();

    public static Screen getConfigScreen(Screen parent) {
        YetAnotherConfigLib.Builder builder = 
            YetAnotherConfigLib.createBuilder()
                .title(T.tl("gui.config.title"))
                .save(() -> {
                    NINETEEN_WORLD_CONFIG.saveIfChanged();
                    AUTOFISH_CONFIG.saveIfChanged();
                    MenuClickConfig.getInstance().saveIfChanged();
                    MENDING_HELPER_CONFIG.saveIfChanged();
                    MAKEMONEY_CONFIG.saveIfChanged();

                    // 这两个编辑器会原地修改嵌套对象，所有绑定应用完成后只重建一次。
                    var commands = MessageCommandConfig.getInstance();
                    if (commands.saveIfChanged()) commands.messageRules.triggerConfigChange();
                    var afk = AutoAFKConfig.getInstance();
                    if (afk.saveIfChanged()) afk.positionCheckItems.triggerConfigChange();
                });

        ConfigCategory.Builder nineteenWorldCategory = createNineteenWorldCategory(parent);
        builder.category(nineteenWorldCategory.build());

        ConfigCategory.Builder fishCategory = createFishCategory(parent);
        builder.category(fishCategory.build());

        ConfigCategory.Builder autoAFKCategory = AutoAFKGui.createAutoAFKCategory(parent);
        builder.category(autoAFKCategory.build());

        ConfigCategory.Builder ignoreMessageCategory = createIgnoreMessageCategory(parent);
        builder.category(ignoreMessageCategory.build());

        ConfigCategory.Builder messageRuleCategory = MessageCommandGui.createMessageRuleCategory(parent);
        builder.category(messageRuleCategory.build());

        ConfigCategory.Builder menuClickCategory = MenuClickConfigGui.createMenuClickConfigCategory(parent);
        builder.category(menuClickCategory.build());

        ConfigCategory.Builder moduleCategory = createConfigCategory(parent);
        builder.category(moduleCategory.build());


        YetAnotherConfigLib yacl = builder.build();
        return yacl.generateScreen(parent);
    }

    private static ConfigCategory.Builder createNineteenWorldCategory(Screen parent) {
        ConfigCategory.Builder nineteenWorldCategory = ConfigCategory.createBuilder()
                .name(T.tl("nineteenworld.name"))
                .tooltip(T.tl("nineteenworld.desc"));

        nineteenWorldCategory.option(Factory.addToggleOption(
            T.tl("rightClickRide"), 
            T.tl("rightClickRide.desc"), 
            NINETEEN_WORLD_CONFIG.rightClickRideEnabled.getDefaultValue(), 
            NINETEEN_WORLD_CONFIG.rightClickRideEnabled::getValue,
            NINETEEN_WORLD_CONFIG.rightClickRideEnabled::setValue
        ));

        nineteenWorldCategory.option(Factory.addToggleOption(
            T.tl("rightClickOpenShulkerBox.enabled"), 
            T.tl("rightClickOpenShulkerBox.enabled.desc"), 
            NINETEEN_WORLD_CONFIG.rightClickOpenShulkerBoxEnabled.getDefaultValue(), 
            NINETEEN_WORLD_CONFIG.rightClickOpenShulkerBoxEnabled::getValue,
            NINETEEN_WORLD_CONFIG.rightClickOpenShulkerBoxEnabled::setValue
        ));

        nineteenWorldCategory.option(Factory.addToggleOption(
            T.tl("tabList.sortByDisplayName"), 
            T.tl("tabList.sortByDisplayName.desc"), 
            NINETEEN_WORLD_CONFIG.tabListSortByDisplayName.getDefaultValue(), 
            NINETEEN_WORLD_CONFIG.tabListSortByDisplayName::getValue,
            NINETEEN_WORLD_CONFIG.tabListSortByDisplayName::setValue
        ));

        OptionGroup.Builder autoRideGroup = OptionGroup.createBuilder()
                .name(T.tl("autoride"))
                .description(OptionDescription.of(T.tl("autoride.desc")));

        autoRideGroup.option(Factory.addToggleOption(
                T.tl("autoride.enabled"),
                T.tl("autoride.enabled.desc"),
                false,
                AutoRide::isEnabled,
                AutoRide::setEnabled
        ));

        autoRideGroup.option(Option.<Integer>createBuilder()
                .name(T.tl("autoride.interval"))
                .description(OptionDescription.of(T.tl("autoride.interval.desc")))
                .binding(
                    NINETEEN_WORLD_CONFIG.autoRideRunInterval.getDefaultValue(),
                    NINETEEN_WORLD_CONFIG.autoRideRunInterval::getValue,
                    NINETEEN_WORLD_CONFIG.autoRideRunInterval::setValue
                )
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                    .range(1, 20)
                    .step(1)
                    .formatValue(val -> T.l(val + " tick"))
                )
                .build()
        );

        autoRideGroup.option(Option.<String>createBuilder()
                .name(T.tl("autoride.target"))
                .description(OptionDescription.of(T.tl("autoride.target.desc")))
                .binding(
                    NINETEEN_WORLD_CONFIG.autoRideTargetPlayer.getDefaultValue(),
                    NINETEEN_WORLD_CONFIG.autoRideTargetPlayer::getValue,
                    NINETEEN_WORLD_CONFIG.autoRideTargetPlayer::setValue
                )
                .controller(StringControllerBuilder::create)
                .build()
        );

        autoRideGroup.option(Factory.addToggleOption(
            T.tl("autoride.enableShakeOffPlayer"), 
            T.tl("autoride.enableShakeOffPlayer.desc"), 
            NINETEEN_WORLD_CONFIG.autoRideEnableShakeOffPlayer.getDefaultValue(),
            NINETEEN_WORLD_CONFIG.autoRideEnableShakeOffPlayer::getValue,
            NINETEEN_WORLD_CONFIG.autoRideEnableShakeOffPlayer::setValue
        ));

        nineteenWorldCategory.group(autoRideGroup.build());

        OptionGroup.Builder autoRespawnGroup = OptionGroup.createBuilder()
                .name(T.tl("autorespawn"))
                .description(OptionDescription.of(T.tl("autorespawn.desc")));

        autoRespawnGroup.option(Factory.addToggleOption(
                T.tl("autorespawn.enabled"),
                T.tl("autorespawn.enabled.desc"),
                NINETEEN_WORLD_CONFIG.autorespawnEnabled.getDefaultValue(),
                NINETEEN_WORLD_CONFIG.autorespawnEnabled::getValue,
                NINETEEN_WORLD_CONFIG.autorespawnEnabled::setValue
        ));

        autoRespawnGroup.option(Factory.addToggleOption(
                T.tl("autorespawn.runCommand"),
                T.tl("autorespawn.runCommand.desc"),
                NINETEEN_WORLD_CONFIG.runCommandWhenRespawn.getDefaultValue(),
                NINETEEN_WORLD_CONFIG.runCommandWhenRespawn::getValue,
                NINETEEN_WORLD_CONFIG.runCommandWhenRespawn::setValue
        ));

        autoRespawnGroup.option(Option.<String>createBuilder()
                .name(T.tl("autorespawn.command"))
                .description(OptionDescription.of(T.tl("autorespawn.command.desc")))
                .binding(
                    NINETEEN_WORLD_CONFIG.commandWhenRespawnToRun.getDefaultValue(),
                    NINETEEN_WORLD_CONFIG.commandWhenRespawnToRun::getValue,
                    NINETEEN_WORLD_CONFIG.commandWhenRespawnToRun::setValue
                )
                .controller(StringControllerBuilder::create)
                .build()
        );

        nineteenWorldCategory.group(autoRespawnGroup.build());

        OptionGroup.Builder updateCheckGroup = OptionGroup.createBuilder()
                .name(T.tl("updateCheck"))
                .description(OptionDescription.of(T.tl("updateCheck.desc")));

        updateCheckGroup.option(Factory.addToggleOption(
                T.tl("updateCheck.notify"),
                T.tl("updateCheck.notify.desc"),
                MAKEMONEY_CONFIG.updateNotifyEnabled.getDefaultValue(),
                MAKEMONEY_CONFIG.updateNotifyEnabled::getValue,
                MAKEMONEY_CONFIG.updateNotifyEnabled::setValue
        ));

        nineteenWorldCategory.group(updateCheckGroup.build());

        return nineteenWorldCategory;
    }

    private static ConfigCategory.Builder createFishCategory(Screen parent) {
        ConfigCategory.Builder fishCategory = ConfigCategory.createBuilder()
                .name(T.tl("fishCategory"))
                .tooltip(T.tl("fishCategory.desc"));

        OptionGroup.Builder autoFishGroup = OptionGroup.createBuilder()
                .name(T.tl("autofish.name"))
                .description(OptionDescription.of(T.tl("autofish.desc")));

        autoFishGroup.option(Factory.addToggleOption(
            T.tl("autofish.enabled"), 
            T.tl("autofish.enabled.desc"), 
            AUTOFISH_CONFIG.enabled.getDefaultValue(),
            AUTOFISH_CONFIG.enabled::getValue,
            AUTOFISH_CONFIG.enabled::setValue
        ));

        autoFishGroup.option(Factory.addToggleOption(
            T.tl("autofish.rotation"), 
            T.tl("autofish.rotation.desc"), 
            AUTOFISH_CONFIG.rotation.getDefaultValue(),
            AUTOFISH_CONFIG.rotation::getValue,
            AUTOFISH_CONFIG.rotation::setValue
        ));

        autoFishGroup.option(Factory.addToggleOption(
            T.tl("autofish.randomDelay"), 
            T.tl("autofish.randomDelay.desc"), 
            AUTOFISH_CONFIG.randomDelay.getDefaultValue(),
            AUTOFISH_CONFIG.randomDelay::getValue,
            AUTOFISH_CONFIG.randomDelay::setValue
        ));

        autoFishGroup.option(Option.<Integer>createBuilder()
                .name(T.tl("autofish.throwDelay"))
                .description(OptionDescription.of(T.tl("autofish.throwDelay.desc")))
                .binding(
                    AUTOFISH_CONFIG.throwDelay.getDefaultValue(),
                    AUTOFISH_CONFIG.throwDelay::getValue,
                    AUTOFISH_CONFIG.throwDelay::setValue
                )
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                    .range(0, 100)
                    .step(1)
                    .formatValue(val -> T.l(val + " tick"))
                )
                .build()
        );

        fishCategory.group(autoFishGroup.build());

        OptionGroup.Builder enchantHelperGroup = OptionGroup.createBuilder()
                .name(T.tl("mendingHelper.name"))
                .description(OptionDescription.of(T.tl("mendingHelper.desc")));

        enchantHelperGroup.option(Factory.addToggleOption(
            T.tl("mendingHelper.autoReplace.name"), 
            T.tl("mendingHelper.autoReplace.desc"), 
            MENDING_HELPER_CONFIG.autoReplaceEnabled.getDefaultValue(),
            MENDING_HELPER_CONFIG.autoReplaceEnabled::getValue,
            MENDING_HELPER_CONFIG.autoReplaceEnabled::setValue
        ));

        enchantHelperGroup.option(Factory.addToggleOption(
            T.tl("mendingHelper.autoEnchant.name"), 
            T.tl("mendingHelper.autoEnchant.desc"), 
            MENDING_HELPER_CONFIG.autoEnchantEnabled.getDefaultValue(),
            MENDING_HELPER_CONFIG.autoEnchantEnabled::getValue,
            MENDING_HELPER_CONFIG.autoEnchantEnabled::setValue
        ));

        enchantHelperGroup.option(Factory.addToggleOption(
            T.tl("mendingHelper.autoDecompose.name"), 
            T.tl("mendingHelper.autoDecompose.desc"), 
            MENDING_HELPER_CONFIG.autoDecomposeEnabled.getDefaultValue(),
            MENDING_HELPER_CONFIG.autoDecomposeEnabled::getValue,
            MENDING_HELPER_CONFIG.autoDecomposeEnabled::setValue
        ));

        enchantHelperGroup.option(Factory.addToggleOption(
            T.tl("mendingHelper.onlyDecomposeNoneDamage.name"), 
            T.tl("mendingHelper.onlyDecomposeNoneDamage.desc"), 
            MENDING_HELPER_CONFIG.onlyDecomposeNoneDamage.getDefaultValue(),
            MENDING_HELPER_CONFIG.onlyDecomposeNoneDamage::getValue,
            MENDING_HELPER_CONFIG.onlyDecomposeNoneDamage::setValue
        ));

        enchantHelperGroup.option(Factory.addToggleOption(
            T.tl("mendingHelper.autoRepair.name"), 
            T.tl("mendingHelper.autoRepair.desc"), 
            MENDING_HELPER_CONFIG.autoRepairEnabled.getDefaultValue(),
            MENDING_HELPER_CONFIG.autoRepairEnabled::getValue,
            MENDING_HELPER_CONFIG.autoRepairEnabled::setValue
        ));

        enchantHelperGroup.option(Option.<String>createBuilder()
                .name(T.tl("mendingHelper.mendingBookPosition.name"))
                .description(OptionDescription.of(T.tl("mendingHelper.mendingBookPosition.desc")))
                .binding(
                    "<0, 0, 0>",
                    MENDING_HELPER_CONFIG::getMendingBookPositionsString,
                    MENDING_HELPER_CONFIG::setMendingBookPosition
                )
                .controller(StringControllerBuilder::create)
                .build()
        );

        fishCategory.group(enchantHelperGroup.build());

        return fishCategory;
    }


    static ConfigCategory.Builder createIgnoreMessageCategory(Screen parent) {
        ConfigCategory.Builder ignoreMessageCategory = ConfigCategory.createBuilder()
                .name(T.tl("ignore"))
                .tooltip(T.tl("ignore.desc"));

        OptionGroup.Builder ignoreGroup = OptionGroup.createBuilder()
                .name(T.tl("ignore"))
                .description(OptionDescription.of(T.tl("ignore.desc")));

        ignoreGroup.option(Factory.addToggleOption(
                T.tl("ignore.enabled"),
                T.tl("ignore.enabled.desc"),
                NINETEEN_WORLD_CONFIG.ignoreEnabled.getDefaultValue(),
                NINETEEN_WORLD_CONFIG.ignoreEnabled::getValue,
                NINETEEN_WORLD_CONFIG.ignoreEnabled::setValue
        ));

        ignoreGroup.option(Factory.addToggleOption(
                T.tl("ignore.mode"),
                T.tl("ignore.mode.desc"),
                NINETEEN_WORLD_CONFIG.ignoreWhitelistMode.getDefaultValue(),
                NINETEEN_WORLD_CONFIG.ignoreWhitelistMode::getValue,
                NINETEEN_WORLD_CONFIG.ignoreWhitelistMode::setValue,
                T.tl("ignore.whitelist"),
                T.tl("ignore.blacklist")
        ));

        // 两个编辑器始终绑定各自的列表，保存前切换模式也不会把待应用的规则写到另一个名单。
        var blacklist = createMessageList("ignore.blacklist", NINETEEN_WORLD_CONFIG.ignoreList);
        var whitelist = createMessageList("ignore.whitelist", NINETEEN_WORLD_CONFIG.ignoreWhitelist);
        ignoreGroup.option(ButtonOption.createBuilder()
                .name(T.tl("ignore.preset"))
                .description(OptionDescription.of(T.tl("ignore.preset.desc")))
                .action((screen, option) -> {
                    savePending(screen);
                    IgnoreMessage.addPresetIgnoreList();
                    NINETEEN_WORLD_CONFIG.saveIfChanged();
                    reload(screen, parent, ConfigScreen::getConfigScreen);
                })
                .build()
        );
        ignoreGroup.option(clearMessageList("ignore.clearBlacklist", blacklist));
        ignoreGroup.option(clearMessageList("ignore.clearWhitelist", whitelist));

        ignoreMessageCategory.group(ignoreGroup.build());
        ignoreMessageCategory.group(blacklist);
        ignoreMessageCategory.group(whitelist);
        return ignoreMessageCategory;
    }

    private static ListOption<String> createMessageList(String key, ConfigArray<String> rules) {
        return ListOption.<String>createBuilder()
                .name(T.tl(key))
                .description(OptionDescription.of(T.tl(key + ".desc")))
                .binding(List.of(), rules::getValueAsList, rules::setValue)
                .initial("")
                .controller(StringControllerBuilder::create)
                .build();
    }

    private static ButtonOption clearMessageList(String key, ListOption<String> rules) {
        return ButtonOption.createBuilder()
                .name(T.tl(key))
                .description(OptionDescription.of(T.tl(key + ".desc")))
                .action((screen, option) -> rules.requestSetDefault())
                .build();
    }

    private static ConfigCategory.Builder createConfigCategory(Screen parent) {
        ConfigCategory.Builder moduleCategory = ConfigCategory.createBuilder()
                .name(T.tl("gui.config.module"));

        OptionGroup.Builder autodropGroup = OptionGroup.createBuilder()
                .name(T.tl("autodrop.name"))
                .description(OptionDescription.of(T.tl("autodrop.desc")));

        autodropGroup.option(ButtonOption.createBuilder()
                .name(T.tl("gui.config.open.autodrop"))
                .text(T.tl("gui.config.open"))
                .action((screen, option) -> {
                    Minecraft.getInstance().gui.setScreen(AutoDropConfigGui.createScreen(screen));
                })
                .build()
        );
        moduleCategory.group(autodropGroup.build());

        return moduleCategory;
    }


    public static void reload(YACLScreen screen, Screen parent, Function<Screen, Screen> createConfigScreen) {
        Minecraft client = Minecraft.getInstance();
        double x = client.mouseHandler.xpos();
        double y = client.mouseHandler.ypos();
        try {
            int tab = screen.tabNavigationBar == null
                    ? 0
                    : screen.tabNavigationBar.getTabs().indexOf(screen.tabManager.getCurrentTab());
            if (tab == -1)
                tab = 0;
            // 操作按钮在修改配置前按需调用 savePending，重建时不能再应用旧界面中的值。
            screen.onClose();
            YACLScreen newScreen = (YACLScreen) createConfigScreen.apply(parent);
            client.gui.setScreen(newScreen);
            try {
                newScreen.tabNavigationBar.selectTab(tab, false);
            } catch (IndexOutOfBoundsException e) {
                Makemoney.LOGGER.warn(
                        "YACL reload hack attempted to select tab {} but max index was {}",
                        tab,
                        newScreen.tabNavigationBar.getTabs().size() - 1
                );
            }
            GLFW.glfwSetCursorPos(client.getWindow().handle(), x, y);

        } catch (Exception e) {
            client.gui.setScreen(parent);
            Makemoney.LOGGER.error("YACL reload hack failed with exception\n{}", e);
        }
    }

    public static void savePending(YACLScreen screen) {
        if (!screen.pendingChanges()) return;
        Set<OptionFlag> flags = new HashSet<>();
        OptionUtils.forEachOptions(screen.config, option -> {
            if (option.applyValue()) {
                flags.addAll(option.flags());
            }
        });
        OptionUtils.forEachOptions(screen.config, option -> {
            if (option.changed()) {
                // if still changed after applying, reset to the current value from binding
                // as something has gone wrong.
                option.forgetPendingValue();
                YACLConstants.LOGGER.error("Option '{}' value mismatch after applying! Reset to binding's getter.", option.name().getString());
            }
        });
        screen.config.saveFunction().run();

        flags.forEach(flag -> flag.accept(Minecraft.getInstance()));

        // screen.pendingChanges = false;
        if (screen.tabManager.getCurrentTab() instanceof CategoryTab categoryTab) {
            categoryTab.undoButton.active = false;
            categoryTab.saveFinishedButton.setMessage(GuiUtils.translatableFallback("yacl.gui.done", CommonComponents.GUI_DONE));
            categoryTab.saveFinishedButton.setTooltip(Tooltip.create(T.ttl("yacl.gui.finished.tooltip")));
            categoryTab.cancelResetButton.setMessage(T.ttl("controls.reset"));
            categoryTab.cancelResetButton.setTooltip(Tooltip.create(T.ttl("yacl.gui.reset.tooltip")));
        }
    }

    public static boolean isOpenYaclScreen() {
        return Minecraft.getInstance().gui.screen() instanceof YACLScreen;
    }

    public static void openConfigScreen(Screen parent) {
        Minecraft.getInstance().gui.setScreen(getConfigScreen(parent));
    }
}
