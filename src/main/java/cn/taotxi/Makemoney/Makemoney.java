package cn.taotxi.Makemoney;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mojang.brigadier.arguments.IntegerArgumentType;

import cn.taotxi.Makemoney.config.MakemoneyConfig;
import cn.taotxi.Makemoney.gui.GuiUtil;
import cn.taotxi.Makemoney.module.AutoAFK.AutoAFK;
import cn.taotxi.Makemoney.module.AutoDrop.AutoDrop;
import cn.taotxi.Makemoney.module.AutoFish.AutoFish;
import cn.taotxi.Makemoney.module.MendingHelper.MendingHelper;
import cn.taotxi.Makemoney.module.MenuClick.MenuClick;
import cn.taotxi.Makemoney.module.MessageCommand.MessageCommand;
import cn.taotxi.Makemoney.module.NineteenWorld.NineteenWorld;
import cn.taotxi.Makemoney.module.UpdateCheck.UpdateCheck;
import cn.taotxi.Makemoney.util.TaskUtil;
import cn.taotxi.Makemoney.util.help.HelpMenu;
import cn.taotxi.Makemoney.module.Task.TaskEntry;


public class Makemoney implements ModInitializer {
	public static final String MOD_ID = "makemoney";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final HelpMenu HELP = HelpMenu.of(MOD_ID, "main.help")
        .alias("mn")
        .runEntry("config", "main.help.config")
        .entry("config <0-" + GuiUtil.LAST_CONFIG_TAB + ">", "main.help.configTab")
        .runEntry("/autodrop help", "main.help.autodrop")
        .runEntry("/autofish help", "main.help.autofish")
        .runEntry("/mendinghelper help", "main.help.mendinghelper")
        .runEntry("/menuclick help", "main.help.menuclick")
        .runEntry("/autoafk help", "main.help.autoafk")
        .runEntry("/autoride help", "main.help.autoride")
        .runEntry("/task help", "main.help.task")
        .build();

	@Override
	public void onInitialize() {
		LOGGER.info("Starting mod...");

        MakemoneyConfig.getInstance().loadConfig();

        registerCommand();
        AutoDrop.initialize();
        AutoFish.initialize();
        NineteenWorld.initialize();
        MessageCommand.initialize();
        MenuClick.initialize();
        MendingHelper.initialize();
        AutoAFK.initialize();
        TaskUtil.initialize();
        TaskEntry.initialize();
        UpdateCheck.initialize();
        // Test.initialize();
	}

    private void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            AutoDrop.registerCommand(dispatcher, registryAccess);

            var command = dispatcher.register(ClientCommands.literal("makemoney")
                .executes(HELP::executeFirstPage)
                .then(HELP.helpCommand())
                .then(ClientCommands.literal("config")
                    .executes(context -> {
                        GuiUtil.openYaclScreen(MOD_ID);
                        return 1;
                    })
                    .then(ClientCommands.argument("tab", IntegerArgumentType.integer(0, GuiUtil.LAST_CONFIG_TAB))
                        .executes(context -> {
                            int tab = context.getArgument("tab", Integer.class);
                            GuiUtil.openYaclScreen(MOD_ID, tab);
                            return 1;
                        }))
                )
            );

            dispatcher.register(ClientCommands.literal("mn")
                    .executes(HELP::executeFirstPage)
                    .redirect(command));
        });
    }
}