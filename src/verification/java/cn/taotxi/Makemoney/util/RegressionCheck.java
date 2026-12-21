package cn.taotxi.Makemoney.util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import cn.taotxi.Makemoney.config.ConfigManager;
import cn.taotxi.Makemoney.config.type.ConfigArray;
import cn.taotxi.Makemoney.config.type.ConfigInteger;
import cn.taotxi.Makemoney.gui.IgnoreMessageGuiCheck;
import cn.taotxi.Makemoney.module.AutoDrop.DropCheck;
import cn.taotxi.Makemoney.module.MenuClick.MenuCheck;
import cn.taotxi.Makemoney.module.MessageCommand.MessageCheck;
import cn.taotxi.Makemoney.module.NineteenWorld.IgnoreMessageCheck;
import net.fabricmc.loader.api.FabricLoader;

public final class RegressionCheck {
    public static void main(String[] args) throws Exception {
        if (!RegressionCheck.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");

        // 未启动游戏时 Loader 尚未收到启动目录。只在独立进程内指向 Gradle 的临时目录。
        var loader = FabricLoader.getInstance();
        var setGameDir = loader.getClass().getDeclaredMethod("setGameDir", Path.class);
        setGameDir.setAccessible(true);
        setGameDir.invoke(loader, Files.createTempDirectory(Path.of(".").toAbsolutePath(), "game-"));

        checkScheduling();
        checkConfig(loader.getConfigDir().resolve("makemoney/check.json"));
        DropCheck.run();
        MenuCheck.run();
        MessageCheck.run();
        IgnoreMessageCheck.run(loader.getConfigDir().resolve("makemoney/nineteenworld.json"));
        IgnoreMessageGuiCheck.run();
    }

    private static void checkScheduling() {
        var log = new ArrayList<String>();
        TaskUtil.createOnceTimeTask("first", () -> {
            log.add("first");
            TaskUtil.removeTimeTask("other");
            TaskUtil.createOnceTimeTask("other", () -> log.add("new"), 1);
            TaskUtil.createOnceTimeTask("first", () -> log.add("again"), 1);
        }, 1);
        TaskUtil.createTimeTask("other", () -> log.add("cancelled"), 1);
        TaskUtil.tick();
        assert log.equals(List.of("first")) : log;
        TaskUtil.tick();
        assert log.equals(List.of("first", "new", "again")) : log;
        assert !TaskUtil.hasTimeTask("first") && !TaskUtil.hasTimeTask("other");

        int[] interval = {2};
        TaskUtil.createTimeTask("periodic", () -> log.add("tick"), () -> interval[0], true);
        interval[0] = 4;
        TaskUtil.tick();
        assert log.size() == 4;
        TaskUtil.tick();
        assert log.size() == 5;
        assert TaskUtil.getNextRunTick("periodic") == TaskUtil.getTicker() + 4;
        TaskUtil.removeTimeTask("periodic");
    }

    private static void checkConfig(Path file) throws Exception {
        var config = new ConfigManager("check");
        var number = new ConfigInteger("value", 42, "", config);
        var rows = new ConfigArray<>("rows", "", config, String.class);
        config.loadConfig();
        Files.writeString(file, """
            {"value":"77","rows":["你好"],"obsolete":true}
            """);
        config.reloadConfig();
        assert number.getValue() == 77 && !config.has("obsolete");
        assert !config.saveIfChanged();
        rows.getValue().add("edited");
        assert config.saveIfChanged() && !config.saveIfChanged();
        config.reloadConfig();
        assert rows.getValueAsList().equals(List.of("你好", "edited"));

        String invalid = "{\"value\":2147483648,\"rows\":[\"keep\"]}";
        Files.writeString(file, invalid);
        config.reloadConfig();
        assert number.getValue() == 42 && rows.get(0).equals("keep");
        Files.writeString(file, "{\"value\":null}");
        config.reloadConfig();
        assert Files.readString(Path.of(file + ".broken")).equals(invalid);
        assert Files.readString(Path.of(file + ".broken.1")).equals("{\"value\":null}");
    }
}
