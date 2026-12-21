package com.github.noamm9.untitled.autoclear

import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear
import com.github.noamm9.untitled.features.impl.untitled.DungeonStartOpener

/** Stop coordinators before their child tasks. Callers handle their own planner and recovery cleanup. */
internal fun stopDungeonTasks(reason: String) {
    DungeonStartOpener.stop(reason, notify = false)
    DungeonBloodCamp.stop(reason, notify = false)
    DungeonBloodClear.stop(reason, notify = false)
    DungeonAutoClear.stop(reason, notify = false)
    DungeonRoomTravel.stop(reason, notify = false)
}
