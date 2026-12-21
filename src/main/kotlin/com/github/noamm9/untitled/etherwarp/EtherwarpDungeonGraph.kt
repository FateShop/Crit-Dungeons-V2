package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.*
import com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.Tile as WaypointTile
import com.github.noamm9.utils.dungeons.map.core.*
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner

/** Copy pinned Noamm room/door data on the client thread. The search worker sees only immutable records. */
object EtherwarpDungeonGraph {
    private fun id(room:UniqueRoom)="${room.mainRoom.x}:${room.mainRoom.z}"
    fun capture():Layout {
        val tiles=DungeonScanner.dungeonList.toList()
        val rooms=tiles.filterIsInstance<RoomTile>().mapNotNull { it.uniqueRoom }.distinctBy(::id).map { room ->
            Room(id(room),room.tiles.filter { Math.floorMod(it.x+185,32)==0 && Math.floorMod(it.z+185,32)==0 }
                .map { WaypointTile(it.x,it.z) },room.highestBlock)
        }.filter { it.tiles().isNotEmpty() }
        val doors=tiles.filterIsInstance<DoorTile>().mapNotNull { door ->
            val neighbors=door.roomTiles
            val adjacent=neighbors.mapNotNull { it.uniqueRoom }.distinctBy(::id)
            if(adjacent.size!=2)null else Door(id(adjacent[0]),id(adjacent[1]),door.x,door.z,neighbors.first().x!=neighbors.last().x)
        }
        return Layout(rooms,doors)
    }
}
