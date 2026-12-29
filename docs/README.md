<div align="center"><center>

<img alt="Icon" src="./img/icon.png" width="200">

# Makemoney
[![Ask DeepWiki](https://deepwiki.com/badge.svg)](https://deepwiki.com/TAOtxi/makemoney)

</center></div>

| <sub>EN</sub> [English](./en/README_EN.md) | <sub>ZH</sub> [中文](README.md) |
| --- | --- |



<br>
专用于拾玖世界服务器的模组<br>
但也有许多通用的功能<br>
ohhhhhhh <br>

拾玖世界Q群：`518271249`

## 前置模组
[Yacl >=3.9.6+26.2-fabric](https://modrinth.com/mod/yacl)

## 更新日志
[history.md](./history.md)

### 配置界面
通过 `/makemoney config`、`/mn config` 或 Mod Menu 打开配置界面。可在命令后加分页编号，例如 `/mn config 6` 打开模块入口。

| 编号 | 0 | 1 | 2 | 3 | 4 | 5 | 6 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 分页 | 拾玖世界 | 钓鱼与修补 | 挂机 | 消息屏蔽 | 消息命令 | 菜单点击 | 模块入口 |

## Feature

### 🗑️ 自动丢弃 (AutoDrop)
根据设置的匹配条件，将背包内的不需要的物品丢弃。<br>
条件可设置名字、id、耐久、标签、附魔词条匹配。<br>
物品 ID 或名称不需要限制时填 `*`。白名单没有启用的规则，或已启用的规则未填完整时，自动清理和 `/ad test` 都会暂停。可用 `/ad config` 补全规则或逐条删除损坏的规则。

如果配置中的白名单开关损坏，模组会备份原文件，恢复白名单模式并停用已有规则。请先核对模式和规则，再启用清理。

**注意物品丢失风险。** `/ad test` 会按规则实际丢弃物品，即使自动丢弃处于关闭状态。`/ad clean` 会直接清空主背包和快捷栏（槽位 9–44），忽略白名单和受保护槽位。

基础命令：
```bash
/autodrop                      # 别名 /ad
/ad help                       # 查看帮助
/ad on | off                   # 开启/关闭丢弃功能
/ad clean                      # 清空主背包和快捷栏，忽略保护槽位
/ad config                     # 打开配置界面
/ad reload                     # 重新加载配置
/ad interval <tick>            # 设置定时触发丢弃的间隔（单位：tick）
/ad test                       # 按规则实际丢弃一次
/ad ignore
       ├── current             # 忽略当前背包内不为空的槽位
       ├── clear               # 清空忽略列表
       └── set 9,10,11         # 设置忽略槽位（9–44），用逗号分隔
/ad timeTrigger on | off       # 开启/关闭 时间触发丢弃功能
/ad itemTrigger on | off       # 开启/关闭 拾取指定掉落物触发丢弃功能
/ad containerTrigger on | off  # 开启/关闭 打开容器时触发丢弃功能
```

### 🎣 自动钓鱼 (AutoFish)
通过监听网络数据包判断是否上钩。<br>
基础命令：
```bash
/autofish                    # 别名 /fish
/fish help                   # 查看帮助
/fish on | off               # 开启/关闭自动钓鱼
/fish config                 # 打开配置界面
/fish randomDelay on | off   # 开启/关闭随机延迟功能
/fish throwDelay <tick>      # 设置抛掷延迟（单位：tick）
```

### ♋ 装备分解辅助 (MendingHelper)
吸取到经验球时，自动替换带有经验修补且耐久未满的装备到副手<br>
打开铁砧时，自动为装备附魔经验修补<br>
站在金块上时，自动触发装备分解 (mcmmo)<br>
背包内存在合金装备时，自动从容器中拿取经验修补进行附魔（可搭配自动钓鱼）<br>
基础命令：
```bash
/mendinghelper                    # 别名 /mh
/mh config                        # 打开配置界面
/mh autoreplace on | off          # 开启/关闭 自动替换经验修补装备到副手
/mh autoenchant on | off          # 开启/关闭 自动为装备附魔经验修补
/mh autodecompose on | off        # 开启/关闭 自动触发装备分解
/mh autorepair on | off           # 开启/关闭 自动修复合金装备
/mh autorepair setMendingBookPos  # 设置存储经验修补附魔书的容器坐标为注视的方块
```

### 🌐 自动挂机 (AutoAFK)
- 根据服务器tps动态调整攻击周期。<br>
- 当服务器tps低于危险阈值时，则触发补救命令。<br>
  - 触发补救命令后，若tps回升到良好阈值，则触发归位命令。<br>
- 位置检测功能：当玩家处于指定范围内时触发命令（一般是防止玩家睡大厅）。<br>
基础命令：
```bash
/autoafk                        # 别名 /afkk
/afkk config                    # 打开配置界面
/afkk help                      # 查看帮助
/afkk attack on | off           # 开启/关闭 自适应攻击
/afkk attack interval <tick>    # 设置攻击周期
/afkk attack info               # 查看攻击周期相关数据
/afkk tpsCheck on | off         # 开启/关闭tps检查功能
```

### 🐕 狗皮膏药 (AutoRide) (需要服务器支持右键玩家即可坐到此玩家头上)
像个狗皮膏药一样黏在其它玩家头上<br>
也可以禁止别的玩家骑你头上（或许我真该把这功能删掉）<br>
基础命令：
```bash
/autoride                  # 别名 /ar
/ar help                   # 查看帮助
/ar on | off               # 开启/关闭自动骑乘
/ar config                 # 打开配置界面
/ar smoothHead on | off    # 开启/关闭光滑头功能
/ar target <name>          # 锁定目标玩家
/ar interval <tick>        # 设置判断周期（单位：tick）
/ar reset                  # 仅重置骑乘目标、判断周期和光滑头设置
```

### 😇自动复活
跳过死亡界面，并在复活后执行某个命令。

### 📣 监听服务器聊天消息
当服务器消息匹配到设定的正则表达式，将执行命令。<br>
支持使用正则表达式捕获组的内容作为命令参数。<br>
例如，匹配来自拾玖群发送到服务器的消息: `宁【量产plus型云计算中心版】：&v TAOtxi 1000块钱`<br>
设置匹配规则: `^\[!\]\[拾玖世界同好会.*?\(腐竹Q号\)>&v (\w+) (\d+)块?钱?$`<br>
其命令可以设置为 `/pay ${1} ${2}`，经过替换，将执行 `/pay TAOtxi 1000`。<br>
更详细的介绍请参考游戏中，模组配置界面的介绍。<br>

### 🚫 消息屏蔽 (IgnoreMessage)

输入 `/mn config 3`，打开「启用消息屏蔽」，选择「过滤模式」，在对应名单中每行填写一条正则表达式，保存后生效。

| 模式 | 匹配任一条规则 | 没有匹配 | 没有有效规则 |
| --- | --- | --- | --- |
| 黑名单（默认） | 隐藏 | 显示 | 全部显示 |
| 白名单 | 显示 | 隐藏 | **全部隐藏** |

例如，在黑名单中填 `广告` 会隐藏含有“广告”的系统消息。在白名单中填 `^【公告】` 则只显示以“【公告】”开头的系统消息。规则直接使用 Java 正则表达式，可匹配消息的一部分。空项和语法错误的正则会跳过。

- 页面只显示当前名单。点击「过滤模式」会自动保存本页开关和当前名单，立即显示并使用另一份名单。切回时保留原规则。清空只影响当前名单。「添加黑名单预设」会先保存当前编辑，再把预设追加到黑名单。
- 配置位于 `config/makemoney/nineteenworld.json`。旧版 `ignoreEnabled` 总开关和 `ignoreList` 黑名单原样保留。新增 `ignoreWhitelistMode`（默认 `false`）和 `ignoreWhitelist`（默认空列表）。
- 只过滤服务器通过系统消息包发送的内容。消息命令先于过滤执行。关闭消息屏蔽即可恢复显示，不必删除名单。

### 🎯 菜单点击 (menuClick)
任务会先校验完整的动作列表。点击范围限于当前箱子菜单的槽位，按住 Ctrl 可停止所有菜单任务。<br>
基础命令：
```bash
/menuclick                  # 别名 /click
/click help                 # 查看帮助
/click config               # 打开配置界面
/click run <task_name>      # 执行指定任务
```

### 快捷骑乘 (RightClickRide)
空手右键生物即可骑乘 <br>
原理为使用服务器的 `/ride` 命令。

### 特定任务
使用方法：
```bash
/task <taskName> on | off  # 开启/关闭
```

#### 一键丢出背包内潜影盒的所有物品（需服务器支持潜行+右键打开潜影盒）
任务名称：`dropAllItemFromShulkerBox`<br>
任务会把非空潜影盒换到主手，模拟潜行右键，并核对打开的潜影盒与手中物品的内容。丢出盒内物品后，任务会等待服务器同步空盒，再向正南方丢弃盒子。背包中没有非空潜影盒时自动结束。

每次等待开盒或空盒同步最多 100 tick。换槽、换世界、内容不符或超时会停止任务。服务器没有提供盒子与菜单的唯一关联，操作期间请勿手动换物或开箱。
