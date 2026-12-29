### v2.8.5+26.2
- The message filter now shows only the active list and its controls. Switching modes saves edits on this page and immediately displays and applies the other list. Switch back to see your previous rules.

### v2.8.4+26.2
- Switch between independent message blacklists and whitelists in `/mn config 3`. Existing rules stay in the blacklist. A whitelist with no valid rules hides all system messages.
- AutoDrop indexes exact item IDs and compiles patterns ahead of time. Incomplete whitelists and damaged rules pause cleanup. Crafter actions are limited to the nine input slots.
- Mending and shulker box tasks wait for the correct menu to sync. AutoFish avoids duplicate reeling and stale casts after world changes.
- Menu tasks validate actions before running. Message commands follow configuration order and skip invalid patterns. Position checks accept either corner order.
- Reduced recurring work in task scheduling, player list sorting, riding and update checks. Task cancellation and replacement take effect in the same tick.
- Settings preserve pending edits and save only changed modules. Damaged files get separate backups. Use `/mn config 6` to open the module list. `/ar reset` only resets riding settings.

### v2.8.3+26.2
- AutoFish stops casting when a fishing rod has 5 or fewer durability points left to prevent it from breaking when reeling in an entity.

### v2.8.2+26.2
Add help menu:
- The `help` sub-command of every module now shows a generated help menu listing all sub-commands with their descriptions
- Clicking an entry fills the command into the chat box, while safe commands such as opening a screen or printing info run right away
- Long menus are paginated, and `/makemoney help` is the overview that links to each module help<br>
Fix `/autodrop ignore set` which never worked because of a mismatched argument name, the slot list no longer needs quotes

### v2.8.1+26.2
Add tab list sorting by player display name:
- Disabled by default. When enabled, the player list shown while holding Tab is sorted by the player display name, which is the prefix a plugin server puts in front of the player name
- On 19 world that prefix is the sub-server the player is on, so players on the same sub-server are grouped together
- Falls back to the player name when the display name is empty, and the vanilla order is kept when disabled

### v2.8.0+26.2
Add mod update check:
- Query the latest version for the current Minecraft version from Modrinth on launch, and show a dialog once the main menu appears when a newer version exists
- The dialog provides Modrinth download and GitHub repository links, and an option to stop reminding about that version
- Release users are only notified about releases, pre-release users are also notified about pre-releases<br>
Remove the config change notice dialog, unused config fields are now pruned automatically on load<br>
AutoRide now searches for the target player within 1.5x the player entity interaction range

### v2.7.2+26.2
Force config file to be read and written in utf-8
Add position check feature

### v2.7.0+26.2
Adapt to 26.2

### v2.6.0+1.21.11
Add highlight entity module<br>
Update english translation

### v2.5.5+1.21.11
Now MenuClick module can operate without delay.<br>
Add task to automatically drop items from shulker box in the inventory


### v2.5.0+1.21.11
Change the Config Array configuration class to generic.<br>
AutoAFK module update:
- Add dynamic attack cycle based on tps
- Add rescue command when tps is below danger threshold
- Add return to command when tps returns to good threshold


### v2.4.0+1.21.11
MendingHelper update:
- When there is netherite equipment in the inventory and its durability is not yet full, it will automatically enchant mending<br>
AutoDrop module update:
- Add durability match sub-condition
- item be clean in container now can be put in the inventory

### v2.3.1+1.21.11 - v2.3.3+1.21.11
AutoDrop module update:
- Add blacklist mode
- Add clean container items function
- Add config gui to fold match condition

### v2.3.0+1.21.11
Rewrite AutoDrop module

### v2.2.2+1.21.11
Optimize AutoDrop module issue:
- Fix match condition issue (before it forgot to initialize)
- Optimize match process, add default namespace for id field, clear tag field if it contains '*'
- Optimize throttle mechanism
- Optimize configuration field class

### v2.2.1+1.21.11
Because too lazy to adapt the container, now the autodrop module will disable drop when opening the container (there was originally an option to control it, but there was actually a problem and it was deleted...)

### v2.2.0+1.21.11
Add menu click module

### v2.1.0+1.21.11
Add message command module

### v2.0.0+1.21.11
- Rewrite configuration management tool
- Module autodrop adds reset configuration and reload configuration function
- Module autodrop adds pick up specified item trigger function (`ClientboundTakeItemEntityPacket`)
- Use task queue instead of eventbus
- Add Gui tool to open config gui
- Add configuration version update prompt window
- Use task queue instead of most tick loop
- Remove loop detection of player riding, listen to packet `ClientboundSetPassengersPacket` to check if player is riding or not
- Cache configuration items
- tag contains `beta` field triggers ci pre-release build

### v1.2.7+1.21.11
autoride can prevent players from riding on you

### v1.2.6+1.21.11
- Add tools to obtain real online players
- Exclude living entities from riding target
- Right-click riding excludes entities with saddle and harness

### v1.2.5+1.21.11
Fix autofish binding issue

### v1.2.1+1.21.11
Module autofish update:
- Add throwing rod with random delay, ranging from 1 to 20 ticks
- Add custom delay for throwing rod
- Improve command feedback information

### v1.2.0+1.21.11
Add autofish module:
- Create task tool class
- Periodic fishing detection: fishing rod is thrown again if it is not in water for a long time [Wiki](https://minecraft.wiki/w/Java_Edition_protocol/Entity_metadata#Fishing_Bobber)
- Can dynamically rotate the angle of view, switching between the direction of the previous rotation and the current rotation

### v1.0.3+1.21.11
Module autodrop adds a drop count control option

### v1.0.1+1.21.11
Split the config gui of each module and create a new main config gui