package com.github.noamm9.untitled.ui

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.ConfigHolder
import com.github.noamm9.config.ConfigManager
import com.github.noamm9.config.types.*
import com.github.noamm9.features.Feature
import com.github.noamm9.features.FeatureManager
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear
import com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear
import com.github.noamm9.untitled.features.impl.untitled.RoomConnectivity
import com.github.noamm9.untitled.features.impl.untitled.InteractiveDungeonMap
import imgui.ImGui
import imgui.flag.*
import imgui.type.ImInt
import imgui.type.ImString
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import org.lwjgl.glfw.GLFW
import java.awt.Color
import com.github.noamm9.untitled.ui.CritMenuDesign as D

/** UI state is local; all settings, planning, and execution remain owned by the existing features. */
class CritMenuScreen : Screen(Component.literal("Crit Addons")), CritImGuiSurface {
    private val engine get() = EtherwarpPathFinder
    private var page = "Overview"
    private var selected: Feature = EtherwarpPathFinder
    private var drawer = false
    private var group = "General"
    private val search = ImString(160)
    private val initial = engine.menuState()
    private val coordinates = arrayOf(ImInt(initial.target?.x() ?: 0), ImInt(initial.target?.y() ?: 0), ImInt(initial.target?.z() ?: 0))
    private val lookedAt = (NoammAddons.mc.hitResult as? BlockHitResult)?.takeIf { it.type == HitResult.Type.BLOCK }?.blockPos
    private var pendingAction: (() -> Unit)? = null
    private var notice = ""
    private var lastSettingsSearch = ""
    private var captureBind:KeybindSetting?=null
    private val s get() = CritImGuiBackend.scale
    private val addonFeatures get() = FeatureManager.features.filter { it.javaClass.name.startsWith("com.github.noamm9.untitled.") && !it.javaClass.name.contains(".features.impl.garden.") }.sortedBy { it.name }
    private val quietWindow = ImGuiWindowFlags.NoScrollbar or ImGuiWindowFlags.NoScrollWithMouse

