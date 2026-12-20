package cn.taotxi.Makemoney.module.AutoDrop;

import cn.taotxi.Makemoney.Makemoney;
import cn.taotxi.Makemoney.gui.ConfigScreen;
import cn.taotxi.Makemoney.gui.Factory;
import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.StringUtil;
import cn.taotxi.Makemoney.util.T;
import cn.taotxi.Makemoney.util.game.InventoryUtil;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.DropdownStringControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

public class AutoDropConfigGui {
    private static final AutoDropConfig CONFIG = AutoDropConfig.getInstance();

    public static Screen createScreen(Screen parent) {
        boolean wasEnabled = AutoDrop.enabled;
        YetAnotherConfigLib.Builder builder = 
            YetAnotherConfigLib.createBuilder()
                .title(T.tl("autodrop.name"))
                .save(() -> {
                    if (CONFIG.saveIfChanged()) CONFIG.matchItemLists.triggerConfigChange();
                    if (!wasEnabled && AutoDrop.enabled && Minecraft.getInstance().player != null) {
                        String reason = Dropper.pauseReason();
                        if (reason != null) Message.clientSideMsg(T.tl(reason));
                    }
                    AutoDrop.LOGGER.info("Config saved...");
                });
        
        ConfigCategory.Builder baseSettingCategory = createbaseSetting(parent);
        ConfigCategory.Builder controlCategory = createControlCategory(parent);
        ConfigCategory.Builder conditionCategory = createConditionCategory(parent);

        builder.category(baseSettingCategory.build());
        builder.category(controlCategory.build());
        builder.category(conditionCategory.build());

        YetAnotherConfigLib yacl = builder.build();
        return yacl.generateScreen(parent);
    }

