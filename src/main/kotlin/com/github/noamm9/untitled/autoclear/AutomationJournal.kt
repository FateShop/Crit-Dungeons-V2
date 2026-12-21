package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.ChatMessageEvent
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.utils.ActionBarParser
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.google.gson.Gson
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.time.Instant
import java.util.Properties
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

/** Structured incident records captured before cleanup; disk writes never run on the game thread. */
object AutomationJournal:ISelfInit {
    private val build=Properties().apply { AutomationJournal::class.java.getResourceAsStream("/crits-build.properties")?.use {load(it)} }
    private val writer=Executors.newSingleThreadExecutor {r->Thread(r,"Crits Incident Log").apply {isDaemon=true}}
    private val file=FabricLoader.getInstance().configDir.resolve("crits-addons/automation-incidents.jsonl")
    private val gson=Gson()
    private val recent=java.util.ArrayDeque<Map<String,Any?>>()
    private var recentAt=0L
    private var deathRecorded=false
    private fun automationActive()=com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear.view().running||
        com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear.view().running||
        com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel.running()||com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp.running()||
        DungeonHealthRecovery.active()||InventoryTools.busy()
    override fun init() {
        NoammAddons.logger.info("[Crits Build] ${build.getProperty("build","unknown")} sourceSha256=${build.getProperty("sourceSha256","unknown")} incidents=$file")
        EventBus.register<ChatMessageEvent> {
            val text=event.unformattedText
            if(text.contains("You were killed by")||text.contains("You died")||
                text.contains("became a ghost")&&NoammAddons.mc.player?.name?.string?.let {name->Regex("(?:^|\\W)${Regex.escape(name)}(?:\\W|$)").containsMatchIn(text)}==true) {
                if(automationActive()||System.nanoTime()/1_000_000-recentAt<60000)write("DEATH_MESSAGE","dungeon",text,mapOf("recentStops" to recent.toList()))
            }
        }
        EventBus.register<TickEvent.End> {
            val p=NoammAddons.mc.player
            if(p==null||p.isAlive){deathRecorded=false;return@register}
            if(!deathRecorded&&(automationActive()||System.nanoTime()/1_000_000-recentAt<60000)) {
                deathRecorded=true;write("DEATH","dungeon","Client player is dead",mapOf("recentStops" to recent.toList()))
            }
        }
    }
    fun buildId():String=build.getProperty("build","unknown")
    fun retry(module:String,reason:String,details:Map<String,Any?> = emptyMap()) = write("RETRY",module,reason,details)
    fun stop(module:String,reason:String,details:Map<String,Any?> = emptyMap()) {
        val record=snapshot("STOP",module,reason,details)
        recent.addLast(record);while(recent.size>12)recent.removeFirst();recentAt=System.nanoTime()/1_000_000
        emit(record)
    }
    private fun write(kind:String,module:String,reason:String,details:Map<String,Any?>)=emit(snapshot(kind,module,reason,details))
    private fun snapshot(kind:String,module:String,reason:String,details:Map<String,Any?>):Map<String,Any?> {
        val mc=NoammAddons.mc;val p=mc.player
        return linkedMapOf("time" to Instant.now().toString(),"build" to build.getProperty("build","unknown"),
            "sourceSha256" to build.getProperty("sourceSha256","unknown"),"event" to kind,"module" to module,"reason" to reason,
            "position" to p?.let {listOf(it.x,it.y,it.z)},"health" to p?.health,"maxHealth" to p?.maxHealth,
            "alive" to p?.isAlive,"mana" to ActionBarParser.currentMana,"overflowMana" to ActionBarParser.overflowMana,
            "room" to p?.let {ScanUtils.getRoomFromPos(it.position())?.name},"heldItem" to p?.mainHandItem?.skyblockId,
            "hotbarSlot" to p?.inventory?.selectedSlot,"screen" to mc.gui.screen()?.title?.string,"details" to details)
    }
    private fun emit(record:Map<String,Any?>) {
        val json=gson.toJson(record)
        NoammAddons.logger.info("[Crits Incident] $json")
        try {
            writer.execute {
                try {
                    Files.createDirectories(file.parent)
                    Files.writeString(file, json + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND)
                } catch (e: Exception) {
                    NoammAddons.logger.warn("[Crits Incident] Could not append incident journal", e)
                }
            }
        } catch (e: RejectedExecutionException) {
            NoammAddons.logger.warn("[Crits Incident] Journal closed during shutdown, record retained in client log", e)
        }
    }

    /** Only the client stopping hook may wait on disk I/O. */
    internal fun shutdown() {
        writer.shutdown()
        try {
            if (!writer.awaitTermination(2, TimeUnit.SECONDS)) {
                NoammAddons.logger.warn("[Crits Incident] Pending records may be lost on exit")
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }
}
