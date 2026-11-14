package com.github.noamm9.untitled.features.impl.critaddons

import com.github.noamm9.untitled.crit.control.SessionState
import com.github.noamm9.untitled.crit.movement.TravelRoom
import com.github.noamm9.untitled.crit.movement.TravelEnqueueResult

enum class PopupSurface { GAME, MAP, OTHER }
enum class PopupRequest { OPEN, CLOSE, NONE }
internal enum class MapAvailability { OUTSIDE, EMPTY, LIVE }

internal object MapContract {
    /** Shared by the native popup and the production-backed travel acceptance harness. */
    fun dispatchTravel(snapshot: MapHitSnapshot?, x: Double, y: Double, button: Int,
                       control: Boolean, shift: Boolean, state: SessionState,
                       viewWidth: Int, viewHeight: Int, extraInfo: Boolean,
                       enqueue: (TravelRoom, Long, Long) -> TravelEnqueueResult): TravelEnqueueResult? {
        if (snapshot == null || button != 0 || control || shift || !x.isFinite() || !y.isFinite()) return null
        if (state.runEpoch != snapshot.epoch || state.executionGeneration != snapshot.generation ||
            state.stoppedRunEpoch == snapshot.epoch || snapshot.viewWidth != viewWidth ||
            snapshot.viewHeight != viewHeight || snapshot.extraInfo != extraInfo) return null
        val fit = snapshot.fit
        if (!fit.scale.isFinite() || fit.scale <= 0 || !fit.x.isFinite() || !fit.y.isFinite()) return null
        val localX = (x - fit.x) / fit.scale
        val localY = (y - fit.y) / fit.scale
        val rooms = snapshot.areas.filter {
            it.width > 0 && it.height > 0 && localX >= it.x && localX < it.x + it.width &&
                localY >= it.y && localY < it.y + it.height
        }.map { it.room }.distinct()
        // Overlapping observations for different rooms are ambiguous, never a guessed destination.
        val room = rooms.singleOrNull() ?: return null
        return enqueue(room, snapshot.epoch, snapshot.generation)
    }

    /** Mirrors only the pinned renderer's rectangle coordinates, not its discovery or drawing. */
    fun roomArea(room: TravelRoom, column: Int, row: Int, roomSize: Int, connector: Int,
                 startX: Float, startY: Float): MapRoomArea {
        require(column in 0..10 && row in 0..10 && roomSize > 0 && connector >= 0)
        val x = startX + (column shr 1) * (roomSize + connector)
        val y = startY + (row shr 1) * (roomSize + connector)
        val evenX = column and 1 == 0
        val evenY = row and 1 == 0
        return when {
            evenX && evenY -> MapRoomArea(room, x, y, roomSize.toFloat(), roomSize.toFloat())
            !evenX && !evenY -> MapRoomArea(room, x, y, (roomSize + connector).toFloat(), (roomSize + connector).toFloat())
            !evenX -> MapRoomArea(room, x + roomSize, y, connector.toFloat(), roomSize.toFloat())
            else -> MapRoomArea(room, x, y + roomSize, roomSize.toFloat(), connector.toFloat())
        }
    }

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
