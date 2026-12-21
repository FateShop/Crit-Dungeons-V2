package com.github.noamm9.untitled.ui

import com.github.noamm9.untitled.features.impl.untitled.TaskStatusHud
import com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import imgui.ImGui
import imgui.flag.ImGuiCol
import imgui.flag.ImGuiCond
import imgui.flag.ImGuiStyleVar
import imgui.flag.ImGuiWindowFlags

/** Presents controller state only. No scheduler, actions, packet sends or input capture. */
object TaskStatusOverlay {
    private data class Row(val title:String,val detail:String,val percent:Int?=null,val observed:Boolean=false)
    private var lastOwner=""
    private val formatting=Regex("§.")
    var preview=false
        set(value){field=value&&java.lang.Boolean.getBoolean("crits.menuPreview")}
    private fun rows():List<Row> {
        val opener=com.github.noamm9.untitled.features.impl.untitled.DungeonStartOpener
        if(opener.running())return listOf(Row("Dungeon start",opener.status))
        val camp=com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp.view()
        if(camp.running)return listOf(Row("Blood Camp: ${camp.phase.lowercase().replace('_',' ')}",camp.status))
        if(preview)return listOf(Row("Clearing Grass Ruin","Observed mobs · waiting for room confirmation",18,true),
            Row("Find path to Wither doorway","Starts after this room is confirmed clear",0),Row("Open Wither doorway","Then enter and clear the next room",0))
        if(com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.active())return listOf(Row("Retreat and heal",com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.status),Row("Resume paused task","After health recovers",0))
        if(com.github.noamm9.untitled.autoclear.InventoryTools.busy())return listOf(Row("Recover bound tool",com.github.noamm9.untitled.autoclear.InventoryTools.status),Row("Resume current task","After the server confirms the swap",0))
        val clear=DungeonAutoClear.view();val blood=DungeonBloodClear.view();val travel=DungeonRoomTravel.view();val path=EtherwarpPathFinder.menuState()
        val upcoming=when {
            clear.running -> listOf(Row("Resume clearing ${clear.room ?: "room"}","After movement is server-confirmed",0))
            blood.running -> listOf(Row(if(blood.phase in setOf("Planning","Moving","Door","WaitDoor"))"Open next doorway" else "Clear ${blood.nextRoom ?: "next room"}","After the current task completes",0))
            travel.running&&travel.clearOnArrival -> listOf(Row("Clear ${travel.room ?: "destination"}","After arrival is server-confirmed",0))
            else -> emptyList()
        }
        if(path.running||path.planning) {
            lastOwner=if(blood.running)"blood"else if(clear.running)"clear"else if(travel.running)"map"else "path"
            val destination=when {clear.running->clear.target ?: clear.room;travel.running->travel.room;blood.running->blood.nextRoom ?: "doorway";else->path.target?.let {"${it.x()}, ${it.y()}, ${it.z()}"}} ?: "target"
            if(path.planning)return listOf(Row("Finding path to $destination",path.status))+listOf(Row("Run calculated route","Awaiting a validated path",0))+upcoming.take(1)
            val total=path.route?.steps()?.size ?: 0
            val percent=if(total>0)(path.step*100/total).coerceIn(0,100)else 0
            return listOf(Row("Travel to $destination","${path.step.coerceAtMost(total)} / $total hops confirmed · ${path.status}",percent))+upcoming
        }
        if(clear.running) {
            lastOwner=if(blood.running)"blood"else "clear"
            if(blood.running&&blood.allRooms) {
                val progress=DungeonBloodClear.clearAllProgress()
                return listOf(Row("Clearing ${clear.room ?: "room"}",clear.status,clear.observedPercent,true),
                    Row("Clear All: ${progress.first}/${progress.second} rooms","Server-confirmed combat rooms",if(progress.second>0)progress.first*100/progress.second else 0),
                    Row("Find next uncleared room","After this room's clear checkmark",0))
            }
            return listOf(Row("Clearing ${clear.room ?: "room"}",clear.status,clear.observedPercent,true))+
                if(blood.running)listOf(Row(if(blood.allRooms)"Find next uncleared combat room"else"Find next Wither doorway","After the room's clear checkmark",0),Row("Travel to next room","Clear the next room after arrival",0))
                else listOf(Row("Confirm room cleared","Waiting for the server map checkmark",0))
        }
        if(travel.running) {
            lastOwner=if(blood.running)"blood"else "map"
            return listOf(Row("Find landing in ${travel.room ?: "next room"}",travel.status))+upcoming
        }
        if(blood.running) {
            lastOwner="blood"
            if(blood.allRooms) {
                val progress=DungeonBloodClear.clearAllProgress()
                return listOf(Row("Clear All: ${progress.first}/${progress.second} rooms",blood.status,if(progress.second>0)progress.first*100/progress.second else 0),
                    Row("Next: ${blood.nextRoom ?: "uncleared combat room"}","Puzzles, trap, Fairy, Entrance and Blood are not clear targets",0))
            }
            val title=when(blood.phase){"WaitDoor"->"Open Wither / Blood doorway";"Reveal"->"Load next room";"Door"->if(blood.status.contains("key",true))"Collect doorway key" else "Approach next doorway";else->"Find next Wither doorway"}
            return listOf(Row(title,blood.status),Row("Find path to ${blood.nextRoom ?: "next room"}","Continue one room at a time",0),Row("Clear next room","After confirmed arrival",0))
        }
        val result=when(lastOwner){"blood"->blood.status;"clear"->clear.status;"map"->travel.status;"path"->path.status;else->"Ready for your next task"}
        val complete=result.startsWith("Clear All complete")||result.startsWith("Reached Blood room")||result.startsWith("Automatic route complete")||result.startsWith("Room clear confirmed")||result.startsWith("Arrived in")
        return listOf(Row(if(complete)"Task complete"else if(lastOwner.isNotEmpty())"Stopped"else "Idle",result,if(complete)100 else null))
    }
    fun visible():Boolean {
        if(!TaskStatusHud.enabled)return false
        return TaskStatusHud.showIdle()||preview||com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.active()||com.github.noamm9.untitled.autoclear.InventoryTools.busy()||com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp.running()||DungeonBloodClear.view().running||DungeonAutoClear.view().running||DungeonRoomTravel.running()||EtherwarpPathFinder.menuState().let {it.running||it.planning}
    }
    private fun shorten(text:String,width:Float):String {
        var value=text.replace(formatting,"")
        if(ImGui.calcTextSize(value).x<=width)return value
        while(value.isNotEmpty()&&ImGui.calcTextSize("$value…").x>width)value=value.dropLast(1)
        return "$value…"
    }
    fun draw() {
        val rows=rows().take(3);val s=CritImGuiBackend.scale
        val width=320*s;val height=(47+rows.size*69)*s
        val io=ImGui.getIO()
        val x=((io.displaySizeX-width-16*s).coerceAtLeast(0f)*TaskStatusHud.x()+8*s).coerceAtLeast(0f)
        val y=((io.displaySizeY-height-16*s).coerceAtLeast(0f)*TaskStatusHud.y()+8*s).coerceAtLeast(0f)
        ImGui.setNextWindowPos(x,y,ImGuiCond.Always);ImGui.setNextWindowSize(width,height,ImGuiCond.Always)
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding,14*s,12*s)
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding,11*s)
        ImGui.pushStyleColor(ImGuiCol.WindowBg,CritMenuDesign.color(23,26,36,230))
        ImGui.begin("Crit task status##overlay",ImGuiWindowFlags.NoTitleBar or ImGuiWindowFlags.NoResize or ImGuiWindowFlags.NoMove or ImGuiWindowFlags.NoSavedSettings or ImGuiWindowFlags.NoInputs or ImGuiWindowFlags.NoScrollbar or ImGuiWindowFlags.NoFocusOnAppearing or ImGuiWindowFlags.NoBringToFrontOnFocus)
        ImGui.popStyleColor();ImGui.popStyleVar(2)
        val draw=ImGui.getWindowDrawList()
        draw.addRect(x,y,x+width,y+height,CritMenuDesign.border,11*s,0,1*s)
        ImGui.pushFont(CritImGuiBackend.small)
        ImGui.textColored(CritMenuDesign.accent,"CRIT ADDONS  /  TASKS")
        ImGui.popFont()
        rows.forEachIndexed {index,row->
            val top=y+(39+index*69)*s;val left=x+14*s;val right=x+width-14*s
            val color=if(index==0)CritMenuDesign.accent else CritMenuDesign.muted
            draw.addRectFilled(left-4*s,top-3*s,right+4*s,top+59*s,CritMenuDesign.color(if(index==0)37 else 29,if(index==0)36 else 32,if(index==0)52 else 44,220),7*s)
            ImGui.setCursorScreenPos(left,top)
            ImGui.pushFont(CritImGuiBackend.small);ImGui.textColored(color,if(index==0)"CURRENT"else "NEXT ${index}");ImGui.popFont()
            val badge=row.percent?.let {"$it%${if(row.observed) " seen" else ""}"} ?: if(index==0)"Working"else "Queued"
            if(rows.size==1&&row.title in setOf("Idle","Stopped")) {
                // Idle is intentionally steady, without suggesting background work is running.
            }else draw.addText(right-ImGui.calcTextSize(badge).x,top,color,badge)
            ImGui.setCursorScreenPos(left,top+15*s);ImGui.text(shorten(row.title,width-28*s))
            ImGui.setCursorScreenPos(left,top+34*s)
            ImGui.pushFont(CritImGuiBackend.small);ImGui.textColored(CritMenuDesign.muted,shorten(row.detail,width-28*s));ImGui.popFont()
            val barY=top+51*s;draw.addRectFilled(left,barY,right,barY+3*s,CritMenuDesign.color(51,54,72),2*s)
            if(row.percent!=null)draw.addRectFilled(left,barY,left+(right-left)*row.percent.coerceIn(0,100)/100f,barY+3*s,color,2*s)
            else if(index==0&&row.title !in setOf("Idle","Stopped")) {
                val pulse=((System.nanoTime()/1_000_000%1800)/1800f)
                val length=(right-left)*.2f
                draw.addRectFilled(left+(right-left-length)*pulse,barY,left+(right-left-length)*pulse+length,barY+3*s,color,2*s)
            }
        }
        ImGui.end()
    }
}