    private fun action(block: () -> Unit) { pendingAction = block }
    override fun applyPendingAction() { val callback = pendingAction; pendingAction = null; callback?.invoke() }
    private fun button(text: String, width: Float = 0f, enabled: Boolean = true, primary: Boolean = false, onClick: () -> Unit) {
        if (primary) {
            ImGui.pushStyleColor(ImGuiCol.Button, D.color(153, 111, 213))
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, D.color(174, 133, 231))
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, D.color(135, 91, 197))
        }
        ImGui.beginDisabled(!enabled)
        if (ImGui.button(text, width * s, 32 * s)) action(onClick)
        ImGui.endDisabled()
        if (primary) ImGui.popStyleColor(3)
    }
    private fun iconButton(id: String, type: String, size: Float = 30f, callback: () -> Unit) {
        val x = ImGui.getCursorScreenPosX(); val y = ImGui.getCursorScreenPosY()
        if (D.transparentButton(id, size * s, size * s)) action(callback)
        if (ImGui.isItemHovered()) ImGui.getWindowDrawList().addRectFilled(x,y,x+size*s,y+size*s,D.color(65,65,89),6*s)
        D.icon(type,x+(size-14)*s/2,y+(size-14)*s/2,14*s)
    }
    private fun card(id: String, height: Float, block: () -> Unit) {
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 16*s, 16*s)
        ImGui.pushStyleColor(ImGuiCol.ChildBg, D.card)
        ImGui.beginChild(id, 0f, height*s, true, quietWindow or ImGuiWindowFlags.AlwaysUseWindowPadding)
        ImGui.popStyleColor(); ImGui.popStyleVar()
        block(); ImGui.endChild()
    }
    private fun panel(id: String, x: Float, y: Float, w: Float, h: Float, padding: Float = 18f, background: Int = D.color(29,32,45), scroll: Boolean = false, block: () -> Unit) {
        ImGui.setCursorPos(x*s,y*s)
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, padding*s, padding*s)
        ImGui.pushStyleColor(ImGuiCol.ChildBg,background)
        ImGui.beginChild(id,w*s,h*s,true,ImGuiWindowFlags.AlwaysUseWindowPadding or if (scroll) 0 else quietWindow)
        ImGui.popStyleColor(); ImGui.popStyleVar()
        block(); ImGui.endChild()
    }
    private fun navigate(destination: String) { captureBind=null; page = destination; search.set(""); notice = ""; drawer = false; selected = if(destination=="Auto Clear") DungeonAutoClear else engine; group = "General" }
    private fun configure(owner: Feature) { captureBind=null; selected = owner; drawer = true; group = "General"; search.set("") }

    override fun drawImGui() {
        val io = ImGui.getIO()
        ImGui.setNextWindowPos((io.displaySizeX-1280*s)/2,(io.displaySizeY-780*s)/2,ImGuiCond.Always)
        ImGui.setNextWindowSize(1280*s,780*s,ImGuiCond.Always)
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding,0f,0f)
        ImGui.pushStyleColor(ImGuiCol.WindowBg,0)
        ImGui.begin("Crit Addons##root",ImGuiWindowFlags.NoTitleBar or ImGuiWindowFlags.NoResize or ImGuiWindowFlags.NoMove or ImGuiWindowFlags.NoSavedSettings or quietWindow)
        ImGui.popStyleColor(); ImGui.popStyleVar()
        panel("sidebar",0f,0f,190f,780f) { drawNavigation() }
        panel("header",202f,0f,1078f,58f,14f) { drawHeader() }
        val contentWidth = if (drawer) 648f else 1078f
        panel("workspace",202f,70f,contentWidth,660f,22f,D.color(23,26,35),scroll=true) {
            when(page) { "Routes" -> drawRoutes(); "Auto Clear" -> drawAutoClear(); "Modules" -> drawModules(); "Diagnostics" -> drawDiagnostics(); "Blood Camp" -> drawCamp(); "Testing" -> drawTesting(); else -> drawOverview() }
        }
        if (drawer) panel("configuration",862f,70f,418f,660f,20f,D.color(34,37,53)) { drawSettings() }
        panel("status",202f,742f,1078f,38f,10f) {
            val x=ImGui.getCursorScreenPosX(); val y=ImGui.getCursorScreenPosY()
            ImGui.getWindowDrawList().addCircleFilled(x+5*s,y+7*s,3*s,if(engine.menuState().running) D.green else D.accent)
            ImGui.setCursorPosX(24*s)
            val value=notice.ifEmpty { if(page=="Auto Clear") DungeonAutoClear.view().status else engine.menuState().status }
            D.small(value.take(135))
            if(ImGui.isItemHovered()) ImGui.setTooltip(value)
        }
        ImGui.end()
    }

    private fun drawNavigation() {
        val x=ImGui.getCursorScreenPosX(); val y=ImGui.getCursorScreenPosY()
        D.icon("brand",x+2*s,y+6*s,23*s,D.accent)
        ImGui.setCursorPosX(52*s); D.title("Crit Addons")
        ImGui.setCursorPosY(84*s); D.small("WORKSPACE")
        val items=listOf(Triple("Overview","overview","Start here: shortcuts and automation switches"),Triple("Map","modules","Choose a room and travel"),Triple("Routes","route","Travel to block coordinates"),Triple("Auto Clear","pulse","Clear a room or rush to Blood"),Triple("Blood Camp","pulse","Prepare and kill Blood waves"),Triple("Testing","settings","Guided packet testing"),Triple("Modules","modules","Browse every module and its settings"),Triple("Diagnostics","settings","Planner and packet reports"))
        items.forEach { (name,icon,hint) ->
            val rx=ImGui.getCursorScreenPosX(); val ry=ImGui.getCursorScreenPosY(); val w=ImGui.getContentRegionAvailX()
            if(D.transparentButton("nav$name",w,38*s)) action { if(name=="Map") InteractiveDungeonMap.open() else navigate(name) }
            val active=page==name; val hover=ImGui.isItemHovered()
            if(active || hover) ImGui.getWindowDrawList().addRectFilled(rx,ry,rx+w,ry+38*s,if(active) D.color(65,52,91) else D.color(43,46,62),6*s)
            D.icon(icon,rx+12*s,ry+11*s,16*s,if(active) D.accent else D.muted)
            D.label(when(name){"Overview"->"Home";"Routes"->"Travel";"Auto Clear"->"Blood Rush";"Modules"->"All settings";else->name},rx+39*s,ry+11*s,if(active) D.accent else D.text)
            if(hover) ImGui.setTooltip(hint)
        }
        ImGui.setCursorPosY(665*s); D.line()
        D.small("CRIT ADDONS  /  v1.0")
        D.small(com.github.noamm9.untitled.autoclear.AutomationJournal.buildId().substringAfter('+').take(12))
        D.small("Minecraft 26.2")
        ImGui.dummy(0f,9*s)
        D.small("Made for NoammAddons",D.accent)
    }

    private fun drawHeader() {
        D.title(when(page) { "Overview"->"Home"; "Routes" -> "Travel"; "Auto Clear"->"Blood Rush"; "Modules"->"All settings";else -> page })
        ImGui.sameLine(); ImGui.alignTextToFramePadding()
        D.small(when(page) { "Routes" -> " /  Plan & run routes"; "Auto Clear" -> " /  Starred mob clearing"; "Modules" -> " /  Manage modules"; "Diagnostics" -> " /  Live information"; else -> " /  Your dungeon toolkit" })
        ImGui.setCursorPos(610*s,12*s)
        ImGui.setNextItemWidth(240*s)
        if(ImGui.inputTextWithHint("##global-search","Search modules & settings...",search) && search.get().isNotBlank() && page!="Modules") {
            page="Modules";drawer=false
        }
        ImGui.sameLine();button("Stop all",105f) {CritMenuWorkflow.stopAll();notice="All active automation stopped."}
        ImGui.sameLine(); iconButton("close-menu","close") { onClose() }
    }

    private fun drawRoutes() {
        val state=engine.menuState()
        val x=ImGui.getCursorScreenPosX(); val y=ImGui.getCursorScreenPosY()
        ImGui.getWindowDrawList().addRectFilled(x,y,x+44*s,y+44*s,D.color(52,44,76),10*s)
        D.icon("route",x+12*s,y+12*s,20*s,D.accent)
        ImGui.dummy(44*s,44*s); ImGui.sameLine(); ImGui.beginGroup()
        D.title("Etherwarp routes"); D.small("Find your way through the dungeon."); ImGui.endGroup()
        ImGui.setCursorPos(ImGui.getWindowWidth()-66*s,31*s)
        if(D.switch("engine-enabled",engine.enabled)) action { engine.toggle() }
        if(ImGui.isItemHovered()) ImGui.setTooltip(if(engine.enabled) "Disable Etherwarp Path Finder" else "Enable Etherwarp Path Finder")
        ImGui.setCursorPosY(86*s)
        card("destination",176f) {
            D.small("DESTINATION",D.accent)
            if(ImGui.beginTable("coordinates",3,ImGuiTableFlags.SizingStretchSame)) {
                listOf("X","Y","Z").forEach { axis -> ImGui.tableNextColumn(); D.small(axis) }
                ImGui.tableNextRow()
                listOf("X","Y","Z").forEachIndexed { i,axis ->
                    ImGui.tableNextColumn(); ImGui.setNextItemWidth(-1f)
                    ImGui.inputInt("##coordinate$axis",coordinates[i],0,0)
                }
                ImGui.endTable()
            }
            button("Set target",110f,NoammAddons.mc.level!=null,true) {
                val a=coordinates.map { it.get() }
                if(a[0] !in -30000000..30000000 || a[2] !in -30000000..30000000 || a[1] !in -2048..2048) notice="Enter valid whole-number block coordinates."
                else { engine.setTarget(BlockPos(a[0],a[1],a[2])); notice="" }
            }
            ImGui.sameLine(); button("Use looked-at block",172f,lookedAt!=null) {
                lookedAt?.let { engine.setTarget(it); coordinates[0].set(it.x); coordinates[1].set(it.y); coordinates[2].set(it.z); notice="" }
            }
            if(ImGui.isItemHovered()) ImGui.setTooltip("Select the solid block you were looking at before opening the menu.")
            D.small("Choose the solid support block you want to land on.")
        }
        val canRun=engine.enabled && !state.running && !state.route?.steps().isNullOrEmpty() && NoammAddons.mc.level!=null
        button("Calculate",110f,engine.enabled && state.target!=null && NoammAddons.mc.level!=null,true) { notice=""; engine.calculate() }
        ImGui.sameLine(); button("Predictive run",120f,canRun) { NoammAddons.mc.gui.setScreen(null); engine.runRoute() }
        ImGui.sameLine(); button("Run confirmed",125f,canRun) { NoammAddons.mc.gui.setScreen(null); engine.runRoute(confirmedOnly=true) }
        ImGui.sameLine(); button("Stop",60f,state.running) { engine.stopRun() }
        ImGui.sameLine(); button("Clear",60f) { engine.clear(); notice="" }
        card("route-overview",230f) {
            D.small("ROUTE OVERVIEW",D.accent)
            if(ImGui.beginTable("metrics",3,ImGuiTableFlags.SizingStretchSame)) {
                val metrics=listOf("Teleports" to "${state.route?.steps()?.size ?: 0}","Nodes explored" to shortNumber(state.route?.expanded()?.toLong() ?: 0),"Visibility rays" to shortNumber(state.route?.rays() ?: 0))
                metrics.forEach { (label,value) -> ImGui.tableNextColumn(); D.title(value); D.small(label) }
                ImGui.endTable()
            }
            D.line()
            if(state.route?.steps().isNullOrEmpty()) {
                ImGui.text("Your next route starts here")
                D.small("Set a destination, then calculate to see your route.")
                ImGui.dummy(0f,7*s)
                D.small("Only previously mapped terrain can be searched.")
            } else {
                D.small(state.route.status().toString().replace('_',' '),D.accent)
                ImGui.beginChild("landing-list",0f,72*s,false)
                state.route.steps().forEachIndexed { i,aim ->
                    val b=aim.target(); ImGui.text("${i+1}    ${b.x()} / ${b.y()} / ${b.z()}")
                }
                ImGui.endChild()
            }
        }
        ImGui.dummy(0f,4*s)
        D.small("Hold your Etherwarp item before starting a route.")
        if(!drawer) button("Travel settings",160f) { configure(engine) }
    }

    private fun shortNumber(value: Long) = when { value>=1_000_000 -> "%.1fm".format(value/1_000_000.0); value>=10_000 -> "%.1fk".format(value/1000.0); else -> value.toString() }
    private fun groupedSettings(): Map<String,List<ConfigHolder<*>>> {
        var section="General"
        return selected.configSettings.map { setting ->
            setting.section?.let { section=when(it) { "Mechanics" -> "General"; "Display" -> "Display"; "Guidance" -> "Run"; "Performance" -> "Advanced"; else -> it } }
            (if(setting.name.contains("Experimental",true))"Advanced" else section) to setting
        }.filter { (_,setting) -> setting.visibility() && (search.get().isBlank() || (setting.name+" "+description(setting)).contains(search.get(),true)) }.groupBy({it.first},{it.second})
    }

    private fun drawSettings() {
        D.title(if(selected===engine) "Etherwarp settings" else selected.name)
        ImGui.setCursorPos(ImGui.getWindowWidth()-46*s,12*s)
        iconButton("close-settings","close",26f) { drawer=false }
        ImGui.setCursorPos(20*s,50*s)
        D.small("Changes apply immediately. Close this panel to return.")
        D.line()
        val groups=groupedSettings()
        if(groups.isEmpty()) { ImGui.text("No matching settings"); D.small("Try another name or clear your search."); return }
        if(group !in groups) group=groups.keys.first()
        if(search.get().isBlank()) {
            ImGui.pushFont(CritImGuiBackend.small)
            val width=(ImGui.getContentRegionAvailX()/s - (groups.size-1)*6)/groups.size
            ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing,6*s,8*s)
            groups.keys.forEachIndexed { i,label ->
                if(i>0) ImGui.sameLine()
                val active=group==label
                if(active) ImGui.pushStyleColor(ImGuiCol.Button,D.color(66,53,93))
                if(ImGui.button(label,width*s,29*s)) group=label
                if(active) ImGui.popStyleColor()
            }
            ImGui.popStyleVar(); ImGui.popFont()
        } else D.small("SEARCH RESULTS",D.accent)
        ImGui.dummy(0f,5*s)
        if(lastSettingsSearch!=search.get()) { ImGui.setNextWindowScroll(0f,0f); lastSettingsSearch=search.get() }
        ImGui.beginChild("settings-scroll:${selected.jsonName}:$group",0f,-28*s,false)
        if(search.get().isBlank()) {
            D.small(group.uppercase(),D.muted)
            groups.getValue(group).forEach(::drawSetting)
        } else groups.forEach { (name,settings) -> D.small(name.uppercase()); settings.forEach(::drawSetting) }
        ImGui.endChild()
        D.small("Changes save with your NoammAddons config.")
    }

    private fun description(setting: ConfigHolder<*>) = setting.description?.takeIf { it.isNotBlank() } ?: when(setting.name) {
        "Maximum Etherwarp Range" -> "Limit the distance allowed for each teleport."
        "Include Half-height Targets" -> "Allow valid landing surfaces on slabs and half blocks."
        "Shape Targeting (Experimental)" -> "Aim using individual block shapes instead of full cells."
        "Surface Landing (Experimental)" -> "Use exact surface heights when evaluating landings."
        "Show World Route" -> "Draw the planned path in the world."
        "Show Aiming Marker" -> "Highlight the next point to aim at."
        "Show Yaw and Pitch" -> "Include precise aiming angles in the route display."
        "Show Route HUD" -> "Keep route progress visible while playing."
        "Enable Debug Visualization" -> "Display additional planner geometry for troubleshooting."
        "Route Color" -> "Choose the color used to draw your route."
        "Angle Precision" -> "Set the decimal precision of displayed aiming angles."
        "Automatic Route Progression" -> "Advance to the next waypoint after reaching a landing."
        "Predict Run Camera" -> "Show predicted landings while a speculative route runs."
        "Search Budget" -> "Set how much time a path search may use."
        "Maximum Search Nodes" -> "Limit how many landing candidates the search explores."
        "Snapshot Horizontal Radius" -> "Set the horizontal size of each terrain capture."
        "Snapshot Vertical Radius" -> "Set the vertical size of each terrain capture."
        "Aim Samples Per Edge" -> "Adjust the visibility sampling budget for each connection."
        else -> "Adjust ${setting.name.lowercase()} for this module."
    }

    @Suppress("UNCHECKED_CAST")
    private fun drawSetting(setting: ConfigHolder<*>) {
        ImGui.pushID(selected.jsonName+setting.jsonName)
        val desc=description(setting)
        val toggle=setting is ToggleSetting
        val wrap=ImGui.getContentRegionAvailX()-((if(toggle) 78 else 30)*s)
        ImGui.pushFont(CritImGuiBackend.small)
        val descHeight=ImGui.calcTextSize(desc,false,wrap).y
        ImGui.popFont()
        val titleHeight=ImGui.calcTextSize(setting.name,false,wrap).y
        val height=maxOf(if(toggle) 80f else 124f,(descHeight+titleHeight)/s+40+(if(toggle) 0 else 42)) + if(setting is KeybindSetting && captureBind===setting) 22f else 0f
        card("setting",height) {
            val startX=ImGui.getCursorScreenPosX(); val startY=ImGui.getCursorScreenPosY()
            val right=ImGui.getWindowPosX()+ImGui.getWindowWidth()-16*s
            ImGui.pushTextWrapPos(ImGui.getCursorPosX()+wrap)
            ImGui.text(setting.name)
            ImGui.pushFont(CritImGuiBackend.small)
            ImGui.pushStyleColor(ImGuiCol.Text,D.muted)
            ImGui.textWrapped(desc)
            ImGui.popStyleColor(); ImGui.popFont(); ImGui.popTextWrapPos()
            when(setting) {
                is ToggleSetting -> {
                    ImGui.setCursorScreenPos(right-36*s,startY+((height-32-20)/2)*s)
                    if(D.switch(selected.jsonName+setting.jsonName,setting.value)) setting.value=!setting.value
                }
                is SliderSetting<*> -> {
                    ImGui.setCursorScreenPos(startX,startY+(height-56)*s)
                    ImGui.setNextItemWidth(-1f)
                    val value=floatArrayOf(setting.value.toFloat())
                    val format=if(setting.step.toDouble()%1.0==0.0) "%.0f${setting.suffix.replace("%","%%")}" else "%.2f${setting.suffix.replace("%","%%")}"
                    ImGui.pushStyleVar(ImGuiStyleVar.FramePadding,5*s,4*s)
                    if(ImGui.sliderFloat("##value",value,setting.min.toFloat(),setting.max.toFloat(),format)) (setting as SliderSetting<Number>).value=setting.snapToStep(value[0].toDouble())
                    ImGui.popStyleVar()
                }
                is ColorSetting -> {
                    val c=setting.value; val value=floatArrayOf(c.red/255f,c.green/255f,c.blue/255f,c.alpha/255f)
                    ImGui.setNextItemWidth(-1f)
                    val changed=if(setting.withAlpha) ImGui.colorEdit4("##color",value) else ImGui.colorEdit3("##color",value)
                    if(changed) setting.value=Color(value[0].coerceIn(0f,1f),value[1].coerceIn(0f,1f),value[2].coerceIn(0f,1f),value[3].coerceIn(0f,1f))
                }
                is DropdownSetting -> { ImGui.setNextItemWidth(-1f); val i=ImInt(setting.value); if(ImGui.combo("##option",i,setting.options.toTypedArray())) setting.value=i.get() }
                is TextInputSetting -> {
                    val input = ImString(setting.value, maxOf(1024, setting.value.length + 1))
                    ImGui.setNextItemWidth(-1f)
                    if (ImGui.inputText("##text", input)) setting.value = input.get()
                }
                is ButtonSetting -> button("Open",110f) { setting.invoke() }
                is KeybindSetting -> {
                    button(if(captureBind===setting) "Press a key or click..." else setting.displayName(),width=240f) { captureBind=setting }
                    if(captureBind===setting) D.small("ESC cancels / Backspace clears")
                }
                else -> D.small("Available in /na")
            }
            if(ImGui.isItemHovered()) ImGui.setTooltip(desc)
        }
        ImGui.popID()
    }

    private fun drawModules() {
        D.title("Your modules")
        D.small("Configure the features included with Crit Addons.")
        ImGui.dummy(0f,12*s)
        val filtered=addonFeatures.filter { search.get().isBlank() || (it.name+" "+it.description).contains(search.get(),true)||it.configSettings.any {setting->setting.visibility()&&setting.name.contains(search.get(),true)} }
        if(filtered.isEmpty()) { ImGui.text("No modules found"); D.small("Try another search.") }
        filtered.forEach { owner ->
            ImGui.pushID(owner.jsonName)
            card("module",166f) {
                val x=ImGui.getCursorScreenPosX(); val y=ImGui.getCursorScreenPosY()
                ImGui.getWindowDrawList().addRectFilled(x,y,x+44*s,y+44*s,D.color(54,46,77),10*s)
                D.icon(if(owner===engine) "route" else if(owner===InteractiveDungeonMap) "modules" else "pulse",x+12*s,y+12*s,20*s,D.accent)
                ImGui.dummy(44*s,44*s); ImGui.sameLine(); ImGui.beginGroup()
                ImGui.text(owner.name); D.small(if(owner===engine || owner===DungeonAutoClear || owner===InteractiveDungeonMap || owner===RoomConnectivity || owner===DungeonBloodClear || owner===com.github.noamm9.untitled.features.impl.untitled.DungeonClearAll) "DUNGEONS" else "MOVEMENT"); ImGui.endGroup()
                ImGui.setCursorScreenPos(ImGui.getWindowPosX()+ImGui.getWindowWidth()-56*s,y+12*s)
                if(D.switch("module${owner.jsonName}",owner.enabled)) action { owner.toggle() }
                ImGui.setCursorPos(16*s,76*s); ImGui.pushTextWrapPos(ImGui.getWindowWidth()-20*s)
                ImGui.pushFont(CritImGuiBackend.small); ImGui.pushStyleColor(ImGuiCol.Text,D.muted)
                ImGui.textWrapped(if(owner===RoomConnectivity) RoomConnectivity.scanStatus() else owner.description.orEmpty()); ImGui.popStyleColor(); ImGui.popFont(); ImGui.popTextWrapPos()
                ImGui.setCursorPosY(118*s)
                button("Configure",120f) { configure(owner) }
                if(owner===engine) { ImGui.sameLine(); button("Open planner",130f) { navigate("Routes") } }
                if(owner===DungeonAutoClear) { ImGui.sameLine(); button("Open Auto Clear",150f) { navigate("Auto Clear") } }
                if(owner===InteractiveDungeonMap) { ImGui.sameLine(); button("Open map",130f) { InteractiveDungeonMap.open() } }
                if(owner===RoomConnectivity) {
                    ImGui.sameLine(); button("Scan room",120f) { RoomConnectivity.scanCurrent() }
                    ImGui.sameLine(); button("Heat map",120f) { RoomConnectivity.showHeatmap() }
                    ImGui.sameLine(); button("3D air map",120f) { RoomConnectivity.showAirHeatmap() }
                }
            }
            ImGui.popID()
        }
    }

    private fun toggleCard(id:String,title:String,description:String,value:Boolean,change:(Boolean)->Unit) {
        card(id,86f) {
            val x=ImGui.getCursorScreenPosX();val y=ImGui.getCursorScreenPosY()
            ImGui.pushTextWrapPos(ImGui.getWindowWidth()-78*s)
            ImGui.text(title);D.small(description);ImGui.popTextWrapPos()
            ImGui.setCursorScreenPos(ImGui.getWindowPosX()+ImGui.getWindowWidth()-56*s,y+5*s)
            if(D.switch(id,value))action {change(!value);ConfigManager.save()}
            if(ImGui.isItemHovered())ImGui.setTooltip(if(value)"On - click to disable"else "Off - click to enable")
        }
    }
    private fun automationSwitches() {
        val start=com.github.noamm9.untitled.features.impl.untitled.DungeonStartOpener
        val camp=com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp
        toggleCard("auto-blood-home","Auto-start dungeon clear","Start the selected clear mode when a dungeon begins.",start.autoBloodEnabled()){start.setAutoBlood(it)}
        val all=com.github.noamm9.untitled.features.impl.untitled.DungeonClearAll
        toggleCard("clear-all-mode","Clear All mode","Clear every normal and miniboss room. Disables Blood Camp.",all.enabled){if(all.enabled!=it)all.toggle()}
        toggleCard("auto-camp-home","Blood Camp after arrival","Automatically prepare and fight after reaching Blood.",camp.enabled){if(camp.enabled!=it)camp.toggle()}
    }
    private fun drawOverview() {
        D.title("What would you like to do?")
        D.small("Choose a task. Open settings only when you need to adjust it.")
        ImGui.dummy(0f,12*s)
        if(ImGui.beginTable("home-tasks",2,ImGuiTableFlags.SizingStretchSame)) {
            ImGui.tableNextColumn();card("home-travel",150f) {
                D.small("TRAVEL",D.accent);ImGui.text("Go to a room or block")
                D.small("Pick rooms on the map, or enter coordinates.")
                button("Open map",120f,true,true){InteractiveDungeonMap.open()}
                ImGui.sameLine();button("Coordinates",120f){navigate("Routes")}
            }
            ImGui.tableNextColumn();card("home-rush",150f) {
                D.small("BLOOD RUSH",D.accent);ImGui.text("Clear one room or rush to Blood")
                D.small("Start, stop, and manage automatic clearing.")
                button("Open Blood Rush",185f,true,true){navigate("Auto Clear")}
            }
            ImGui.tableNextRow();ImGui.tableNextColumn();card("home-camp",150f) {
                D.small("BLOOD CAMP",D.accent);ImGui.text("Prepare and fight Blood waves")
                D.small("Profile setup, validation, and equipment.")
                button("Open Blood Camp",185f){navigate("Blood Camp")}
            }
            ImGui.tableNextColumn();card("home-tests",150f) {
                D.small("GUIDED TESTING",D.accent);ImGui.text("Test travel without clearing")
                D.small("One shortcut sets up the travel-only test.")
                button("Start test setup",185f){navigate("Testing")}
            }
            ImGui.endTable()
        }
        D.line();D.small("AUTOMATION - YOUR SAVED SWITCHES",D.accent)
        automationSwitches()
    }
    private fun drawCamp() {
        val camp=com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp
        D.title("Blood Camp")
        D.small("Runs after Blood Rush arrives. Configure a recorded profile first.")
        ImGui.dummy(0f,12*s)
        toggleCard("camp-page-enabled","Enable Blood Camp","Prepare and fight automatically after Blood arrival.",camp.enabled){if(it!=camp.enabled)camp.toggle()}
        card("camp-current",130f) {
            D.small(if(camp.running())"RUNNING"else "CURRENT STATUS",D.accent)
            ImGui.textWrapped(camp.view().status)
            button("Stop Camp",125f,camp.running()){camp.stop()}
        }
        card("camp-setup",160f) {
            D.small("1. CHECK YOUR RECORDED PROFILE",D.accent)
            ImGui.textWrapped("Validate your saved pillar, gap, aim, and portal positions before a run.")
            button("Validate profile",150f,!camp.running()){camp.setup("validate")}
            ImGui.sameLine();button("Preview positions",155f){camp.setup("preview")}
            ImGui.sameLine();button("Inspect profile",140f){camp.setup("inspect")}
        }
        card("camp-gear",130f) {
            D.small("2. EQUIPMENT & OPTIONS",D.accent)
            D.small("Choose loadout slots and adjust Camp behavior.")
            button("LCM / RCM slots",155f){configure(com.github.noamm9.untitled.features.impl.untitled.CritLoadouts)}
            ImGui.sameLine();button("Camp settings",145f){configure(camp)}
        }
    }
    private fun drawTesting() {
        D.title("Travel-only test")
        D.small("Follow these steps in order. Settings can be restored afterward.")
        ImGui.dummy(0f,12*s)
        card("test-build",100f) {
            D.small("1. VERIFY YOUR BUILD",D.accent)
            ImGui.text("Loaded: ${com.github.noamm9.untitled.autoclear.AutomationJournal.buildId()}")
            D.small("Restart Minecraft after installing an update.")
        }
        card("test-prepare",150f) {
            D.small("2. PREPARE TRAVEL ONLY",D.accent)
            ImGui.textWrapped("Stops active automation, turns off auto-start Blood Rush, and disables Blood Camp. Other settings stay as they are.")
            button("Prepare travel test",185f,true,true){CritMenuWorkflow.prepareTravel();notice="Travel test ready: automatic Blood Rush and Camp are off."}
            ImGui.sameLine();button("Restore my switches",185f,CritMenuWorkflow.canRestore()){CritMenuWorkflow.restore();notice="Previous automation switches restored."}
        }
        card("test-travel",140f) {
            D.small("3. MAKE THREE TRIPS",D.accent)
            ImGui.textWrapped("In a dungeon, left-click cleared rooms on the map. Use normal left-click for travel only.")
            button("Open map",145f,NoammAddons.mc.level!=null,true){InteractiveDungeonMap.open()}
        }
        card("test-report",130f) {
            D.small("4. REPORT WHAT HAPPENED",D.accent)
            ImGui.textWrapped("Tell Codex: travel test done, whether it kicked, and whether movement stalled. Logs are saved locally.")
            button("Print packet report",190f){com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics.report();notice="Packet report printed to chat and logs."}
        }
    }

    private fun drawAutoClear() {
        val state=DungeonAutoClear.view()
        val blood=DungeonBloodClear.view()
        val camp=com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp
        D.title("Blood Rush & room clear")
        D.small("Start one task below. Automatic-start controls are always visible.")
        automationSwitches()
        ImGui.dummy(0f,12*s)
        card("clear-controls",270f) {
            D.small("CURRENT SESSION",D.accent)
            ImGui.text(if(blood.running)if(blood.allRooms)"Clear All"else"Clear to Blood" else state.room ?: "Start inside a mapped dungeon room")
            ImGui.pushFont(CritImGuiBackend.small); ImGui.textWrapped(if(blood.running)blood.status else state.status); ImGui.popFont()
            ImGui.dummy(0f,6*s)
            button("Start room clear",160f,!blood.running && !state.running && NoammAddons.mc.level!=null,true) { NoammAddons.mc.gui.setScreen(null); DungeonAutoClear.start() }
            ImGui.sameLine(); button("Stop",90f,state.running||blood.running||camp.running()) {if(camp.running())camp.stop()else if(blood.running)DungeonBloodClear.stop()else DungeonAutoClear.stop()}
            ImGui.dummy(0f,4*s)
            button("Clear to Blood",160f,!blood.running && !state.running && NoammAddons.mc.level!=null) {NoammAddons.mc.gui.setScreen(null);DungeonBloodClear.start()}
            ImGui.sameLine();button("Clear All",160f,!blood.running&&!state.running&&NoammAddons.mc.level!=null) {NoammAddons.mc.gui.setScreen(null);com.github.noamm9.untitled.features.impl.untitled.DungeonClearAll.start()}
            if(blood.allRooms){val progress=DungeonBloodClear.clearAllProgress();D.small("${progress.first} / ${progress.second} identified combat rooms cleared") }
        }
        val timingLines=DungeonBloodClear.timingLines()
        if(timingLines.isNotEmpty())card("blood-run-splits",(timingLines.size*21+85).toFloat()) {
            D.small("BLOOD RUSH RUN SPLITS",D.accent)
            timingLines.forEach { ImGui.text(it) }
            ImGui.textWrapped("Exclusive wall time in ms. * = active split. Failed Route receives time spent on rejected route attempts.")
            DungeonBloodClear.lastRouteFailure().takeIf {it.isNotEmpty()}?.let {ImGui.textWrapped("Last route failure: $it")}
        }
        card("blood-camp",135f) {
            D.small("BLOOD CAMP",D.accent)
            ImGui.pushFont(CritImGuiBackend.small);ImGui.textWrapped(camp.view().status);ImGui.popFont()
            button("Open Blood Camp",155f) {navigate("Blood Camp")}
            ImGui.sameLine();button("LCM / RCM slots",145f) {configure(com.github.noamm9.untitled.features.impl.untitled.CritLoadouts)}
        }
        card("clear-target",165f) {
            D.small("TARGETING",D.accent)
            ImGui.text(state.target ?: "No active target")
            D.small("${state.remaining} loaded targets  /  ${state.attacks} attacks sent")
            D.line()
            ImGui.pushFont(CritImGuiBackend.small)
            ImGui.textWrapped("Ordinary starred mobs: approach within 5 blocks, then cast Wither Impact. Minibosses: maintain the configured standoff and fire mage beams.")
            ImGui.popFont()
        }
        card("clear-equipment",155f) {
            D.small("HOTBAR EQUIPMENT",D.accent)
            ImGui.text("Wither Blade  /  Dark Claymore  /  Etherwarp item")
            ImGui.pushFont(CritImGuiBackend.small)
            ImGui.textWrapped("Weapons are selected automatically. Start as Mage. Blood Rush pauses for menus/manual input and retries failed room tasks. Use Stop all to cancel.")
            ImGui.popFont()
        }
        if(!drawer) button("Combat settings",160f) { configure(DungeonAutoClear) }
    }

    private fun drawDiagnostics() {
        val state=engine.menuState(); val route=state.route
        D.title("Planner diagnostics")
        D.small("Inspect the current route and terrain search.")
        ImGui.dummy(0f,12*s)
        card("planner-report",200f) {
            D.small("SEARCH RESULT",D.accent)
            ImGui.text(route?.status()?.toString()?.replace('_',' ') ?: "Not calculated")
            D.small("${route?.expanded() ?: 0} nodes explored  /  ${route?.rays() ?: 0} visibility rays")
            ImGui.text("Route progress: ${state.step} / ${route?.steps()?.size ?: 0}")
            ImGui.pushFont(CritImGuiBackend.small); ImGui.textWrapped(route?.detail() ?: "Calculate a route to inspect its details."); ImGui.popFont()
        }
        button("Print route",125f,route!=null) { engine.printRoute(); notice="Route printed to chat." }
        ImGui.sameLine(); button("Map report",125f) { engine.printMap(); notice="Map report printed to chat." }
        ImGui.sameLine(); button("Packet report",140f) { com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics.report(); notice="Packet report printed to chat." }
        D.line(); D.small("LANDING BLOCKS",D.accent)
        route?.steps()?.forEachIndexed { i,aim -> val b=aim.target(); ImGui.text("${i+1}     ${b.x()} / ${b.y()} / ${b.z()}") }
    }

    /** Explicit development-preview pages; inactive unless the existing preview JVM flag is enabled. */
    fun previewPage(value: String) {
        check(java.lang.Boolean.getBoolean("crits.menuPreview"))
        val parts=value.split(':'); navigate(parts[0]); if(parts[0]=="Modules") configure(engine)
        parts.getOrNull(1)?.let { group=it }
    }
    override fun extractRenderState(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        g.fill(0,0,width,height,0x99060910.toInt())
        CritImGuiBackend.failureMessage?.chunked(70)?.forEachIndexed { i,line -> g.text(NoammAddons.mc.font,line,12,24+i*12,-1,false) }
    }
    override fun init() { super.init(); CritImGuiBackend.input { backend,window -> backend.windowFocusCallback(window,true) } }
    override fun mouseClicked(event: MouseButtonEvent,isDoubleClick: Boolean): Boolean {
        captureBind?.let { it.value=event.button(); it.isMouse=true; it.scanCode=0; captureBind=null; return true }
        CritImGuiBackend.input { backend,window -> backend.mouseButtonCallback(window,event.button(),GLFW.GLFW_PRESS,event.modifiers()) }; return true
    }
    override fun mouseReleased(event: MouseButtonEvent): Boolean { CritImGuiBackend.input { backend,window -> backend.mouseButtonCallback(window,event.button(),GLFW.GLFW_RELEASE,event.modifiers()) }; return true }
    override fun mouseScrolled(mx: Double,my: Double,h: Double,v: Double): Boolean { CritImGuiBackend.input { backend,window -> backend.scrollCallback(window,h,v) }; return true }
    override fun keyPressed(event: KeyEvent): Boolean {
        captureBind?.let {
            if(event.key!=GLFW.GLFW_KEY_ESCAPE) { it.value=if(event.key==GLFW.GLFW_KEY_BACKSPACE || event.key==GLFW.GLFW_KEY_DELETE) -1 else event.key; it.isMouse=false; it.scanCode=event.scancode }
            captureBind=null; return true
        }
        if(event.key==GLFW.GLFW_KEY_ESCAPE) { onClose(); return true }
        CritImGuiBackend.input { backend,window -> backend.keyCallback(window,event.key,event.scancode,GLFW.GLFW_PRESS,event.modifiers) }; return true
    }
    override fun keyReleased(event: KeyEvent): Boolean { CritImGuiBackend.input { backend,window -> backend.keyCallback(window,event.key,event.scancode,GLFW.GLFW_RELEASE,event.modifiers) }; return true }
    override fun charTyped(event: CharacterEvent): Boolean { CritImGuiBackend.input { backend,window -> backend.charCallback(window,event.codepoint) }; return true }
    override fun isPauseScreen()=false
    override fun onClose() { NoammAddons.mc.gui.setScreen(null) }
    override fun removed() { captureBind=null; CritImGuiBackend.releaseInput(); ConfigManager.save(); super.removed() }
}
