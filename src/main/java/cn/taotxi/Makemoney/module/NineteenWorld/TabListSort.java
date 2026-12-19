package cn.taotxi.Makemoney.module.NineteenWorld;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

/**
 * Tab 列表排序。
 *
 * 原版 PlayerTabOverlay 的排序依据是
 * listOrder(倒序) -> 是否旁观者 -> 队伍名 -> 玩家名(忽略大小写)，
 * 插件服给玩家挂的称号前缀存在 PlayerInfo#getTabListDisplayName 里，并不参与原版排序。
 * 开启配置后，改为按显示名排序，把同称号的玩家聚在一起。
 */
public class TabListSort {
    private static final Minecraft client = Minecraft.getInstance();
    private static final NineteenWorldConfig CONFIG = NineteenWorldConfig.getInstance();

    /** 与原版 PlayerTabOverlay#getPlayerInfos 保持一致的条目上限 */
    private static final int MAX_ENTRIES = 80;

    private static final SortCache CACHE = new SortCache();

    static void initialize() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> CACHE.clear());
        CONFIG.tabListSortByDisplayName.onChange((oldValue, newValue) -> CACHE.clear());
    }

    /**
     * @return 按显示名排序后的玩家列表，功能关闭或者拿不到连接时返回 null，此时交回原版处理
     */
    public static List<PlayerInfo> getSortedPlayerInfos() {
        if (!CONFIG.tabListSortByDisplayName.getValue()) return null;
        if (client.player == null) return null;

        ClientPacketListener connection = client.player.connection;
        if (connection == null) return null;

        return CACHE.sort(connection.getListedOnlinePlayers());
    }

    static final class SortCache {
        private record Entry(PlayerInfo player, String text, String key) {}

        private static final Comparator<Entry> ORDER =
            Comparator.comparing(Entry::key, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.player().getProfile().name(), String.CASE_INSENSITIVE_ORDER);

        private final List<Entry> entries = new ArrayList<>();
        private List<PlayerInfo> sorted = List.of();

        List<PlayerInfo> sort(Collection<PlayerInfo> players) {
            // 保留原始顺序以处理排序键相同的玩家。组件可能原地修改，每帧读取一次实际文本。
            boolean changed = players.size() != entries.size();
            int index = 0;
            for (PlayerInfo player : players) {
                String text = displayText(player);
                Entry previous = index < entries.size() ? entries.get(index) : null;
                if (previous == null || previous.player() != player || !previous.text().equals(text)) {
                    String key = text.indexOf('§') < 0 ? text : ChatFormatting.stripFormatting(text);
                    Entry entry = new Entry(player, text, key);
                    if (previous == null) entries.add(entry);
                    else entries.set(index, entry);
                    changed = true;
                }
                index++;
            }
            if (changed) {
                if (index < entries.size()) entries.subList(index, entries.size()).clear();
                sorted = entries.stream().sorted(ORDER).limit(MAX_ENTRIES).map(Entry::player).toList();
            }
            return sorted;
        }

        private static String displayText(PlayerInfo player) {
            Component displayName = player.getTabListDisplayName();
            if (displayName == null) return player.getProfile().name();
            String plain = displayName.tryCollapseToString();
            return plain != null ? plain : displayName.getString();
        }

        void clear() {
            entries.clear();
            sorted = List.of();
        }
    }
}
