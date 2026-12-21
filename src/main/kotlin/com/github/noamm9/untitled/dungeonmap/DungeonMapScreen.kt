package com.github.noamm9.untitled.dungeonmap

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.ConfigManager
import com.github.noamm9.untitled.features.impl.untitled.InteractiveDungeonMap as MapFeature
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear
import com.github.noamm9.untitled.ui.CritImGuiBackend
import com.github.noamm9.untitled.ui.CritImGuiSurface
import com.github.noamm9.untitled.ui.CritMenuDesign as D
import imgui.ImGui
import imgui.flag.*
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW
import kotlin.math.*

/** Centered room-selection overlay. Modifier state is captured at mouse-down, not a later render frame. */
class DungeonMapScreen(private val preview:Boolean=false) : Screen(Component.literal("Interactive Dungeon Map")),CritImGuiSurface {
    override val uiScaleMultiplier=0.8f
    init { require(!preview || java.lang.Boolean.getBoolean("crits.menuPreview")) }
    private val s get()=CritImGuiBackend.scale
    private var pending:(()->Unit)?=null
    private var lastLayout:DungeonMapLayout?=null
    private var lastView:MapFeature.View?=null
    private var previewSelection:MapFeature.Selection?=null
    private var testingClicks=false
    override fun applyPendingAction() { val action=pending; pending=null; action?.invoke() }

