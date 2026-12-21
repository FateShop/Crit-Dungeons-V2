# Crit Addons menu

Open `/crit`. The menu starts on **Home**, with task shortcuts and two visible automation switches.

- **Map** opens room selection. Left-click travels, Ctrl-click travels and clears, and Shift-click visits saved targets/routes.
- **Travel** is the coordinate planner. Its settings panel opens only when requested; experimental options are grouped under Advanced.
- **Blood Rush** contains automatic-start switches, manual start/stop, room clearing and equipment settings.
- **Blood Camp** contains its enable switch, current status, recorded-profile validation/preview and LCM/RCM equipment settings.
- **Testing** guides build verification, travel-only preparation, map trips and packet reporting. Preparation saves the previous auto-start/Camp switches in memory and does not change combat tuning. Restore is available after reopening the menu in the same game session. After a game restart, re-enable desired switches on Home if needed.
- **All settings** browses modules. Global search matches module names/descriptions and visible setting names.
- **Diagnostics** shows route details and provides packet reports.

**Stop all** in the top bar cancels active addon automation. It does not change the saved automatic-start switches. The build currently loaded into Minecraft is displayed in the sidebar and Testing page; replacing the JAR still requires a restart.

No new UI framework or separate settings file is introduced. The existing ImGui backend, purple styling and Noamm configuration persistence are retained. Build verification does not substitute for inspecting the updated interface in the game.
