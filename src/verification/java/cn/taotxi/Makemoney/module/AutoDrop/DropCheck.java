package cn.taotxi.Makemoney.module.AutoDrop;

import com.google.gson.JsonNull;
import com.google.gson.JsonParser;

public final class DropCheck {
    public static void run() {
        var config = AutoDropConfig.getInstance();
        config.loadConfig();
        config.matchItemLists.add(JsonParser.parseString("""
            {"enabled":true,"id":"diamond","name":"*","description":"Group 0"}
            """));
        var raw = config.matchItemLists.getValueAsObject(0);
        assert config.canEditMatchItem(0);
        assert config.getStdMatchItem(0).id.equals("minecraft:diamond");
        assert config.getMatchItemDurability(0) == 0 && config.getMatchItemMinEnchantRequir(0) == -1;
        assert config.getMatchItemTags(0).isEmpty() && config.getMatchItemEnchantments(0).isEmpty();
        assert raw.size() == 4;
        for (String value : new String[]{"null", "1.5", "4294967296", "-3", "true", "[1]"}) {
            raw.add("durability", JsonParser.parseString(value));
            assert !config.canEditMatchItem(0);
            try {
                config.getStdMatchItem(0);
                throw new AssertionError(value);
            } catch (IllegalArgumentException expected) {
                // 编辑器和执行器都应拒绝这些值。
            }
        }
        raw.addProperty("durability", "-2");
        assert config.canEditMatchItem(0) && config.getStdMatchItem(0).durability == -2;
        config.matchItemLists.add(JsonNull.INSTANCE);
        assert !config.canEditMatchItem(1);
        config.addMatchItem();
        assert config.getMatchItemDescription(0).equals("Group 1");
        config.removeMatchItem(2);
        assert config.matchItemLists.size() == 2;
    }
}