    override fun drawImGui() {
        val io=ImGui.getIO()
        val view=if(preview) example().copy(selection=previewSelection) else MapFeature.view()
        val windowWidth=io.displaySizeX*.8f
        val windowHeight=io.displaySizeY*.8f
        ImGui.setNextWindowPos((io.displaySizeX-windowWidth)/2,(io.displaySizeY-windowHeight)/2,ImGuiCond.Always)
        ImGui.setNextWindowSize(windowWidth,windowHeight,ImGuiCond.Always)
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding,0f,0f)
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding,12*s)
        ImGui.pushStyleColor(ImGuiCol.WindowBg,D.color(17,20,29,100))
        ImGui.begin("Dungeon map##full-screen",ImGuiWindowFlags.NoTitleBar or ImGuiWindowFlags.NoResize or ImGuiWindowFlags.NoMove or ImGuiWindowFlags.NoSavedSettings or ImGuiWindowFlags.NoScrollbar or ImGuiWindowFlags.NoScrollWithMouse)
        ImGui.popStyleColor(); ImGui.popStyleVar(2)
        ImGui.setCursorPos(26*s,22*s)
        val hx=ImGui.getCursorScreenPosX(); val hy=ImGui.getCursorScreenPosY()
        ImGui.getWindowDrawList().addRectFilled(hx,hy,hx+42*s,hy+42*s,D.color(53,44,77),10*s)
        D.icon("modules",hx+12*s,hy+12*s,18*s,D.accent)
        ImGui.setCursorPos(82*s,21*s); D.title("Dungeon map")
        ImGui.setCursorPos(82*s,50*s); D.small(if(preview) "DEVELOPMENT PREVIEW  /  Example room layout" else "Click to travel. Ctrl + click to travel and clear. Shift + click to select.")
        ImGui.setCursorPos(windowWidth-56*s,24*s)
        val cx=ImGui.getCursorScreenPosX();val cy=ImGui.getCursorScreenPosY()
        if(D.transparentButton("close-map",30*s,30*s)) pending={onClose()}
        D.icon("close",cx+8*s,cy+8*s,14*s)

        val margin=24*s; val gap=16*s; val top=91*s
        val paneHeight=(windowHeight-top-66*s).coerceAtLeast(80*s)
        val detailsWidth=306*s
        val canvasWidth=(windowWidth-margin*2-gap-detailsWidth).coerceAtLeast(80*s)
        panel("map-canvas",margin,top,canvasWidth,paneHeight,D.color(23,27,37,110)) { drawCanvas(view) }
        panel("map-details",margin+canvasWidth+gap,top,detailsWidth,paneHeight,D.color(32,36,51,150)) {
            ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing,8*s,7*s)
            drawDetails(view);ImGui.popStyleVar()
        }
        ImGui.setCursorPos(margin,windowHeight-42*s)
        D.small("LEFT  Travel    /    SHIFT + LEFT  Room secrets    /    CTRL + LEFT  Travel + clear")
        ImGui.setCursorPos(windowWidth-200*s,windowHeight-42*s)
        D.small(if(!preview && MapFeature.mouseBound()) "ESC to close" else "${view.keyName} or ESC to close",D.accent)
        ImGui.end()
    }

    private fun panel(id:String,x:Float,y:Float,w:Float,h:Float,color:Int,draw:()->Unit) {
        ImGui.setCursorPos(x,y)
        ImGui.pushStyleColor(ImGuiCol.ChildBg,color)
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding,20*s,20*s)
        ImGui.beginChild(id,w,h,true,ImGuiWindowFlags.AlwaysUseWindowPadding)
        ImGui.popStyleVar(); ImGui.popStyleColor()
        draw(); ImGui.endChild()
    }

    private fun drawCanvas(view:MapFeature.View) {
        D.small(if(view.inDungeon) "${view.rooms.size} mapped rooms  /  North up" else "DUNGEON OVERVIEW",D.accent)
        if(!view.inDungeon || view.cells.isEmpty()) {
            lastLayout=null; lastView=view
            ImGui.setCursorPosY(ImGui.getWindowHeight()*.4f)
            D.title(if(view.inDungeon) "Waiting for room data" else "Your dungeon map will appear here")
            ImGui.pushStyleColor(ImGuiCol.Text,D.muted)
            ImGui.textWrapped(if(view.inDungeon) "Move through the dungeon while Noamm's room scanner identifies rooms." else "Enter a dungeon to see its mapped rooms and connections. Unknown space cannot be selected.")
            ImGui.popStyleColor(); return
        }
        val x=ImGui.getCursorScreenPosX(); val y=ImGui.getCursorScreenPosY()+12*s
        val availableW=ImGui.getContentRegionAvailX()
        val availableH=(ImGui.getContentRegionAvailY()-22*s).coerceAtLeast(30*s)
        val board=min(availableW,availableH)
        val room=board/7.1f; val gap=room*.22f
        val cells=view.cells.map { DungeonMapLayout.Cell(it.column,it.row,it.roomId,it.selectable) }
        val layout=DungeonMapLayout((x+(availableW-board)/2).toDouble(),(y+(availableH-board)/2).toDouble(),room.toDouble(),gap.toDouble(),cells)
        lastLayout=layout; lastView=view
        val draw=ImGui.getWindowDrawList()
        for(row in 0..10 step 2) for(col in 0..10 step 2) {
            val rect=layout.bounds(DungeonMapLayout.Cell(col,row,null,false))
            draw.addRect(rect.x().toFloat(),rect.y().toFloat(),(rect.x()+rect.width()).toFloat(),(rect.y()+rect.height()).toFloat(),D.color(45,51,68,110),4*s)
        }
        val hovered=layout.hit(ImGui.getIO().mousePosX.toDouble(),ImGui.getIO().mousePosY.toDouble())?.roomId()
        val indexed=view.cells.associateBy { it.column to it.row }
        view.cells.forEach { cell ->
            if(cell.kind==MapFeature.Kind.DOOR && !view.showDoors) return@forEach
            val rect=layout.bounds(DungeonMapLayout.Cell(cell.column,cell.row,cell.roomId,cell.selectable))
            var x0=rect.x().toFloat();var y0=rect.y().toFloat();var x1=(rect.x()+rect.width()).toFloat();var y1=(rect.y()+rect.height()).toFloat()
            if(cell.kind==MapFeature.Kind.DOOR) {
                if(cell.column%2==1) { y0+=rect.height().toFloat()*.35f;y1-=rect.height().toFloat()*.35f }
                else { x0+=rect.width().toFloat()*.35f;x1-=rect.width().toFloat()*.35f }
                draw.addRectFilled(x0,y0,x1,y1,fromArgb(cell.color),2*s);return@forEach
            }
            val selected=cell.roomId!=null && cell.roomId==view.selection?.roomId
            val hover=cell.roomId!=null && cell.roomId==hovered
            val fill=if(cell.kind==MapFeature.Kind.UNKNOWN) D.color(56,61,76) else fromArgb(cell.color)
            draw.addRectFilled(x0,y0,x1,y1,fill,if(cell.column%2==0 && cell.row%2==0) 3*s else 0f)
            if(selected || hover) draw.addRectFilled(x0,y0,x1,y1,D.color(190,151,242,if(selected) 95 else 48))
            val outline=when { selected -> D.accent; hover -> D.text; cell.roomId==view.currentRoom && cell.roomId!=null -> D.green; else -> D.color(223,225,242,70) }
            val thickness=if(selected || hover || cell.roomId==view.currentRoom) 2*s else s
            fun same(dc:Int,dr:Int)=cell.roomId!=null && indexed[cell.column+dc to cell.row+dr]?.roomId==cell.roomId
            if(!same(-1,0))draw.addLine(x0,y0,x0,y1,outline,thickness)
            if(!same(1,0))draw.addLine(x1,y0,x1,y1,outline,thickness)
            if(!same(0,-1))draw.addLine(x0,y0,x1,y0,outline,thickness)
            if(!same(0,1))draw.addLine(x0,y1,x1,y1,outline,thickness)
        }
        ImGui.pushFont(CritImGuiBackend.small)
        view.rooms.values.forEach { info ->
            val rect=layout.bounds(DungeonMapLayout.Cell(info.labelCell.first,info.labelCell.second,info.id,true))
            val px=rect.x().toFloat();val py=rect.y().toFloat();val w=rect.width().toFloat();val h=rect.height().toFloat()
            if(view.showNames) {
                val lines=wrapName(info.name,w-10*s)
                lines.forEachIndexed { i,line ->
                    val tx=px+(w-ImGui.calcTextSizeX(line))/2;val ty=py+h/2+(i-(lines.size-1)/2f)*15*s-6*s
                    draw.addText(tx+s,ty+s,D.color(0,0,0,190),line); draw.addText(tx,ty,D.text,line)
                }
            }
            if(info.state=="GREEN" || info.state=="CLEARED") draw.addCircleFilled(px+w-9*s,py+9*s,3*s,if(info.state=="GREEN")D.green else D.text)
            if(info.state=="FAILED") D.icon("close",px+w-15*s,py+3*s,10*s,D.color(247,119,139))
        }
        ImGui.popFont()
        view.markers.forEach { marker ->
            val point=layout.projectWorld(marker.x,marker.z,-185.0,-185.0)
            val origin=layout.bounds(DungeonMapLayout.Cell(0,0,null,false))
            if(point.x()<origin.x() || point.y()<origin.y() || point.x()>=origin.x()+layout.size() || point.y()>=origin.y()+layout.size()) return@forEach
            val px=point.x().toFloat();val py=point.y().toFloat();val tint=if(marker.self) D.text else D.accent
            draw.addCircleFilled(px,py,if(marker.self)5*s else 4*s,D.color(13,16,25));draw.addCircleFilled(px,py,if(marker.self)3.5f*s else 2.5f*s,tint)
            if(marker.self) {
                val radians=marker.yaw*PI/180
                draw.addLine(px,py,px-sin(radians).toFloat()*11*s,py+cos(radians).toFloat()*11*s,tint,2*s)
            }
        }
        hovered?.let { view.rooms[it] }?.let { info ->
            ImGui.beginTooltip();ImGui.text(info.name);D.small("${friendly(info.type)}  /  ${friendly(info.state)}");D.small("${info.secrets} secrets  /  ${info.crypts} crypts");ImGui.endTooltip()
        }
        ImGui.dummy(availableW,availableH)
    }

    private fun wrapName(name:String,width:Float):List<String> {
        val lines=mutableListOf<String>();var line=""
        name.split(' ').forEach { word -> val next=if(line.isBlank()) word else "$line $word";if(ImGui.calcTextSizeX(next)>width && line.isNotBlank()){lines+=line;line=word}else line=next }
        if(line.isNotBlank())lines+=line
        return lines.take(2).map { value -> var text=value;while(text.length>1 && ImGui.calcTextSizeX(text)>width)text=text.dropLast(1);if(text!=value && text.length>2)text.dropLast(2)+".." else text }
    }
    private fun friendly(value:String)=when(value){"CHAMPION"->"Miniboss";"GREEN"->"Fully cleared";else->value.lowercase().replace('_',' ').replaceFirstChar { it.uppercase() }}
    private fun fromArgb(argb:Int)=D.color((argb ushr 16)and 255,(argb ushr 8)and 255,argb and 255,(argb ushr 24)and 255)
    private fun drawDetails(view:MapFeature.View) {
        D.small("DUNGEON ACTIONS",D.accent)
        ImGui.dummy(0f,5*s)
        ImGui.beginDisabled(preview || !view.inDungeon || NoammAddons.mc.level==null || DungeonBloodClear.view().running)
        ImGui.pushStyleColor(ImGuiCol.Button,D.color(87,61,127))
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered,D.color(111,78,158))
        if(ImGui.button("Clear to Blood",-1f,36*s))pending={DungeonBloodClear.start()}
        if(ImGui.button("Clear All",-1f,36*s))pending={com.github.noamm9.untitled.features.impl.untitled.DungeonClearAll.start()}
        ImGui.popStyleColor(2)
        ImGui.endDisabled()
        D.small("Clear the route from your current room.")
        D.line()
        val selected=view.selection;val info=selected?.let { view.rooms[it.roomId] }
        D.small("ROOM SELECTION",D.accent);ImGui.dummy(0f,8*s)
        if(info==null) {
            D.title("Choose a room")
            ImGui.pushStyleColor(ImGuiCol.Text,D.muted)
            ImGui.textWrapped("Left click a mapped room to travel there. Ctrl + left click also clears it after arrival. Shift + left click selects the room.")
            ImGui.popStyleColor()
        } else {
            D.title(info.name);D.small("${friendly(info.type)}  /  ${friendly(info.state)}")
            D.line();D.small("LAST GESTURE",D.accent)
            ImGui.text(selected.gesture.label)
            D.small(when(selected.gesture){DungeonMapLayout.Gesture.LEFT->"Travel to this room";DungeonMapLayout.Gesture.CTRL_LEFT->"Travel, then clear this room";else->"Collect room secrets"})
            if(!preview) DungeonRoomTravel.statusFor(info.id)?.let { ImGui.pushFont(CritImGuiBackend.small);ImGui.textWrapped(it);ImGui.popFont() }
            D.line();D.small("ROOM DETAILS",D.accent)
            ImGui.text("${info.foundSecrets} / ${info.secrets} secrets")
            ImGui.text("${info.crypts} crypts")
            ImGui.text("${info.cells.count { it.first%2==0 && it.second%2==0 }} room sections")
            D.small("Anchor  ${info.x} / ${info.z}")
            if(!preview)D.small("Saved targets  ${SavedRoomTargets.count(info.id)}")
            ImGui.dummy(0f,10*s)
            if(ImGui.button("Clear selection",-1f,32*s)) pending={if(preview)previewSelection=null else MapFeature.clearSelection()}
        }
        if(!preview&&ImGui.button("Save looked-at block",-1f,32*s))pending={SavedRoomTargets.edit("add")}
        D.line();D.small("CLICK CONTROLS",D.accent)
        listOf("Left click: travel","Shift + left click: select","Ctrl + left click: travel + clear").forEach(ImGui::text)
        D.line();D.small("MAP LEGEND",D.accent)
        D.small("Purple outline   Selected room")
        D.small("Green outline    Your current room")
        D.small("White marker    You")
        D.small("Purple marker   Teammate")
    }

    override fun mouseClicked(event:MouseButtonEvent,isDoubleClick:Boolean):Boolean {
        val mods=event.modifiers()
        val gesture=DungeonMapLayout.Gesture.resolve(event.button(),mods and GLFW.GLFW_MOD_SHIFT!=0,mods and GLFW.GLFW_MOD_CONTROL!=0,mods and GLFW.GLFW_MOD_ALT!=0)
        if(gesture!=null) {
            val window=NoammAddons.mc.window
            val px=event.x*window.screenWidth/window.guiScaledWidth
            val py=event.y*window.screenHeight/window.guiScaledHeight
            val cell=lastLayout?.hit(px,py);val view=lastView
            if(cell!=null && view!=null) {
                if(preview)previewSelection=MapFeature.Selection(view.epoch,cell.roomId(),gesture,cell.column(),cell.row())
                else if(MapFeature.select(view.epoch,cell,gesture)) {
                    val selected=MapFeature.Selection(view.epoch,cell.roomId(),gesture,cell.column(),cell.row())
                    pending={MapFeature.dispatch(selected)}
                }
            }
        }
        if(!testingClicks) CritImGuiBackend.input { backend,window -> backend.mouseButtonCallback(window,event.button(),GLFW.GLFW_PRESS,mods) };return true
    }
    override fun mouseReleased(event:MouseButtonEvent):Boolean { if(!testingClicks) CritImGuiBackend.input { backend,window -> backend.mouseButtonCallback(window,event.button(),GLFW.GLFW_RELEASE,event.modifiers()) };return true }
    override fun mouseScrolled(mx:Double,my:Double,h:Double,v:Double):Boolean { CritImGuiBackend.input { backend,window -> backend.scrollCallback(window,h,v) };return true }
    override fun keyPressed(event:KeyEvent):Boolean {
        if(event.key==GLFW.GLFW_KEY_ESCAPE || (!preview && MapFeature.matchesKey(event.key))){onClose();return true}
        CritImGuiBackend.input { backend,window -> backend.keyCallback(window,event.key,event.scancode,GLFW.GLFW_PRESS,event.modifiers) };return true
    }
    override fun keyReleased(event:KeyEvent):Boolean { CritImGuiBackend.input { backend,window -> backend.keyCallback(window,event.key,event.scancode,GLFW.GLFW_RELEASE,event.modifiers) };return true }
    override fun charTyped(event:CharacterEvent):Boolean { CritImGuiBackend.input { backend,window -> backend.charCallback(window,event.codepoint) };return true }
    override fun init(){super.init();CritImGuiBackend.input { backend,window -> backend.windowFocusCallback(window,true) }}
    override fun extractRenderState(g:GuiGraphicsExtractor,mouseX:Int,mouseY:Int,a:Float){
        g.fill(0,0,width,height,0x18080B12)
        CritImGuiBackend.failureMessage?.chunked(70)?.forEachIndexed { i,line -> g.text(NoammAddons.mc.font,line,12,24+i*12,-1,false) }
    }
    override fun isPauseScreen()=false
    override fun onClose(){NoammAddons.mc.gui.setScreen(null)}
    override fun removed(){lastLayout=null;lastView=null;CritImGuiBackend.releaseInput();ConfigManager.save();super.removed()}

    fun previewVerifyClicks(){
        check(preview)
        val layout=checkNotNull(lastLayout);val window=NoammAddons.mc.window
        fun click(column:Int,row:Int,button:Int,mods:Int){
            val rect=layout.bounds(DungeonMapLayout.Cell(column,row,null,false))
            val x=(rect.x()+rect.width()/2)*window.guiScaledWidth/window.screenWidth
            val y=(rect.y()+rect.height()/2)*window.guiScaledHeight/window.screenHeight
            val event=MouseButtonEvent(x,y,MouseButtonInfo(button,mods))
            mouseClicked(event,false);mouseReleased(event)
        }
        testingClicks=true
        try {
            listOf(0 to DungeonMapLayout.Gesture.LEFT,GLFW.GLFW_MOD_SHIFT to DungeonMapLayout.Gesture.SHIFT_LEFT,
                GLFW.GLFW_MOD_CONTROL to DungeonMapLayout.Gesture.CTRL_LEFT,
                (GLFW.GLFW_MOD_CONTROL or GLFW.GLFW_MOD_SHIFT) to DungeonMapLayout.Gesture.CTRL_LEFT).forEach { (mods,expected) ->
                click(2,2,0,mods);check(previewSelection?.roomId=="library" && previewSelection?.gesture==expected)
            }
            val selected=previewSelection
            click(1,0,0,0);check(previewSelection==selected) // Door.
            click(8,4,0,0);check(previewSelection==selected) // Unknown room.
            click(2,2,1,0);check(previewSelection==selected) // Right click.
            click(4,4,0,0);check(previewSelection?.roomId=="mini") // Not the L room's overall bounding box.
            click(2,2,0,GLFW.GLFW_MOD_SHIFT)
            NoammAddons.logger.info("Interactive dungeon map native clicks: passed at ${window.screenWidth}x${window.screenHeight}")
        } finally { testingClicks=false }
    }
    private fun example():MapFeature.View {
        val cells=mutableListOf<MapFeature.Cell>();val rooms=linkedMapOf<String,MapFeature.Room>()
        fun room(id:String,name:String,type:String,state:String,color:Int,parts:List<Pair<Int,Int>>,secrets:Int=0,crypts:Int=0){
            parts.forEach { (x,y) -> cells+=MapFeature.Cell(x,y,id,MapFeature.Kind.ROOM,color,true) }
            val first=parts.first();rooms[id]=MapFeature.Room(id,name,type,state,-185+first.first*16,-185+first.second*16,secrets,if(state=="GREEN")secrets else 0,crypts,parts,first)
        }
        room("entrance","Entrance","ENTRANCE","CLEARED",0xFF3A7757.toInt(),listOf(0 to 0))
        room("hall","Grand Hall","NORMAL","GREEN",0xFF685044.toInt(),listOf(2 to 0,3 to 0,4 to 0),6,2)
        room("puzzle","Water Board","PUZZLE","DISCOVERED",0xFF715790.toInt(),listOf(6 to 0),3)
        room("library","Library","NORMAL","DISCOVERED",0xFF735746.toInt(),listOf(2 to 2,3 to 2,4 to 2,2 to 3,2 to 4),5,3)
        room("fairy","Fairy","FAIRY","DISCOVERED",0xFF9A648C.toInt(),listOf(6 to 2))
        room("mini","Quartz Knight","CHAMPION","DISCOVERED",0xFFAD914F.toInt(),listOf(4 to 4),1)
        room("trap","Trap","TRAP","UNOPENED",0xFF9C773E.toInt(),listOf(6 to 4),4)
        room("blood","Blood","BLOOD","UNOPENED",0xFF914C56.toInt(),listOf(8 to 2))
        listOf(1 to 0,5 to 0,2 to 1,6 to 1,5 to 2,7 to 2,4 to 3,6 to 3,3 to 4,5 to 4).forEach { (x,y) -> cells+=MapFeature.Cell(x,y,null,MapFeature.Kind.DOOR,0xFF9E9388.toInt(),false) }
        cells+=MapFeature.Cell(8,4,null,MapFeature.Kind.UNKNOWN,0xFF424959.toInt(),false)
        return MapFeature.View(-1,true,rooms,cells,listOf(MapFeature.Marker("You",-153.0,-153.0,true,30f),MapFeature.Marker("Teammate",-121.0,-185.0,false,0f)),"library",null,true,true,"M")
    }
}
