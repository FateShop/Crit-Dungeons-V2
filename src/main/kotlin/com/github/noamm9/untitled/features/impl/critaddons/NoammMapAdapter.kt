package com.github.noamm9.untitled.features.impl.critaddons

import com.github.noamm9.features.impl.dungeon.map.MapConfig
import com.github.noamm9.features.impl.dungeon.map.DungeonMap
import com.github.noamm9.features.impl.dungeon.map.MapRenderer
import com.github.noamm9.ui.utils.Resolution
import com.github.noamm9.utils.dungeons.map.core.Unknown
import com.github.noamm9.utils.dungeons.map.core.RoomTile
import com.github.noamm9.utils.dungeons.map.core.RoomState
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.handlers.HotbarMapScanner
import com.github.noamm9.utils.dungeons.map.utils.MapUtils
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.untitled.crit.control.ClientControlAdapter
import com.github.noamm9.untitled.crit.movement.TravelRoom
import net.minecraft.client.gui.GuiGraphicsExtractor

internal object NoammMapAdapter {
    // Seed from the exact pinned 1.3.5 contract, then retain actual returned bounds per mode.
    // The renderer draws while measuring, so a separate measuring draw would duplicate effects.
    private val bounds = mutableMapOf(false to (128f to 128f), true to (128f to 140f))

    private fun observedAreas(): List<MapRoomArea> {
        val roomSize = MapUtils.mapRoomSize
        val connector = HotbarMapScanner.quarterRoom.takeUnless { it == -1 } ?: 4
        if (roomSize <= 0 || connector < 0) return emptyList()
        val (cornerX, cornerY) = MapUtils.startCorner
        val startX = if (cornerX == 5) 6f else cornerX.toFloat()
        val startY = if (cornerY == 5) 6f else cornerY.toFloat()
        return DungeonScanner.dungeonList.mapIndexedNotNull { index, tile ->
            if (tile !is RoomTile || index !in 0..120 ||
                (tile.state == RoomState.UNDISCOVERED && !MapConfig.dungeonMapCheater.value)) return@mapIndexedNotNull null
            val unique = tile.uniqueRoom
            val name = unique?.name?.takeUnless { tile.data.isUnknown() }
            val identity = unique?.let { "${it.name}@${it.centerPos}/rotation=${it.rotation}" }
                ?: "tile@${tile.x},${tile.z}/${tile.data.name}"
            val room = TravelRoom(identity, name ?: "Unidentified room at ${tile.x}, ${tile.z}")
            MapContract.roomArea(room, index % 11, index / 11, roomSize, connector, startX, startY)
        }
    }

    /** Reject observations whose rooms/configuration changed after their actual rendered frame. */
    fun rejection(snapshot: MapHitSnapshot?): MapClickReason? = MapContract.observationRejection(snapshot,
        availability() == MapAvailability.LIVE,
        DungeonMap.enabled && MapConfig.mapEnabled.value && MapConfig.dungeonMapCheater.value,
        MapConfig.mapExtraInfo.value, ::observedAreas)
    fun current(snapshot: MapHitSnapshot?): Boolean = rejection(snapshot) == null
    fun availability(): MapAvailability {
        val active = LocationUtils.inDungeon && !LocationUtils.inBoss &&
            com.github.noamm9.untitled.crit.control.ClientControlAdapter.lifecycle.mapAllowed
        return MapContract.availability(active, active && DungeonScanner.dungeonList.any { it !is Unknown })
    }

    fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int,
             viewWidth: Int, viewHeight: Int): MapHitSnapshot? {
        if (width <= 0 || height <= 0) return null
        val extra = MapConfig.mapExtraInfo.value
        val fit = MapFit.inside(x, y, width, height, bounds.getValue(extra))
        withMapStack({ Resolution.push(ctx) }, { Resolution.pop(ctx) }) {
            val pose = ctx.pose()
            withMapStack({ pose.pushMatrix() }, { pose.popMatrix() }) {
                pose.scale(1f / Resolution.scale)
                pose.translate(fit.x, fit.y)
                pose.scale(fit.scale)
                bounds[extra] = MapContract.drawLive { example, extraInfo -> MapRenderer.draw(ctx, example, extraInfo) }
            }
        }
        val state = ClientControlAdapter.coordinator.state
        val epoch = state.runEpoch ?: return null
        return MapHitSnapshot(epoch, state.executionGeneration, viewWidth, viewHeight, extra, fit, observedAreas())
    }
}
