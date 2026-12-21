package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.*
import com.github.noamm9.event.impl.*
import com.github.noamm9.features.Feature
import com.github.noamm9.features.impl.dungeon.map.MapConfig
import com.github.noamm9.untitled.dungeonmap.DungeonMapLayout
import com.github.noamm9.untitled.dungeonmap.DungeonMapScreen
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.utils.GuiUtils
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.dungeons.map.core.*
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.location.LocationUtils
import com.mojang.blaze3d.platform.InputConstants

object InteractiveDungeonMap : Feature(
    name="Interactive Dungeon Map",
    description="Travel to a room with left click, travel and clear with Ctrl-left, or visit saved targets with Shift-left.",
    toggled=false,
    jsonName="crits_interactive_dungeon_map"
) {
    private val openKey by KeybindSetting("Open Map Key",InputConstants.KEY_M)
        .section("Controls").jsonName("crits_map_open_key").withDescription("Open or close the dungeon map while no other screen is open.")
    private val roomNames by ToggleSetting("Show Room Names",true)
        .section("Display").jsonName("crits_map_room_names").withDescription("Label mapped rooms with their detected names.")
    private val doors by ToggleSetting("Show Doors",true)
        .jsonName("crits_map_doors").withDescription("Draw door connections from the existing dungeon map data.")
    private val players by ToggleSetting("Show Players",true)
        .jsonName("crits_map_players").withDescription("Show your position and dungeon teammates on the map.")

    private val roomTargetData by TextInputSetting("Saved Room Targets", "").jsonName("crits_map_targets_v1").hideIf {true}
    private val generatedRoutes by TextInputSetting("Generated secret routes", "{}").jsonName("crits_generated_secrets_v1").hideIf {true}
    fun generated() = generatedRoutes.value
    fun storeGenerated(value:String){generatedRoutes.value=value}
    fun savedTargets()=roomTargetData.value
    fun saveTargets(value:String){roomTargetData.value=value}

    enum class Kind { ROOM, DOOR, UNKNOWN }
    data class Cell(val column:Int,val row:Int,val roomId:String?,val kind:Kind,val color:Int,val selectable:Boolean)
    data class Room(val id:String,val name:String,val type:String,val state:String,val x:Int,val z:Int,
                    val secrets:Int,val foundSecrets:Int,val crypts:Int,val cells:List<Pair<Int,Int>>,val labelCell:Pair<Int,Int>,val roof:Int?=null)
    data class Marker(val name:String,val x:Double,val z:Double,val self:Boolean,val yaw:Float)
    data class Selection(val epoch:Long,val roomId:String,val gesture:DungeonMapLayout.Gesture,val column:Int,val row:Int)
    data class View(val epoch:Long,val inDungeon:Boolean,val rooms:Map<String,Room>,val cells:List<Cell>,
                    val markers:List<Marker>,val currentRoom:String?,val selection:Selection?,val showNames:Boolean,
                    val showDoors:Boolean,val keyName:String)
    private var epoch=0L
    private var lastRefresh=0L
    private var selection:Selection?=null
    private var snapshot=View(0,false,emptyMap(),emptyList(),emptyList(),null,null,true,true,"M")

    override fun init() {
        register<KeyboardEvent.KeyPressed> {
            if(mc.gui.screen()!=null || event.action!=InputConstants.PRESS || !openKey.matches(event.keyEvent.key,false)) return@register
            open(); event.isCanceled=true
        }
        register<MouseClickEvent> {
            if(mc.gui.screen()!=null || event.action!=InputConstants.PRESS || !openKey.matches(event.button,true)) return@register
            open(); event.isCanceled=true
        }
        register<TickEvent.End> { if(System.nanoTime()/1_000_000-lastRefresh>=200) refresh() }
        register<WorldChangeEvent> { reset() }
        register<DungeonEvent.RunStartedEvent> { mc.execute { reset() } }
    }
    override fun onDisable() {
        super.onDisable(); reset()
        // Noamm invokes onDisable during discovery, before Minecraft has constructed its GUI.
        if(mc.gui?.screen() is DungeonMapScreen) GuiUtils.setScreen(null)
    }
    private fun reset() {
        DungeonRoomTravel.stop("Dungeon map reset",false)
        // Discovery-time cleanup must not resolve a key label: that calls GLFW before it is initialized.
        epoch++; selection=null
        snapshot=View(epoch,false,emptyMap(),emptyList(),emptyList(),null,null,roomNames.value,doors.value,snapshot.keyName)
        lastRefresh=0
    }
    fun matchesKey(code:Int,mouse:Boolean=false)=openKey.matches(code,mouse)
    fun mouseBound()=openKey.isMouse
    fun open() {
        DungeonRoomTravel.stop("Map reopened",false)
        if(!enabled) toggle()
        refresh(); GuiUtils.setScreen(DungeonMapScreen())
    }
    fun view():View = snapshot.copy(selection=selection,showNames=roomNames.value,showDoors=doors.value,keyName=openKey.displayName())
    /** Programmatic navigation uses the same validated map-room travel controller without opening a GUI. */
    fun travelTo(roomId:String):Boolean {
        if(!enabled)toggle()
        refresh()
        val room=snapshot.rooms[roomId] ?: return false
        val cell=room.cells.firstOrNull { it.first%2==0 && it.second%2==0 } ?: return false
        DungeonRoomTravel.start(epoch,room,cell.first,cell.second,false)
        return true
    }
    fun clearSelection() { selection=null }

    fun validRequest(viewEpoch:Long,roomId:String)=enabled && viewEpoch==epoch && LocationUtils.inDungeon && roomId in snapshot.rooms
    fun selectedRoom(roomId:String)=snapshot.rooms[roomId]
    fun dispatch(selected:Selection) {
        if(!validRequest(selected.epoch,selected.roomId)) return
        if(selected.gesture==DungeonMapLayout.Gesture.SHIFT_LEFT) {
            return
        }
        selectedRoom(selected.roomId)?.let { DungeonRoomTravel.start(selected.epoch,it,selected.column,selected.row,selected.gesture==DungeonMapLayout.Gesture.CTRL_LEFT) }
    }

    /** Selection is immediate; gameplay actions are dispatched only after the current ImGui frame ends. */
    fun select(viewEpoch:Long,cell:DungeonMapLayout.Cell,gesture:DungeonMapLayout.Gesture):Boolean {
        if(!enabled || viewEpoch!=epoch || !LocationUtils.inDungeon || !cell.selectable()) return false
        refresh()
        if(cell.roomId() !in snapshot.rooms || snapshot.cells.none { it.column==cell.column() && it.row==cell.row() && it.roomId==cell.roomId() && it.selectable }) return false
        selection=Selection(epoch,cell.roomId(),gesture,cell.column(),cell.row())
        return true
    }

    private fun key(room:UniqueRoom)="${room.mainRoom.x}:${room.mainRoom.z}"
    private fun refresh() {
        lastRefresh=System.nanoTime()/1_000_000
        if(!LocationUtils.inDungeon || mc.level==null) {
            selection=null; snapshot=View(epoch,false,emptyMap(),emptyList(),emptyList(),null,null,roomNames.value,doors.value,openKey.displayName()); return
        }
        val roomRefs=linkedMapOf<String,UniqueRoom>()
        val cells=mutableListOf<Cell>()
        DungeonScanner.dungeonList.forEachIndexed { i,tile ->
            if(tile is Unknown || (tile.state==RoomState.UNDISCOVERED && !MapConfig.dungeonMapCheater.value)) return@forEachIndexed
            val column=i%11; val row=i/11
            when(tile) {
                is RoomTile -> {
                    val owner=tile.uniqueRoom
                    val id=owner?.let(::key)
                    val known=owner!=null && !tile.data.isUnknown()
                    if(known) roomRefs[id!!]=owner
                    cells+=Cell(column,row,id,if(known) Kind.ROOM else Kind.UNKNOWN,tile.getColor().rgb,known)
                }
                is DoorTile -> cells+=Cell(column,row,null,Kind.DOOR,tile.getColor().rgb,false)
            }
        }
        val rooms=roomRefs.mapValues { (id,room) ->
            val parts=java.util.List.copyOf(cells.filter { it.roomId==id && it.selectable }.map { it.column to it.row })
            val label=parts.firstOrNull { it.first%2==0 && it.second%2==0 } ?: parts.first()
            Room(id,room.name,room.data.type.name,room.mainRoom.state.name,room.centerPos.x,room.centerPos.z,
                room.data.secrets,room.foundSecrets,room.data.crypts,parts,label,room.highestBlock)
        }
        if(selection?.roomId?.let { it !in rooms }==true) selection=null
        val markers=mutableListOf<Marker>()
        mc.player?.let { p -> markers+=Marker("You",p.x,p.z,true,p.yRot) }
        if(players.value) DungeonListener.dungeonTeammates.forEach { member ->
            val entity=member.entity
            if(entity!=null && entity!==mc.player && !member.isDead) markers+=Marker(member.name,entity.x,entity.z,false,entity.yRot)
        }
        val current=mc.player?.takeIf { it.x in -200.0..-10.0 && it.z in -200.0..-10.0 }
            ?.let { ScanUtils.getRoomFromPos(it.position()) }?.let(::key)
        snapshot=View(epoch,true,java.util.Map.copyOf(rooms),java.util.List.copyOf(cells),if(players.value)java.util.List.copyOf(markers) else emptyList(),current,selection,roomNames.value,doors.value,openKey.displayName())
    }
}
