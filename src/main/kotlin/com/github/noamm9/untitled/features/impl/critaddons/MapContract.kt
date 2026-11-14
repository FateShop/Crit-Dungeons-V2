package com.github.noamm9.untitled.features.impl.critaddons

import com.github.noamm9.untitled.crit.control.SessionState
import com.github.noamm9.untitled.crit.movement.TravelRoom
import com.github.noamm9.untitled.crit.movement.TravelEnqueueResult

enum class PopupSurface { GAME, MAP, OTHER }
enum class PopupRequest { OPEN, CLOSE, NONE }
internal enum class MapAvailability { OUTSIDE, EMPTY, LIVE }

internal object MapContract {
    /** Diagnostic companion for the exact production dispatcher; no observation grants an action token. */
    fun decideTravel(snapshot: MapHitSnapshot?, x: Double, y: Double, button: Int,
                     control: Boolean, shift: Boolean, state: SessionState,
                     viewWidth: Int, viewHeight: Int, extraInfo: Boolean,
                     enqueue: (TravelRoom, Long, Long) -> TravelEnqueueResult): MapClickDecision {
        fun reject(reason: MapClickReason) = MapClickDecision(reason)
        if (button != 0 || control || shift) return reject(MapClickReason.IGNORED)
        if (!x.isFinite() || !y.isFinite()) return reject(MapClickReason.INVALID_INPUT)
        if (snapshot == null) return reject(MapClickReason.NO_FRAME)
        if (state.runEpoch != snapshot.epoch) return reject(MapClickReason.RUN_CHANGED)
        if (state.stoppedRunEpoch == snapshot.epoch) return reject(MapClickReason.STOPPED_RUN)
        if (state.executionGeneration != snapshot.generation) return reject(MapClickReason.GENERATION_CHANGED)
        if (snapshot.viewWidth != viewWidth || snapshot.viewHeight != viewHeight) return reject(MapClickReason.VIEW_CHANGED)
        if (snapshot.extraInfo != extraInfo) return reject(MapClickReason.MAP_SETTINGS_CHANGED)
        val fit = snapshot.fit
        if (!fit.scale.isFinite() || fit.scale <= 0 || !fit.x.isFinite() || !fit.y.isFinite())
            return reject(MapClickReason.INVALID_TRANSFORM)
        val localX = (x - fit.x) / fit.scale
        val localY = (y - fit.y) / fit.scale
        val rooms = snapshot.areas.filter {
            it.width > 0 && it.height > 0 && localX >= it.x && localX < it.x + it.width &&
                localY >= it.y && localY < it.y + it.height
        }.map { it.room }.distinct()
        if (rooms.isEmpty()) return reject(MapClickReason.NO_ROOM)
        // Overlapping observations for different rooms remain ambiguous, never a guessed destination.
        val room = rooms.singleOrNull() ?: return reject(MapClickReason.AMBIGUOUS_ROOM)
        val result = enqueue(room, snapshot.epoch, snapshot.generation)
        return MapClickDecision(if (result.accepted) MapClickReason.ACCEPTED else MapClickReason.ENQUEUE_REJECTED, result)
    }
    /** Shared by the native popup and the production-backed travel acceptance harness. */
    fun dispatchTravel(snapshot: MapHitSnapshot?, x: Double, y: Double, button: Int,
                       control: Boolean, shift: Boolean, state: SessionState,
                       viewWidth: Int, viewHeight: Int, extraInfo: Boolean,
                       enqueue: (TravelRoom, Long, Long) -> TravelEnqueueResult): TravelEnqueueResult? {
        return decideTravel(snapshot, x, y, button, control, shift, state, viewWidth, viewHeight, extraInfo, enqueue).enqueueResult
    }

    /** The native adapter and pure tests share the same frame-currentness decision. */
    fun observationRejection(snapshot: MapHitSnapshot?, live: Boolean, prerequisites: Boolean,
                             extraInfo: Boolean, areas: () -> List<MapRoomArea>): MapClickReason? = when {
        snapshot == null -> MapClickReason.NO_FRAME
        !live -> MapClickReason.MAP_UNAVAILABLE
        !prerequisites -> MapClickReason.PREREQUISITES_DISABLED
        snapshot.extraInfo != extraInfo -> MapClickReason.MAP_SETTINGS_CHANGED
        snapshot.areas != areas() -> MapClickReason.ROOM_DATA_CHANGED
        else -> null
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

internal enum class MapClickReason(val message: String? = null) {
    ACCEPTED, IGNORED,
    NO_FRAME("The map is not ready for selection. Wait for it to draw, then retry."),
    MAP_UNAVAILABLE("The dungeon map is unavailable for this run. Check the current dungeon state."),
    PREREQUISITES_DISABLED("Enable Dungeon Map, Map Enabled and Cheater Map in Noamm, then reopen the popup."),
    MAP_SETTINGS_CHANGED("Map settings changed. Let the map redraw, then retry."),
    ROOM_DATA_CHANGED("Room information changed. Let the map update, then retry."),
    RUN_CHANGED("The dungeon run changed. Reopen the map in the current run."),
    GENERATION_CHANGED("Control state changed after the map drew. Let it redraw, then retry."),
    STOPPED_RUN("Automation stopped for this run. Enter a fresh dungeon to queue travel."),
    VIEW_CHANGED("The window or GUI size changed. Let the map redraw, then retry."),
    INVALID_INPUT("The click coordinates are unavailable. Reopen the map and retry."),
    INVALID_TRANSFORM("The map layout is unavailable. Reopen the map and retry."),
    NO_ROOM("No known room at that point. Click inside a visible room."),
    AMBIGUOUS_ROOM("Room selection is ambiguous. Let the map update, then retry."),
    ENQUEUE_REJECTED("The request was rejected after refreshing current state. Check the run and retry.")
}

internal data class MapClickDecision(val reason: MapClickReason, val enqueueResult: TravelEnqueueResult? = null)
