package cn.taotxi.Makemoney.module.AutoAFK;

import net.minecraft.client.Minecraft;

public class calcServerTps {
    private static final Minecraft client = Minecraft.getInstance();
    private static long lastTick = -1;
    private static long lastTime = -1;
    private static float msTps = 50f;
    private static boolean sampled;

    public static void onSetTime(long currentTick) {
        if (lastTick == -1 || currentTick < lastTick) {
            reset();
            lastTick = currentTick;
            lastTime = System.nanoTime();
            return;
        }

        long currentTime = System.nanoTime();
        long deltaTick = currentTick - lastTick;

        if (deltaTick == 0) {
            return;
        }

        long deltaTime = currentTime - lastTime;
        lastTime = currentTime;
        lastTick = currentTick;

        float instanceMsTps = (float) deltaTime / (float) deltaTick / 1e6f;
        msTps = 0.9f * msTps + 0.1f * instanceMsTps;
        sampled = true;
    }

    static boolean hasSample() {
        // 补救命令可能切换维度，初始的 20 TPS 不能作为服务器已恢复的依据。
        return sampled || client.hasSingleplayerServer();
    }

    public static void reset() {
        lastTick = -1;
        lastTime = -1;
        msTps = 50f;
        sampled = false;
    }

    public static float getTps() {
        float msTps = getMsTps();

        if (msTps <= 50f) {
            return 20.0f;
        }
        return round2(1000 / msTps);
    }

    public static float getMsTps() {
        if (client.hasSingleplayerServer()) {
            return client.getSingleplayerServer().getAverageTickTimeNanos() / 1e6f;
        }

        if (msTps <= 50.0f) {
            return 50.0f;
        }
        return round2(msTps);
    }

    private static float round2(float value) {
        return Math.round(value * 10) / 10f;
    }
}
