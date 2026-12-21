# Task Status HUD

An always-visible, read-only Dear ImGui overlay using the Crit menu's Roboto font, dark rounded cards and purple accent. It is enabled by default because the requested behavior is persistent visibility, including Idle. It appears while a world is open; the existing menu renderer's OpenGL requirement also applies. The development preview is explicitly gated and can render example tasks without joining a server.

The first row is the current task; up to two following rows describe upcoming steps. The queue comes from the live Blood, Auto Clear, map-travel and Etherwarp controller states. A child task such as pathfinding or confirmed movement appears before its parent clear task. Upcoming rows are intentions, not promises of a discovered full route to Blood: the existing local-door controller still decides each next step.

- Travel percentages use completed/confirmed hops in the current route.
- Clearing percentages are marked **seen**: defeated observed entities divided by all targets observed during this room-clear session, capped below 100. Only entities whose health reaches zero count as defeated; disappearance/unloading alone does not count. Newly discovered mobs can lower this estimate. The server dungeon-map clear checkmark remains the controller's completion authority.
- Pathfinding, doorway/loading and other stages without a measured total show an animated working bar instead of an invented percentage. Queued tasks start at zero.
- Idle, stopped and completed states remain visible. Error/incomplete results are not labelled completed.

Configure **Task Status HUD** through the normal feature settings: Horizontal Position, Vertical Position, HUD Size and Show While Idle. Position uses percentages of available screen space to keep the panel inside the window. Disabling the feature hides it. Rendering does not start tasks, capture game input, change task timing or send packets.

Verification: full build and existing regression checks; native preview screenshots of the three-row HUD; development input-capture assertion with no Crit screen open. Live controller progress still needs an in-game check.

Crash follow-up: repeating `scaleAllSizes(new/old)` rounded style dimensions down across HUD/menu transitions until `WindowMinSize` reached zero and native ImGui asserted. The backend now captures its unscaled style values, restores them before applying a new absolute scale, and clamps minimum window dimensions. The native development preview stress-checks 1,000 scale transitions. No cumulative rescaling is performed each frame.
