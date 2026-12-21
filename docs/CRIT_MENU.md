# Crit Addons menu

Open `/crit` or `/crit menu`. Existing `/crit etherwarp ...` commands remain available.

The charcoal and purple menu uses **Dear ImGui**, through the bundled imgui-java 1.89.0 binding and OpenGL backend. Text uses the bundled Roboto Medium font (Apache 2.0; license beside the font). Buttons, tabs, sliders, checkboxes, color pickers, inputs, and scrolling are rendered by ImGui. Minecraft hosts the screen and forwards input. This menu does not use Taunahi's renderer.

This implementation requires the OpenGL graphics backend; the user's instance was verified to use OpenGL. On Vulkan it displays an explicit compatibility message and leaves existing commands available; it does not change the game's renderer selection. Native libraries for Windows, Linux, and macOS are bundled, although this integration has only been run on Windows. Existing Minecraft LWJGL libraries are reused.

## Use the menu

- **Overview:** destination, route summary, and a shortcut to Etherwarp.
- **Modules:** browse cards for discovered Crit addon features, enable or disable them, and open their configuration drawer.
- **Map:** opens the dedicated Interactive Dungeon Map. `/crit map` also opens it and enables its default M binding. Left click travels, Ctrl+left travels and clears, and Shift+left selects only. See `INTERACTIVE_DUNGEON_MAP.md` for equipment, destination-resolution, and cancellation behavior.
- **Routes:** enable Etherwarp, enter solid landing-block X/Y/Z coordinates, or select the block you were looking at when opening the menu. Calculate a route, then choose Run or Confirmed. Both close the menu before starting. Hold your Etherwarp item first. Stop is available beside the route actions; `/crit etherwarp stop` also remains available. The planner shows route counts and landing steps without sharing its scroll position with settings.
- **Auto Clear:** explicitly start the room-local clearing session; review hotbar requirements and configure Combat, Positioning, and Controls in the drawer. See `DUNGEON_AUTO_CLEAR.md` for the complete targeting/stop behavior. Saved module enablement never starts combat on launch.
- **Diagnostics:** planner result, node/ray counts, progress, scrollable landing-block steps, and chat reports for the route, terrain map, and packets.

The interface has separate sidebar, header, content, settings, and status panels. Etherwarp settings live in a closable right-hand drawer under General, Display, Run, and Advanced. Each setting has a description; toggles use animated switches. The header search matches setting names and descriptions across groups, and module names/descriptions on the Modules page. The settings drawer scrolls independently, and each feature/group has its own scroll position. Controls edit the original upstream setting objects; NoammAddons persists them, and closing the screen requests a save. No second configuration file is introduced.

The menu scales to the game window, keeps world simulation running, and supports mouse input, Tab/Shift+Tab navigation among text fields and action buttons, Enter/Space for focused buttons, and Escape to close. Opening a screen during an active Etherwarp run retains the existing runner's screen-interruption behavior.

## Development

Screen state, layout, and input forwarding live in `src/main/kotlin/com/github/noamm9/untitled/ui/CritMenuScreen.kt`. `CritMenuDesign.kt` contains menu-only vector icons, text helpers, and animated switches. `CritImGuiBackend.kt` owns the ImGui context, themed style, fonts, GLFW adapter, and OpenGL renderer. `CritImGuiRenderMixin` draws into Minecraft 26.2's main color texture after `GameRenderer.render`, restoring the previously bound framebuffer. The ImGui backend restores its other GL state. Callbacks are forwarded from the screen instead of replacing Minecraft's GLFW callbacks. Closing releases input; client shutdown disposes native/GL resources.

The feature exposes a read-only `menuState()` snapshot; route calculation and execution remain in the existing feature. UI actions that change screens or operate the feature execute after the ImGui frame ends. Setting controls edit the same pinned Noamm configuration objects; setting actions and lifecycle calls retain their original owners. The menu implements every setting type currently used by this addon's two features; future unsupported types display a link-by-command hint to `/na` until an ImGui adapter is added.

With JDK 25 selected, `./gradlew.bat runClient -PcritMenuPreview=true` opens a 1600 by 1000 development window without joining a server. It captures the menu and a labelled example full-screen map, closes/reopens the screen, resizes to 1000 by 660, verifies native mouse-event selections again, captures the map and non-dungeon empty state, then exits. This exercises layout, resizing, context reuse, and input cleanup. The preview requires the explicit property and is inactive in normal launches.

Verify coordinate validation, looked-at selection, tabs/search, scrolling, expanded color controls, feature toggles, saved settings after restart, route calculation, and both run modes inside a world. A successful build does not establish server behavior.
