package com.github.noamm9.untitled.features.impl.critaddons

import com.github.noamm9.untitled.crit.control.SessionState
import com.github.noamm9.untitled.crit.movement.TravelRoom
import com.github.noamm9.untitled.crit.movement.TravelEnqueueResult

enum class PopupSurface { GAME, MAP, OTHER }
enum class PopupRequest { OPEN, CLOSE, NONE }
internal enum class MapAvailability { OUTSIDE, EMPTY, LIVE }

internal object MapContract {
    /** Shared by the native popup and the production-backed travel acceptance harness. */
    @Suppress("UNUSED_PARAMETER")
    fun dispatchTravel(snapshot: MapHitSnapshot?, x: Double, y: Double, button: Int,
                       control: Boolean, shift: Boolean, state: SessionState,
                       viewWidth: Int, viewHeight: Int, extraInfo: Boolean,
                       enqueue: (TravelRoom, Long, Long) -> TravelEnqueueResult): TravelEnqueueResult? = null

    fun prerequisiteMessage(feature: Boolean, map: Boolean, cheater: Boolean): String? {
        if (!feature) return "Enable Dungeon Map in Noamm, then open the map again."
        val missing = listOfNotNull("Map Enabled".takeUnless { map }, "Cheater Map".takeUnless { cheater })
        return if (missing.isEmpty()) null
        else "Enable ${missing.joinToString(" and ")} in Noamm's Dungeon Map settings, then open the map again."
    }

    fun availability(activeDungeon: Boolean, knownTile: Boolean) = when {
        !activeDungeon -> MapAvailability.OUTSIDE
        knownTile -> MapAvailability.LIVE
        else -> MapAvailability.EMPTY
    }
    fun press(surface: PopupSurface, matchesBinding: Boolean): PopupRequest {
        if (!matchesBinding) return PopupRequest.NONE
        return when (surface) {
            PopupSurface.GAME -> PopupRequest.OPEN
            PopupSurface.MAP -> PopupRequest.CLOSE
            PopupSurface.OTHER -> PopupRequest.NONE
        }
    }

    fun drawLive(draw: (Boolean, Boolean) -> Pair<Float, Float>) = draw(false, false)
}

/** Rectangles are observations of Noamm's rendered RoomTiles, including room separators. */
internal data class MapRoomArea(val room: TravelRoom, val x: Float, val y: Float,
                                val width: Float, val height: Float)

internal data class MapHitSnapshot(val epoch: Long, val generation: Long,
                                   val viewWidth: Int, val viewHeight: Int, val extraInfo: Boolean,
                                   val fit: MapFit, val areas: List<MapRoomArea>)
