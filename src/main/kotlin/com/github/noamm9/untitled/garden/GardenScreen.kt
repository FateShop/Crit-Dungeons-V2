package com.github.noamm9.untitled.garden

import com.github.noamm9.untitled.features.impl.garden.GardenAssistant as Assistant
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.Util
import java.net.URI

class GardenScreen(private val tab:Int,private val preview:Progress?=null):Screen(Component.literal("Garden")) {
    private var page=0
    private var island=0
    private var onlyMissing=false
    private var showMaxed=false
    private val clicks=mutableListOf<(Int,Int,Int)->Boolean>()
    private var hint=""
    private var hover=""
    private lateinit var canvas:GuiGraphicsExtractor
    private var mx=0
    private var my=0
    private val mint=0xff80ecbd.toInt()
    private val light=0xffecf6ff.toInt()
    private val gold=0xffffce79.toInt()
    private fun text(x:Int,y:Int,value:String,color:Int=light,limit:Int=width-x-7) {
        canvas.text(font,font.plainSubstrByWidth(value,limit.coerceAtLeast(0)),x,y,color,false)
    }
    private fun button(x:Int,y:Int,w:Int,title:String,tip:String=title,action:(Int)->Unit) {
        val active=mx in x until x+w && my in y until y+14
        canvas.fill(x,y,x+w,y+14,if(active) 0xff295869.toInt() else 0xff1b3345.toInt())
        text(x+4,y+3,title,if(active) mint else light,w-6)
        if(active) hover=tip
        clicks.add { a,b,k -> if(a in x until x+w && b in y until y+14) { action(k);true } else false }
    }
    override fun mouseClicked(event:MouseButtonEvent,isDoubleClick:Boolean):Boolean =
        clicks.toList().any { it(event.x().toInt(),event.y().toInt(),event.button()) }
    override fun isPauseScreen()=false
    override fun extractRenderState(g:GuiGraphicsExtractor,mouseX:Int,mouseY:Int,a:Float) {
        canvas=g; mx=mouseX; my=mouseY; clicks.clear(); hover="";hint=""
        g.fill(0,0,width,height,0xfa091724.toInt())
        text(9,8,"GARDEN   /   "+listOf("Visitors","Greenhouse","Next Upgrade")[tab],mint)
        val p=preview ?: Assistant.progress
        if(p==null) {
            text(10,32,Assistant.message,gold)
            text(10,50,"Enable Garden Assistant, then run /profileid in SkyBlock.")
            text(10,65,"Reconfirm after a world change. Unconfirmed data is never merged.")
            return
        }
        text(width-104,8,if(preview!=null) "Preview" else Assistant.message)
        when(tab) { 0->visitors(p); 1->plants(p); else->upgradesPanel(p) }
        val info=hover.ifBlank { hint }
        font.split(Component.literal(info),width-20).take(3).forEachIndexed { i,line ->
            g.text(font,line,10,height-32+i*10,gold,false)
        }
    }
    private fun save() { if(preview==null) Assistant.save() }
    private fun pager(count:Int,rows:Int) {
        val last=(count-1).coerceAtLeast(0)/rows
        page=page.coerceIn(0,last)
        button(9,height-51,26,"<"){ page=(page-1).coerceAtLeast(0) }
        button(38,height-51,26,">"){ page=(page+1).coerceAtMost(last) }
        text(72,height-48,"Page "+(page+1)+" / "+(last+1))
    }
    private fun visitors(p:Progress) {
        val islands=catalog.visitors.map { it.island }.distinct().sorted()
        val key=islands[island]
        val list=catalog.visitors.filter { it.island==key }.sortedWith(compareBy({
            when(p.visitors[it.name]) { Status.LOCKED->0; null,Status.UNKNOWN->1;Status.NEVER_ACCEPTED->2;else->3 }
        },{ it.name }))
        button(9,24,112,"< $key >","Left / right click changes island") { island=(island+if(it==1) -1 else 1).mod(islands.size);page=0 }
        button(125,24,97,"Garden level "+p.gardenLevel,"Set your level. Left +, right −. 0 means unknown.") {
            p.gardenLevel=(p.gardenLevel+if(it==1) -1 else 1).coerceIn(0,15);save()
        }
        val locked=list.count { p.visitors[it.name]==Status.LOCKED }
        val unknown=list.count { it.name !in p.visitors }
        text(10,44,if(locked+unknown==0) "All island unlocks confirmed" else "$locked locked · $unknown unscanned · "+(list.size-locked-unknown)+" unlocked",mint)
        val rows=((height-112)/15).coerceAtLeast(1)
        pager(list.size,rows)
        hint="Open every Visitor's Logbook page. Hover for prerequisites, click for the NPC source."
        list.drop(page*rows).take(rows).forEachIndexed { i,v ->
            val state=p.visitors[v.name]?:Status.UNKNOWN
            val place=v.location+" · "+(v.pos?.joinToString(" ") ?: "No fixed pin")
            val action=when(state) {
                Status.NEVER_ACCEPTED->"Unlocked · accept an offer when they visit"
                Status.ACCEPTED->"Offer accepted"
                Status.UNLOCKED->"Unlocked · acceptance unconfirmed"
                else->v.requirement.ifBlank { "No listed prerequisite · verify in logbook" }
            }
            button(9,58+15*i,width-18,v.name+"   "+state.name.replace('_',' ')+"   "+action,v.name+" · "+place+" · "+action) {
                Util.getPlatform().openUri(URI.create(v.source))
            }
        }
    }
    private fun plants(p:Progress) {
        button(9,23,92,if(p.best)"Personal best" else "Mutations"){p.best=!p.best;save()}
        button(104,23,52,"Plot "+p.plot){p.plot=p.plot%3+1;save()}
        button(159,23,133,if(p.best)"Other types "+p.otherCrops else if(onlyMissing)"Missing only" else "All recipes",
            if(p.best)"Distinct extra crops on other plots, excluding types here. Left +, right −." else "Only confirmed undiscovered mutations") {
            if(p.best) p.otherCrops=(p.otherCrops+if(it==1)-1 else 1).coerceIn(0,10)
            else { onlyMissing=!onlyMissing; if(onlyMissing) catalog.mutations.firstOrNull { p.discoveries[it.name]==false }?.let { p.selected=it.name } }
            save()
        }
        val choices=if(p.best)crops else catalog.mutations.map { it.name }.filter { !onlyMissing || p.discoveries[it]==false }
        val selected=if(p.best)p.crop else p.selected
        if(choices.isEmpty()) { text(10,49,"No confirmed missing recipes. Scan the mutation menu.");return }
        button(9,40,153,"< $selected >","Left next, right previous") {
            val next=choices[(choices.indexOf(selected)+if(it==1)-1 else 1).mod(choices.size)]
            if(p.best)p.crop=next else p.selected=next
            save()
        }
        text(170,43,if(p.best)"Yield estimate" else when(p.discoveries[selected]){true->"Discovered";false->"Missing";null->"Unscanned"},mint)
        val layout=Assistant.plan(p)
        val size=minOf((height-97)/10,(width-145)/10,25).coerceAtLeast(6)
        val kinds=layout.cells.distinct()
        layout.cells.forEachIndexed { i,kind ->
            val x=9+i%10*size;val y=58+i/10*size
            val color=when(kind) { TARGET->0xff256773.toInt();BLOCKED->0xff603744.toInt();FREE->0xff222b36.toInt();else->java.awt.Color.getHSBColor((kind.hashCode() and 255)/256f,.6f,.57f).rgb }
            canvas.fill(x,y,x+size-1,y+size-1,color)
            val tag=when(kind){ TARGET->"+"; BLOCKED->"X"; FREE->"-";else->(kinds.indexOf(kind)+1).toString() }
            if(size>=10) text(x+2,y+size/2-4,tag)
            if(mx in x until x+size && my in y until y+size) hover="Row "+(i/10+1)+" · Col "+(i%10+1)+" · "+kind+" · click to toggle locked soil"
            clicks.add { a,b,_ -> if(a in x until x+size && b in y until y+size) {
                val locked=p.blocked.getOrPut(p.plot){mutableSetOf()}
                if(!locked.add(i)) locked.remove(i)
                save();true
            } else false }
        }
        val left=17+10*size
        text(left,59,"North ↑   East →",mint)
        kinds.forEachIndexed { index,kind ->
            val key=when(kind){TARGET->"+";BLOCKED->"X";FREE->"-";else->(index+1).toString()}
            text(left,72+index*10,key+" "+kind+" ×"+layout.cells.count { it==kind })
        }
        text(left,height-48,if(p.anchors[p.plot]!=null)"Anchor saved" else if(p.plot !in p.openPlots)"Unlock unverified" else "Anchor unset",gold)
        hint=layout.note+if(p.blueprint) "" else " · Garden 7 + Carpenter blueprint"
    }
    private fun upgradesPanel(p:Progress) {
        val goal=Assistant.goalIndex()
        text(9,23,goals[goal]+" · "+if(Assistant.maxOnly())"Max Upgrades Only" else "Next level",mint)
        button(9,36,97,"Refresh prices"){ Market.refresh() }
        button(109,36,108,"Elite SkyBlockers","Open Elite SkyBlockers · Bazaar data provider"){ Util.getPlatform().openUri(URI.create("https://eliteskyblock.com/")) }
        text(9,55,Market.status,gold)
        val items=upgrades(p,goal,Assistant.maxOnly(),Market.prices).toMutableList()
        if(showMaxed) {
            val supported=upgrades(Progress(),goal,false,emptyMap())
            for(entry in supported) if(items.none { it.chain.name==entry.chain.name }) {
                items+=entry.copy(level=p.levels[entry.chain.name],action="Maxed · right click to correct")
            }
        }
        val rows=((height-125)/29).coerceAtLeast(1)
        pager(items.size,rows)
        button(width-110,height-51,102,if(showMaxed)"Hide maxed" else "Edit maxed","Show completed chains for correction") {
            showMaxed=!showMaxed
        }
        if(items.isEmpty()) text(10,75,"All supported chains maxed")
        items.drop(page*rows).take(rows).forEachIndexed { i,u ->
            val y=69+i*29
            val name=u.chain.name
            button(9,y,114,name+" "+(u.level?.toString()?:"?"),"Confirm current level. Left +, right −. First click sets 0.") {
                p.levels[name]=u.level?.let { l->(l+if(it==1)-1 else 1).coerceIn(0,u.chain.thresholds.lastIndex) }?:0
                save()
            }
            if(u.action==null) button(126,y,72,"Spare "+(p.invested[name]?:0),"Owned unspent shards only. Left +, right −.") {
                p.invested[name]=((p.invested[name]?:0)+if(it==1)-1 else 1).coerceIn(0,96);save()
            }
            text(if(u.action==null)201 else 126,y+3,if(name=="Pesthunter") "Pest cost only" else u.cost?.let { "%,d coins".format(it) }?:if(u.level==null)"Level unknown" else "Price missing/stale",gold)
            text(10,y+16,u.action ?: if(u.level==null)"Scan Attributes or confirm level" else "Buy "+u.need+" shards → Lv "+u.target+" · "+u.gain+" "+u.chain.unit)
        }
        hint="Left/right adjusts level. Confirm actual equipment and requirements. Unknown prices sort last."
    }
}