    public static ConfigCategory.Builder createbaseSetting(Screen parent) {
        ConfigCategory.Builder category = 
            ConfigCategory.createBuilder()
                .name(T.tl("autodrop.baseTab"));
        
        category.option(Factory.addToggleOption(
            T.tl("autodrop.on"),
            T.tl("autodrop.on.desc"),
            false,
            () -> AutoDrop.enabled,
            AutoDrop::toggleSwitch
        ));

        category.option(Factory.addToggleOption(
            T.tl("autodrop.showAttentionMsg"),
            T.tl("autodrop.showAttentionMsg.desc"),
            CONFIG.isShowAttentionMsg.getDefaultValue(),
            CONFIG.isShowAttentionMsg::getValue,
            CONFIG.isShowAttentionMsg::setValue
        ));

        category.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.ignoreCurrentSlot"))
                .description(OptionDescription.of(T.tl("autodrop.ignoreCurrentSlot.desc")))
                .action((yaclScreen, button) -> {
                    if (Minecraft.getInstance().player == null) return;
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.ignoreSlots.setValue(InventoryUtil.getInventoryNotEmptySlots());
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        category.option(Option.<String>createBuilder()
                .name(T.tl("autodrop.ignoreSlots"))
                .description(OptionDescription.createBuilder()
                    .text(T.tl("autodrop.ignoreSlots.desc"))
                    // TODO: 图片大小待优化或找其它替代方式
                    .webpImage(Identifier.fromNamespaceAndPath(Makemoney.MOD_ID, "images/slot_example.webp"))
                    .build())
                .binding(
                    StringUtil.join(CONFIG.ignoreSlots.getDefaultValue()),
                    () -> StringUtil.join(CONFIG.ignoreSlots.getValue()),
                    val -> {
                        try {
                            CONFIG.ignoreSlots.setValue(AutoDrop.parseIgnoreSlots(val));
                        } catch (NumberFormatException e) {
                            if (Minecraft.getInstance().player != null) {
                                Message.clientSideMsg(T.tl("autodrop.ignore.invalid.message", val));
                            } else {
                                AutoDrop.LOGGER.warn("Invalid ignoreSlots: {}", val);
                            }
                        }
                    }
                )
                .controller(StringControllerBuilder::create)
                .build()
        );

        OptionGroup.Builder tiggerWayGroup = OptionGroup.createBuilder()
                    .name(T.tl("autodrop.triggerWay"))
                    .description(OptionDescription.of(T.tl("autodrop.triggerWay.desc")));

        tiggerWayGroup.option(Factory.addToggleOption(
            T.tl("autodrop.timeTrigger"),
            T.tl("autodrop.timeTrigger.desc"),
            CONFIG.isTimeTrigger.getDefaultValue(),
            CONFIG.isTimeTrigger::getValue,
            CONFIG.isTimeTrigger::setValue
        ));

        tiggerWayGroup.option(Option.<Integer>createBuilder()
                .name(T.tl("autodrop.timeTriggerInterval"))
                .description(OptionDescription.of(T.tl("autodrop.timeTriggerInterval.desc")))
                .binding(
                    CONFIG.timeTriggerInterval.getDefaultValue(),
                    CONFIG.timeTriggerInterval::getValue,
                    CONFIG.timeTriggerInterval::setValue
                )
                .controller(opt -> IntegerFieldControllerBuilder.create(opt).min(1))
                .build()
        );

        tiggerWayGroup.option(Factory.addToggleOption(
            T.tl("autodrop.pickUpItemTrigger"),
            T.tl("autodrop.pickUpItemTrigger.desc"),
            CONFIG.isPickUpItemTrigger.getDefaultValue(),
            CONFIG.isPickUpItemTrigger::getValue,
            CONFIG.isPickUpItemTrigger::setValue
        ));

        tiggerWayGroup.option(Option.<String>createBuilder()
                .name(T.tl("autodrop.triggerItemId"))
                .description(OptionDescription.of(T.tl("autodrop.triggerItemId.desc")))
                .binding(
                    CONFIG.triggerItemId.getDefaultValue(),
                    CONFIG.triggerItemId::getValue,
                    CONFIG.triggerItemId::setValue
                )
                .controller(StringControllerBuilder::create)
                .build()
        );

        tiggerWayGroup.option(Factory.addToggleOption(
            T.tl("autodrop.dropWhenOpenContainer"),
            T.tl("autodrop.dropWhenOpenContainer.desc"),
            CONFIG.dropWhenOpenContainer.getDefaultValue(),
            CONFIG.dropWhenOpenContainer::getValue,
            CONFIG.dropWhenOpenContainer::setValue
        ));

        tiggerWayGroup.option(Factory.addToggleOption(
            T.tl("autodrop.putItemInInventoryWhenOpenContainer"),
            T.tl("autodrop.putItemInInventoryWhenOpenContainer.desc"),
            CONFIG.putItemInInventoryWhenOpenContainer.getDefaultValue(),
            CONFIG.putItemInInventoryWhenOpenContainer::getValue,
            CONFIG.putItemInInventoryWhenOpenContainer::setValue
        ));

        category.group(tiggerWayGroup.build());

        OptionGroup.Builder throwWayGroup = OptionGroup.createBuilder()
                    .name(T.tl("autodrop.throw.name"))
                    .description(OptionDescription.of(T.tl("autodrop.throw.desc")));

        throwWayGroup.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.throw.setCurrentRotation"))
                .description(OptionDescription.of(T.tl("autodrop.throw.setCurrentRotation.desc")))
                .action((yaclScreen, button) -> {
                    LocalPlayer player = Minecraft.getInstance().player;
                    if (player == null) return;
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.throwYaw.setValue(Math.round(player.getYRot() * 100) / 100.0f);
                    CONFIG.throwPitch.setValue(Math.round(player.getXRot() * 100) / 100.0f);
                    CONFIG.throwWay.setValue(ThrowWay.ROTATION);
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        MutableComponent throwConfigText = CONFIG.throwWay.equals(ThrowWay.DIRECTION) ? 
            T.tl("autodrop.throwDirection") : 
            T.tl("autodrop.throwRotation");
        throwWayGroup.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.throwType"))
                .text(throwConfigText)
                .description(OptionDescription.of(T.tl("autodrop.throwType.desc")))
                .action((yaclScreen, button) -> {
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.throwWay.setValue(
                        CONFIG.throwWay.equals(ThrowWay.DIRECTION) ? 
                        ThrowWay.ROTATION : ThrowWay.DIRECTION);
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        if (CONFIG.throwWay.equals(ThrowWay.DIRECTION)) {
            throwWayGroup.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.throwDirection"))
                    .description(OptionDescription.of(T.tl("autodrop.throwDirection.desc")))
                    .binding(
                        CONFIG.throwDirection.getDefaultValue(),
                        CONFIG.throwDirection::getValue,
                        CONFIG.throwDirection::setValue
                    )
                    .controller(opt -> DropdownStringControllerBuilder.create(opt)
                            .values(CONFIG.getAllThrowDirections()))
                    .build()
            );
        } else {
            throwWayGroup.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.throwRotation"))
                    .description(OptionDescription.of(T.tl("autodrop.throwRotation.desc")))
                    .binding(
                        "<0.0, 0.0>",
                        CONFIG::getThrowYawPitch,
                        CONFIG::setThrowYawPitch
                    )
                    .controller(StringControllerBuilder::create)
                    .build()
            );
        }
        category.group(throwWayGroup.build());

        OptionGroup.Builder configManagerGroup = OptionGroup.createBuilder()
                    .name(T.tl("autodrop.config.name"));

        configManagerGroup.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.config.reset"))
                .description(OptionDescription.of(T.tl("autodrop.config.reset.desc")))
                .action((yaclScreen, button) -> {
                    CONFIG.resetConfig();
                    AutoDrop.enabled = false;
                    AutoDrop.onConfigChange();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        configManagerGroup.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.config.reload"))
                .description(OptionDescription.of(T.tl("autodrop.config.reload.desc")))
                .action((yaclScreen, button) -> {
                    CONFIG.reloadConfig();
                    AutoDrop.onConfigChange();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        category.group(configManagerGroup.build());

        return category;
    }

    public static ConfigCategory.Builder createControlCategory(Screen parent) {
        ConfigCategory.Builder category = 
            ConfigCategory.createBuilder()
                .name(T.tl("autodrop.controlTab"));

        category.option(Factory.addToggleOption(
            T.tl("autodrop.turnOffWhenChangeWorld"),
            T.tl("autodrop.turnOffWhenChangeWorld.desc"),
            CONFIG.turnOffWhenChangeWorld.getDefaultValue(),
            CONFIG.turnOffWhenChangeWorld::getValue,
            CONFIG.turnOffWhenChangeWorld::setValue
        ));

        category.option(Option.<Integer>createBuilder()
                    .name(T.tl("autodrop.triggerMinCount"))
                    .description(OptionDescription.of(T.tl("autodrop.triggerMinCount.desc")))
                    .binding(
                        CONFIG.triggerMinCount.getDefaultValue(),
                        CONFIG.triggerMinCount::getValue,
                        CONFIG.triggerMinCount::setValue
                    )
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(0, 36)
                        .step(1))

                    .build()
        );

        category.option(Factory.addToggleOption(
            T.tl("autodrop.stopWhenOpenConfigGui"),
            T.tl("autodrop.stopWhenOpenConfigGui.desc"),
            CONFIG.stopWhenOpenConfigGui.getDefaultValue(),
            CONFIG.stopWhenOpenConfigGui::getValue,
            CONFIG.stopWhenOpenConfigGui::setValue
        ));

        category.option(Factory.addToggleOption(
            T.tl("autodrop.stopWhenCrouch"),
            T.tl("autodrop.stopWhenCrouch.desc"),
            CONFIG.stopWhenCrouch.getDefaultValue(),
            CONFIG.stopWhenCrouch::getValue,
            CONFIG.stopWhenCrouch::setValue
        ));

        category.option(Factory.addToggleOption(
            T.tl("autodrop.stopWhenNotHoldingItem"),
            T.tl("autodrop.stopWhenNotHoldingItem.desc"),
            CONFIG.stopWhenNotHoldingItem.getDefaultValue(),
            CONFIG.stopWhenNotHoldingItem::getValue,
            CONFIG.stopWhenNotHoldingItem::setValue
        ));

        OptionGroup.Builder group = OptionGroup.createBuilder()
                    .name(T.tl("autodrop.triggerHoldItemGroup"));
        
        group.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.stopWhenNotHoldingItemName"))
                    .description(OptionDescription.of(
                            T.tl("autodrop.stopWhenNotHoldingItemName.desc")))
                    .binding(
                        CONFIG.stopWhenNotHoldingItemName.getDefaultValue(),
                        CONFIG.stopWhenNotHoldingItemName::getValue,
                        CONFIG.stopWhenNotHoldingItemName::setValue
                    )
                    .controller(StringControllerBuilder::create)
                    .build()
        );

        group.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.stopWhenNotHoldingItemId"))
                    .description(OptionDescription.of(
                            T.tl("autodrop.stopWhenNotHoldingItemId.desc")))
                    .binding(
                        CONFIG.stopWhenNotHoldingItemId.getDefaultValue(),
                        CONFIG.stopWhenNotHoldingItemId::getValue,
                        CONFIG.stopWhenNotHoldingItemId::setValue
                    )
                    .controller(StringControllerBuilder::create)
                    .build()
        );
        category.group(group.build());

        return category;
    }

    public static ConfigCategory.Builder createConditionCategory(Screen parent) {
        ConfigCategory.Builder category = 
            ConfigCategory.createBuilder()
                .name(T.tl("autodrop.conditionTab"));

        category.option(Factory.addToggleOption(
            T.tl("autodrop.whiteListMode"),
            T.tl("autodrop.whiteListMode.desc"),
            CONFIG.whiteListMode.getDefaultValue(),
            CONFIG.whiteListMode::getValue,
            CONFIG.whiteListMode::setValue
        ));

        category.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.addMatchItem"))
                .description(OptionDescription.of(T.tl("autodrop.addMatchItem.desc")))
                .action((yaclScreen, button) -> {
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.addMatchItem();
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        category.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.addPresetMatchItem"))
                .description(OptionDescription.of(T.tl("autodrop.addPresetMatchItem.desc")))
                .action((yaclScreen, button) -> {
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.addPresetItems();
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        category.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.removeAll"))
                .description(OptionDescription.of(T.tl("autodrop.removeAll.desc")))
                .action((yaclScreen, button) -> {
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.matchItemLists.resetValue();
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        boolean foldMatchItemLists = CONFIG.foldMatchItemLists.getValue();
        MutableComponent buttonText = foldMatchItemLists ? 
            T.tl("gui.config.option.on") : 
            T.tl("gui.config.option.off");
        category.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.foldMatchItemLists"))
                .description(OptionDescription.of(T.tl("autodrop.foldMatchItemLists.desc")))
                .text(buttonText)
                .action((yaclScreen, button) -> {
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.foldMatchItemLists.setValue(!foldMatchItemLists);
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
        );

        if (foldMatchItemLists && CONFIG.matchItemLists.size() > 0) {
            OptionGroup.Builder matchGroup = OptionGroup.createBuilder()
                    .name(T.tl("autodrop.matchGroup"));

            for (int i=0; i<CONFIG.matchItemLists.size(); i++) {
                final int index = i;
                if (!CONFIG.canEditMatchItem(index)) continue;

                matchGroup.option(Factory.addToggleOption(
                    T.l(CONFIG.getMatchItemDescription(index)),
                    T.l(),
                    CONFIG.isMatchItemEnabled(index),
                    () -> CONFIG.isMatchItemEnabled(index),
                    val -> CONFIG.setMatchItemEnabled(index, val)
                ));
            }

            category.group(matchGroup.build());
            return category;
        }

        Item DEFAULT_MATCH_ITEM = new Item();
        for (int i=0; i<CONFIG.matchItemLists.size(); i++) {
            final int index = i;
            String desc = CONFIG.getMatchItemDescription(index);
            MutableComponent matchName = desc.isEmpty() ? 
                T.tl("autodrop.matchItem.description") : 
                T.l(desc);

            boolean editable = CONFIG.canEditMatchItem(index);
            OptionGroup.Builder matchGroup = OptionGroup.createBuilder()
                    .name(editable ? matchName : T.tl("autodrop.matchItem.invalid", index + 1))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.description.desc")));
            

            matchGroup.option(ButtonOption.createBuilder()
                .name(T.tl("autodrop.matchItem.remove"))
                .description(OptionDescription.of(T.tl("autodrop.matchItem.remove.desc")))
                .action((yaclScreen, button) -> {
                    ConfigScreen.savePending(yaclScreen);
                    CONFIG.removeMatchItem(index);
                    CONFIG.saveIfChanged();
                    ConfigScreen.reload(yaclScreen, parent, AutoDropConfigGui::createScreen);
                })
                .build()
            );

            if (!editable) {
                // 损坏项显示原始下标和删除按钮，不阻止其余规则打开和编辑。
                category.group(matchGroup.build());
                continue;
            }

            matchGroup.option(Factory.addToggleOption(
                T.tl("autodrop.matchItem.enabled"),
                T.tl("autodrop.matchItem.enabled.desc"),
                DEFAULT_MATCH_ITEM.enabled,
                () -> CONFIG.isMatchItemEnabled(index),
                val -> CONFIG.setMatchItemEnabled(index, val)
            ));

            matchGroup.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.matchItem.comment"))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.comment.desc")))
                    .binding(
                        CONFIG.getMatchItemDescription(index),
                        () -> CONFIG.getMatchItemDescription(index),
                        val -> CONFIG.setMatchItemDescription(index, val)
                    )
                    .controller(StringControllerBuilder::create)
                    .build()
            );

            matchGroup.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.matchItem.itemName"))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.itemName.desc")))
                    .binding(
                        DEFAULT_MATCH_ITEM.name,
                        () -> CONFIG.getMatchItemName(index),
                        val -> CONFIG.setMatchItemName(index, val)
                    )
                    .controller(StringControllerBuilder::create)
                    .build()
            );

            matchGroup.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.matchItem.itemID"))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.itemID.desc")))
                    .binding(
                        DEFAULT_MATCH_ITEM.id,
                        () -> CONFIG.getMatchItemId(index),
                        val -> CONFIG.setMatchItemId(index, val)
                    )
                    .controller(StringControllerBuilder::create)
                    .build()
            );

            matchGroup.option(Option.<Integer>createBuilder()
                    .name(T.tl("autodrop.matchItem.durability"))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.durability.desc")))
                    .binding(
                        DEFAULT_MATCH_ITEM.durability,
                        () -> CONFIG.getMatchItemDurability(index),
                        val -> CONFIG.setMatchItemDurability(index, val)
                    )
                    .controller(opt -> IntegerFieldControllerBuilder.create(opt)
                        .min(-2))
                    .build()
            );

            
            matchGroup.option(Option.<String>createBuilder()
                    .name(T.tl("autodrop.matchItem.itemTags"))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.itemTags.desc")))
                    .binding(
                        StringUtil.join(DEFAULT_MATCH_ITEM.tags),
                        () -> StringUtil.join(CONFIG.getMatchItemTags(index)),
                        val -> CONFIG.setMatchItemTags(index, val)
                    )
                    .controller(StringControllerBuilder::create)
                    .build()
            );

             matchGroup.option(Option.<Integer>createBuilder()
                    .name(T.tl("autodrop.matchItem.minEnchantRequir"))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.minEnchantRequir.desc")))
                    .binding(
                        DEFAULT_MATCH_ITEM.minEnchantRequir,
                        () -> CONFIG.getMatchItemMinEnchantRequir(index),
                        val -> CONFIG.setMatchItemMinEnchantRequir(index, val)
                    )
                    .controller(opt -> IntegerFieldControllerBuilder.create(opt)
                        .min(-1)
                        .max(100))
                    .build()
            );

            category.group(matchGroup.build());
            category.group(ListOption.<String>createBuilder()
                    .name(T.tl("autodrop.matchItem.enchantment.name"))
                    .description(OptionDescription.of(T.tl("autodrop.matchItem.enchantment.name.desc")))
                    .binding(
                        Item.getEnchantmentsListStr(DEFAULT_MATCH_ITEM.enchantments),
                        () -> CONFIG.getEnchantList(index),
                        val -> CONFIG.setMatchItemEnchantments(index, val)
                    )
                    .initial("")
                    .controller(StringControllerBuilder::create)
                    .build()
            );
        }
        return category;
    }


}
