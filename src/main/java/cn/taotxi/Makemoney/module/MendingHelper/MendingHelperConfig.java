package cn.taotxi.Makemoney.module.MendingHelper;


import java.util.List;

import com.google.gson.JsonArray;

import cn.taotxi.Makemoney.config.ConfigManager;
import cn.taotxi.Makemoney.config.type.ConfigArray;
import cn.taotxi.Makemoney.config.type.ConfigBoolean;
import cn.taotxi.Makemoney.util.StringUtil;


public class MendingHelperConfig extends ConfigManager {
    private static MendingHelperConfig instance = null;
    
    public static MendingHelperConfig getInstance() {
        if (instance == null) {
            instance = new MendingHelperConfig(MendingHelper.MODULE_NAME);
        }
        return instance;
    }

    public MendingHelperConfig(String moduleName) {
        super(moduleName);
    }

    public final ConfigBoolean        autoReplaceEnabled        = new ConfigBoolean("autoReplaceEnabled", false, "吸取到经验时将副手替换为带有经验修补且耐久未满的装备", this);
    public final ConfigBoolean        autoEnchantEnabled        = new ConfigBoolean("autoEnchantEnabled", false, "打开铁砧时自动为装备附魔经验修补", this);
    public final ConfigBoolean        autoDecomposeEnabled      = new ConfigBoolean("autoDecomposeEnabled", false, "站金块上时自动分解装备", this);
    public final ConfigBoolean        onlyDecomposeNoneDamage   = new ConfigBoolean("onlyDecomposeNoneDamage", false, "仅分解满耐久装备", this);
    public final ConfigBoolean        autoRepairEnabled         = new ConfigBoolean("autoRepairEnabled", false, "自动为合金装备附魔经验修补", this);
    public final ConfigArray<Integer> mendingBookPositions      = new ConfigArray<>("mendingBookPositions", List.of(0, 0, 0), "经验修补附魔书容器位置", this, Integer.class);

    public List<Integer> getMendingBookPositions() {
        JsonArray values = mendingBookPositions.getValue();
        if (values.size() != 3) return List.of();
        // 无效坐标视为未设置，避免截断成另一个有效的容器坐标。
        try {
            for (var value : values) {
                if (!value.isJsonPrimitive()) return List.of();
            }
            return List.of(values.get(0).getAsBigDecimal().intValueExact(),
                values.get(1).getAsBigDecimal().intValueExact(),
                values.get(2).getAsBigDecimal().intValueExact());
        } catch (NumberFormatException | ArithmeticException e) {
            return List.of();
        }
    }

    public String getMendingBookPositionsString() {
        List<Integer> positions = getMendingBookPositions();
        return StringUtil.posToString(positions);
    }

    public boolean setMendingBookPosition(String positions) {
        List<Integer> positionsList;
        try {
            positionsList = StringUtil.parseIntPos(positions);
        } catch (NumberFormatException e) {
            return false;
        }
        if (positionsList.size() != 3) {
            return false;
        }
        mendingBookPositions.setValue(positionsList);
        return true;
    }

    public void setMendingBookPosition(int x, int y, int z) {
        mendingBookPositions.setValue(List.of(x, y, z));
    }
}
