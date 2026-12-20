package cn.taotxi.Makemoney.module.MenuClick;

import net.minecraft.world.inventory.ContainerInput;

public final class MenuCheck {
    public static void run() {
        var task = new MenuClickTask("example");
        task.actions.add("  PICK_UP 0  53 0  ");
        task.actions.add("quickMove 1 2");
        task.actions.add("swap 40 5 20");
        task.actions.add("/help");
        var first = task.getAction(0);
        assert first.clickType == ContainerInput.PICKUP && first.slot == 53 && first.delay == 0;
        assert task.getAction(1).clickType == ContainerInput.QUICK_MOVE && task.getAction(1).delay == -1;
        assert task.getAction(2).button == 40 && task.getAction(2).delay == 20;
        assert task.getAction(3).isCommand();

        for (String invalid : new String[]{null, "", "/", "throw 1 54", "throw 1 1 -2", "bad throw 0 1",
                "throw 1 2 invalid", "swap 9 1", "pickUp 2 1", "throw 0 9999999999999999"}) {
            task.actions.set(0, invalid);
            try {
                task.getAction(0);
                throw new AssertionError(invalid);
            } catch (IllegalArgumentException expected) {
                // 无效的动作必须在开始点击前被拒绝。
            }
        }
    }
}
