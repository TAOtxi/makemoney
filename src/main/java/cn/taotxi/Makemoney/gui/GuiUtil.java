package cn.taotxi.Makemoney.gui;

import java.util.Map;

import cn.taotxi.Makemoney.Makemoney;
import cn.taotxi.Makemoney.module.AutoAFK.AutoAFK;
import cn.taotxi.Makemoney.module.AutoDrop.AutoDrop;
import cn.taotxi.Makemoney.module.AutoDrop.AutoDropConfigGui;
import cn.taotxi.Makemoney.module.AutoFish.AutoFish;
import cn.taotxi.Makemoney.module.MendingHelper.MendingHelper;
import cn.taotxi.Makemoney.module.MenuClick.MenuClick;
import cn.taotxi.Makemoney.module.MessageCommand.MessageCommand;
import cn.taotxi.Makemoney.module.NineteenWorld.AutoRide;
import cn.taotxi.Makemoney.module.NineteenWorld.IgnoreMessage;
import cn.taotxi.Makemoney.util.Message;
import cn.taotxi.Makemoney.util.TaskUtil;
import dev.isxander.yacl3.gui.YACLScreen;
import net.minecraft.client.Minecraft;

public class GuiUtil {
    public static final int LAST_CONFIG_TAB = 6;
    private static final String OPEN_SCREEN = "openYaclScreen";
    private static final Minecraft client = Minecraft.getInstance();
    private static final Map<String, Integer> configTabIndexMap;

    static {
        configTabIndexMap = Map.of(
            AutoRide.MODULE_NAME, 0,
            AutoFish.MODULE_NAME, 1,
            MendingHelper.MODULE_NAME, 1,
            AutoAFK.MODULE_NAME, 2,
            IgnoreMessage.MODULE_NAME, 3,
            MessageCommand.MODULE_NAME, 4,
            MenuClick.MODULE_NAME, 5,
            AutoDrop.MODULE_NAME, LAST_CONFIG_TAB
        );
    }

    public static void openYaclScreen(String key, String tabName) {
        int tabIndex = configTabIndexMap.getOrDefault(tabName, 0);
        openYaclScreen(key, tabIndex);
    }

    public static void openYaclScreen(String key, int tabIndex) {
        TaskUtil.removeTimeTask(OPEN_SCREEN);
        var player = client.player;
        var level = client.level;
        TaskUtil.createOnceTimeTask(OPEN_SCREEN, () -> {
            if (player == null || client.player != player || client.level != level || client.gui.screen() != null) return;

            YACLScreen configScreen;
            if (key.equals(AutoDrop.MODULE_NAME)) {
                configScreen = (YACLScreen) AutoDropConfigGui.createScreen(null);
            } else if (key.equals(Makemoney.MOD_ID)) {
                configScreen = (YACLScreen) ConfigScreen.getConfigScreen(null);
            } else {
                Message.clientSideMsg("Can not find screen: " + key);
                return;
            }

            // 26.2 的 Gui.setScreen 会同步初始化屏幕，之后再切换分页。
            client.gui.setScreen(configScreen);
            if (tabIndex < 0 || tabIndex >= configScreen.tabNavigationBar.getTabs().size()) {
                Message.clientSideMsg("Invalid tab: " + tabIndex);
                return;
            }

            configScreen.tabNavigationBar.selectTab(tabIndex, true);
        }, 1);
    }

    public static void openYaclScreen(String key) {
        openYaclScreen(key, 0);
    }
}
