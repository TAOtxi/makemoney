<div align="center"><center>

<img alt="Icon" src="../img/icon.png" width="200">

# Makemoney
[![Ask DeepWiki](https://deepwiki.com/badge.svg)](https://deepwiki.com/TAOtxi/makemoney)

</center></div>

| <sub>EN</sub> [English](./README_EN.md) | <sub>ZH</sub> [中文](../README.md) |
| --- | --- |


<br>
Mod specifically designed for the `19 World` Server<br>
But it also has many common features.<br>
ohhhhhhh <br>

## Prerequisites
[Yacl >=3.9.6+26.2-fabric](https://modrinth.com/mod/yacl)

## Changelog
[history.md](./history_en.md)

### Config Gui
Open settings with `/makemoney config`, `/mn config` or Mod Menu. Add a tab number to open it directly. For example, `/mn config 6` opens the module list.

| Tab | 0 | 1 | 2 | 3 | 4 | 5 | 6 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Settings | 19 World | Fishing and mending | AFK | Ignore messages | Message commands | Menu clicks | Modules |

## Feature

### 🗑️ AutoDrop
Discard unnecessary items in the inventory according to the set matching criteria.<br>
Match by name, ID, durability, tags or enchantments. Use `*` for an unrestricted name or ID. In whitelist mode, automatic cleanup and `/ad test` pause when no rules are enabled or an enabled rule is incomplete. Use `/ad config` to complete a rule or remove a damaged entry.

If the whitelist setting is corrupted, the mod backs up the original file, restores whitelist mode and disables existing rules. Review the mode and rules before enabling cleanup.

**Risk of item loss.** `/ad test` drops items according to your rules even when AutoDrop is off. `/ad clean` empties your main inventory and hotbar (slots 9–44), including whitelisted items and protected slots.

Basic commands:
```bash
/autodrop                      # Alias /ad
/ad help                       # Show help
/ad on | off                   # Enable/disable AutoDrop
/ad clean                      # Empty inventory and hotbar, including protected slots
/ad config                     # Open config gui
/ad reload                     # Reload config
/ad interval <tick>            # Set interval for drop
/ad test                       # Drop items once using the current rules
/ad ignore
       ├── current             # Ignore current slot that is not empty
       ├── clear               # Clear ignore list
       └── set 9,10,11         # Protect slots 9–44 using a comma-separated list
/ad timeTrigger on | off       # Enable/disable time trigger drop
/ad itemTrigger on | off       # Enable/disable item trigger drop
/ad containerTrigger on | off  # Enable/disable container trigger drop
```


### 🎣 AutoFish
By listening to network packets, judge whether to catch a fish.<br>
Basic commands:
```bash
/autofish                    # Alias /fish
/fish help                   # Show help
/fish on | off               # Enable/disable AutoFish
/fish config                 # Open config gui
/fish randomDelay on | off   # Enable/disable random delay
/fish throwDelay <tick>      # Set throw delay
```

### ♋ MendingHelper
When obtained experience orb, automatically replace the equipment with mending and less durability to the offhand<br>
When opening the anvil, automatically combined mending book for equipment<br>
When standing on a gold block, automatically trigger equipment salvage (mcmmo)<br>
When there is netherite equipment in the backpack, it automatically retrieves mending book from the container to enchant<br>
Basic commands:
```bash
/mendinghelper                    # Alias /mh
/mh config                        # Open config gui
/mh autoreplace on | off          # Enable/disable automatic replacement of mending equipment to the offhand
/mh autoenchant on | off          # Enable/disable automatic enchantment of mending book for equipment
/mh autodecompose on | off        # Enable/disable automatic equipment salvage
/mh autorepair on | off           # Enable/disable automatic repair of netherite equipment
/mh autorepair setMendingBookPos  # Set the target block position to the mending book position
```

### 🌐 AutoAFK
- Adjust attack interval dynamically based on server tps.<br>
- When server tps falls below the danger threshold, trigger the rescue command.<br>
  - After triggering the rescue command, if the tps recovers to a good threshold, trigger the home command.<br>
- Position check feature: trigger a command when the player is inside the specified area (usually to prevent the player from idling in the lobby).<br>
Basic commands:
```bash
/autoafk                        # Alias /afkk
/afkk config                    # Open config gui
/afkk help                      # Show help
/afkk attack on | off           # Enable/disable adaptive attack
/afkk attack interval <tick>    # Set attack interval
/afkk attack info               # Show attack interval info
/afkk tpsCheck on | off         # Enable/disable tps check
```

### 🐕 AutoRide
The server needs to support right-click players to ride on this player.<br>
Stick it on other players' heads like a dog skin ointment.<br>
You can also prohibit other players from riding on your head (maybe I really should delete this feature).<br>
Basic commands:
```bash
/autoride                  # Alias /ar
/ar help                   # Show help
/ar on | off               # Enable/disable AutoRide
/ar config                 # Open config gui
/ar smoothHead on | off    # Enable/disable smooth head feature
/ar target <name>          # Lock target player name
/ar interval <tick>        # Set check interval
/ar reset                  # Reset only the ride target, interval and smoothHead setting
```

### 😇 AutoRespawn
Skip the death interface and execute a command after resurrection.

### 📣 Listen Server Chat Messages
When the server message matches the set regular expression, the command will be executed.<br>
Support using regular expression to capture the content of the group as command parameters.<br>
For example, someone sends a message to the server: `<Him> Hello bro !`<br>
Set matching rule: `<(\w+)> (.*)`<br>
command can be set to: `/say ${1} send a message: ${2}`<br>
After replacement, it will execute: `/say Him send a message: Hello bro !`<br>
More detailed introduction please refer to the mod config gui in the game.<br>


### 🚫 IgnoreMessage

Open `/mn config 3`, turn on **Enable message filtering**, and select a **Filter mode**. Enter one regular expression per entry in the corresponding list and save.

| Mode | Any rule matches | No match | No valid rules |
| --- | --- | --- | --- |
| Blacklist (default) | Hide | Show | Show all |
| Whitelist | Show | Hide | **Hide all** |

For example, `advertisement` in the blacklist hides system messages containing that word. With `^\[Notice\]` as the only whitelist entry, only system messages starting with `[Notice]` appear. Rules use Java regular expressions and can match part of a message. Empty entries and invalid patterns are skipped.

- Each list can be edited and cleared separately. Switching modes preserves both lists. **Add blacklist presets** saves pending edits before adding presets to the blacklist.
- The existing `ignoreEnabled` switch and `ignoreList` blacklist in `config/makemoney/nineteenworld.json` are preserved. The new `ignoreWhitelistMode` defaults to `false` and `ignoreWhitelist` starts empty.
- Filtering applies to messages delivered through the server system chat packet. Message commands run before filtering. Disable filtering to see all messages again without deleting either list.

### 🎯 MenuClick
All actions are validated before a task starts. Clicks are limited to slots in the chest menu. Hold Ctrl to stop all menu tasks.<br>
```bash
/menuclick                  # Alias /click
/click help                 # Show help
/click config               # Open config gui
/click run <task_name>      # Run task with specified name
```

### RightClickRide
Server needs to support command `/ride`, which can be used to ride on a living entity when look at it.<br>
Right-click a living entity to ride on it. <br>

### Specific tasks
Usage:
```bash
/task <taskName> on | off  # Enable/Disable task
```

#### One click throw out all items from the shulker box in the inventory (Server needs to support player can open shulker in hand by sneak and right-click)
Task name：`dropAllItemFromShulkerBox`<br>
The task moves a nonempty shulker box to the main hand, opens it with a sneak-use action, and checks that the menu contents match the box. After dropping the contents, it waits for the server to sync the empty box before dropping it due south. The task ends when no nonempty boxes remain.

Opening the menu and syncing the empty box each have a 100-tick timeout. Changing slots or worlds, mismatched contents, or a timeout stops the task. The server provides no unique link between a box and its menu. Avoid moving items or opening other containers while the task runs.
