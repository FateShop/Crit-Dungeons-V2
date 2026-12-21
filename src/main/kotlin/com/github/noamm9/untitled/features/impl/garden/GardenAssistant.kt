package com.github.noamm9.untitled.features.impl.garden

import com.github.noamm9.config.types.*
import com.github.noamm9.event.impl.*
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.garden.*
import com.github.noamm9.utils.GuiUtils
import com.github.noamm9.utils.items.ItemUtils.lore
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.render.world.Render3D.renderBlock
import com.github.noamm9.utils.render.world.Render3D.renderLine
import com.github.noamm9.utils.render.world.Render3D.renderString
import com.google.gson.Gson
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import java.awt.Color
import com.github.noamm9.utils.render.Render2D.drawString
import com.github.noamm9.utils.render.RenderHelper.width
import java.nio.file.Files
import java.nio.file.StandardCopyOption.*

object GardenAssistant : Feature(
    name="Garden Assistant", description="Open the logbook, plan planting and compare attribute upgrades.",
    toggled=true, jsonName="crits_garden_assistant"
) {
    private val visitors by ButtonSetting("Visitor guide") { open(0) }.section("Visitors")
    private val pins by ToggleSetting("Island waypoints",true)
    private val line by ToggleSetting("Nearest visitor line",true)
    private val unknown by ToggleSetting("Include unscanned NPCs",false)
    private val greenhouse by ButtonSetting("Planting planner") { open(1) }.section("Greenhouse")
    private val overlay by ToggleSetting("Planting overlay",false)
    private val labels by ToggleSetting("Plant names",true)
    private val anchor by ButtonSetting("Set northwest soil under feet") {
        val pos=mc.player?.blockPosition()?.below() ?: return@ButtonSetting
        if(LocationUtils.world?.name=="Garden") progress?.let {
            it.anchors[it.plot]=listOf(pos.x,pos.y,pos.z)
            save()
        }
    }
    private val upgrade by ButtonSetting("Next Upgrade") { open(2) }.section("Upgrades")
    private val goal by DropdownSetting("Goal",0,goals)
    private val max by ToggleSetting("Max Upgrades Only",false)
    private val hud by ToggleSetting("Garden text HUD",false).section("HUD")
    private val size by SliderSetting("Text size",85,50,150,5," %")
    private var scan=BookScan()
    private var rows=emptyList<String>()
    private fun book(title:String)=title.contains("visitor",true) && title.contains("logbook",true)
    private val panel=hudElement(name="Garden Overview",centered={false}) { ctx:net.minecraft.client.gui.GuiGraphicsExtractor, example:Boolean ->
        val lines=when {
            example -> listOf("Here Garden · Next Hub","Locked + ? unscanned","Hub 3+2?  Park 1","Farming Fortune · Next level","Earthworm → 3 · 12,000c")
            !hud.value || !LocationUtils.inSkyblock || mc.gui.screen()!=null -> emptyList()
            progress==null -> listOf(message)
            else -> rows
        }
        val factor=size.value.toFloat()/100f
        val pose=ctx.pose()
        pose.pushMatrix()
        pose.scale(factor,factor)
        lines.forEachIndexed { i,row -> ctx.drawString(row,0,i*11,if(i==0 || row.startsWith(goals[goalIndex()])) Color(128,236,189) else Color.WHITE) }
        pose.popMatrix()
        (lines.maxOfOrNull { it.width() } ?: 0)*factor to lines.size*11*factor
    } defaults { x=8f;y=32f;scale=1f }
    fun goalIndex()=goal.value
    fun maxOnly()=max.value
    private val gson=Gson()
    private val directory=FabricLoader.getInstance().configDir.resolve("crits-addons/garden")
    private var identity:String?=null
    var progress:Progress?=null
        private set
    private var ticks=0
    private var profile:String?=null
    private var pending=Progress()
    var message="Waiting for profile · use /profileid"
        private set
    private var cached:Layout?=null
    fun plan(p:Progress):Layout {
        cached?.let { return it }
        val blocked=p.blocked[p.plot].orEmpty()
        return (if(p.best) bestPlan(p.crop,blocked,p.otherCrops)
            else mutationPlan(catalog.mutations.first { it.name==p.selected },blocked)).also { cached=it }
    }
    private fun open(tab:Int) { GuiUtils.setScreen(GardenScreen(tab)) }
    private fun switch(id:String?) {
        if(identity==id) return
        if(identity!=null) scan=BookScan()
        rows=emptyList()
        identity=id
        progress=null
        cached=null
        message="Waiting for profile · use /profileid"
        if(id==null) return
        val path=directory.resolve("$id.json")
        runCatching {
            progress=if(Files.exists(path)) requireNotNull(gson.fromJson(Files.readString(path),Progress::class.java)) else Progress()
            message="Profile "+id.substringAfter('_').take(8)
            progress?.let { data ->
                pending.visitors.forEach { (name,state) ->
                    if((data.visitors[name]?:Status.UNKNOWN)<state) data.visitors[name]=state
                }
                pending.discoveries.forEach { (name,state)-> if(data.discoveries[name]!=true) data.discoveries[name]=state }
                data.levels.putAll(pending.levels)
                data.openPlots.addAll(pending.openPlots)
                data.blueprint=data.blueprint || pending.blueprint
                pending=Progress()
                save()
            }
        }.onFailure { message="Unreadable Garden profile · file preserved" }
    }
    fun save() {
        cached=null
        val id=identity ?: return
        val p=progress ?: return
        runCatching {
            Files.createDirectories(directory)
            val temp=Files.createTempFile(directory,"garden",".tmp")
            try {
                Files.writeString(temp,gson.toJson(p))
                try { Files.move(temp,directory.resolve("$id.json"),ATOMIC_MOVE,REPLACE_EXISTING) }
                catch (_:java.nio.file.AtomicMoveNotSupportedException) { Files.move(temp,directory.resolve("$id.json"),REPLACE_EXISTING) }
            } finally { Files.deleteIfExists(temp) }
        }.onFailure { message="Save failed · check config directory" }
    }
    private fun clean(s:String)=s.replace(Regex("§."),"").trim()
    override fun init() {
        register<WorldChangeEvent> { scan=BookScan(); profile=null; pending=Progress(); switch(null) }
        register<ChatMessageEvent> {
            val text=event.unformattedText.trim()
            Regex("""Profile ID: ([\w-]+)""").matchEntire(text)?.let { profile=it.groupValues[1]; switch(null) }
            if(text.startsWith("You are playing on profile:") || text.startsWith("You switched to profile")) {
                profile=null
                pending=Progress()
                switch(null)
            }
            val name=Regex("""(?:You have unlocked|You unlocked) (.+?) as a (?:Garden )?[Vv]isitor[!.]?""").matchEntire(text)?.groupValues?.get(1)
            if(name!=null && catalog.visitors.any { it.name==name }) progress?.let { p ->
                if(p.visitors[name] in listOf(null,Status.LOCKED,Status.UNKNOWN)) { p.visitors[name]=Status.UNLOCKED; save() }
            }
        }
        register<ScreenEvent.PostRender> {
            val screen=event.screen
            if(!LocationUtils.inSkyblock || !book(screen.title.string)) return@register
            val ctx=event.context
            val line=scan.summary(progress ?: pending)
            val scale=minOf(1f,(screen.width-6f)/mc.font.width(line),((screen.height-222)/20f).coerceAtLeast(.5f))
            val pose=ctx.pose()
            pose.pushMatrix()
            pose.scale(scale,scale)
            ctx.text(mc.font,line,3,1,0xff80ecbd.toInt(),true)
            pose.popMatrix()
        }
        register<TickEvent.End> {
            val player=mc.player
            if(player==null || !LocationUtils.inSkyblock) { switch(null); return@register }
            profile?.let { switch(player.uuid.toString()+"_"+it) }
            val p=progress ?: pending
            if(++ticks%3!=0) return@register
            if(ticks%60==0) {
                var updated=false
                val slots=net.minecraft.world.entity.EquipmentSlot.entries
                for((index,key) in listOf("HEAD","CHEST","LEGS","FEET").withIndex()) {
                    val stack=player.getItemBySlot(slots.first { it.name==key })
                    if(!stack.isEmpty && p.scanArmor(pieces[index],stack.lore.map(::clean))) updated=true
                }
                if(updated) save()
            }
            if(hud.value && progress!=null && ticks%12==0)
                rows=gardenLines(p,LocationUtils.world?.name ?: "?",goalIndex(),maxOnly()) { relevant(it,p) }
            val screen=mc.gui.screen() ?: return@register
            val title=clean(screen.title.string)
            if(!Regex("visitor|desk|greenhouse|mutat|analy|attribute|shard",RegexOption.IGNORE_CASE).containsMatchIn(title)) return@register
            var changed=false
            val visible=mutableSetOf<String>()
            for(slot in player.containerMenu.slots) {
                if(slot.container===player.inventory || slot.item.isEmpty) continue
                val name=clean(slot.item.hoverName.string)
                if(book(title)) bookVisitor(slotLabel(name))?.let { visible.add(it.name) }
                if(p.scan(title,name,slot.item.lore.map(::clean))) changed=true
            }
            if(book(title)) scan.record(title,visible)
            if(changed && progress!=null) save()
        }
        register<RenderWorldEvent> {
            val p=progress ?: return@register
            val player=mc.player ?: return@register
            val island=LocationUtils.world?.name ?: return@register
            val camera=mc.gameRenderer.mainCamera()
            val ctx=event.ctx
            var nearest:Vec3?=null
            var distance=Double.MAX_VALUE
            for(v in catalog.visitors) {
                val xyz=v.pos ?: continue
                if(v.island!=island || !relevant(v,p)) continue
                val pos=Vec3(xyz[0],xyz[1]+1.0,xyz[2])
                val d=pos.distanceTo(player.position())
                if(d<distance) { nearest=pos; distance=d }
                if(pins.value) ctx.renderString(v.name+" · "+d.toInt()+"m",pos.add(0.0,1.3,0.0),Color.YELLOW,.85f)
            }
            if(line.value && nearest!=null) {
                val forward=camera.forwardVector()
                val up=camera.upVector()
                val lower=kotlin.math.tan(Math.toRadians(camera.fov.toDouble()/2))*.96
                val origin=camera.position().add(forward.x()-lower*up.x(),forward.y()-lower*up.y(),forward.z()-lower*up.z())
                ctx.renderLine(origin,nearest,Color.YELLOW,2)
            }
            if(island!="Garden" || !overlay.value) return@register
            val a=p.anchors[p.plot] ?: return@register
            plan(p).cells.forEachIndexed { i,kind ->
                if(kind==FREE || kind==BLOCKED) return@forEachIndexed
                val block=BlockPos(a[0]+i%10,a[1],a[2]+i/10)
                val color=if(kind==TARGET) Color.CYAN else Color.getHSBColor((kind.hashCode() and 255)/256f,.55f,1f)
                ctx.renderBlock(block,color,fill=false)
                if(labels.value) ctx.renderString(kind,Vec3.atCenterOf(block).add(0.0,.75,0.0),color,.35f)
            }
        }
    }
    private fun relevant(v:Visitor,p:Progress):Boolean {
        val status=p.visitors[v.name] ?: Status.UNKNOWN
        val level=Regex("""Garden [IVX]+ \((\d+)\)""").find(v.requirement)?.groupValues?.get(1)?.toIntOrNull()
        return (status==Status.LOCKED || unknown.value && status==Status.UNKNOWN) &&
            (p.gardenLevel==0 || level==null || p.gardenLevel>=level) && v.requirement.isNotBlank()
    }
}
