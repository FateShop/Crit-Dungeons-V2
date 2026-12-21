package com.github.noamm9.untitled.dev

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.*
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.location.LocationUtils
import com.google.gson.Gson
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors

/** Only explicit developer M3 attempts count; a ready timer or an empty entity scan is not success. */
object DeveloperM3Trials:ISelfInit {
    private val writer=Executors.newSingleThreadExecutor {Thread(it,"Crits-M3-Trial-Journal").apply {isDaemon=true}}
    private val file get()=FabricLoader.getInstance().configDir.resolve("crits-addons/dev/m3-trials.jsonl")
    private var id="";private var active=false;private var requested=0L;private var started=0L
    private var campAt:Long?=null;private var outcome="Idle";private var streak=0;private var finished=0L
    private fun now()=System.nanoTime()/1_000_000
    fun view()=mapOf("id" to id,"active" to active,"outcome" to outcome,"streak" to streak,
        "elapsedMs" to if(started>0)(if(finished>0)finished else now())-started else null,"campStartMs" to campAt)
    override fun init() {
        // Every process/build begins a fresh streak; restarts must not hide a failed or unfinished trial.
        EventBus.register<TickEvent.End> {
            if(!active)return@register
            if(started==0L) {
                if(now()-requested>180000){fail("M3 setup timeout");return@register}
                if(LocationUtils.inDungeon&&LocationUtils.isMasterMode&&LocationUtils.dungeonFloorNumber==3&&DungeonListener.dungeonStarted) {
                    started=now();outcome="Running";com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics.resetWaitMetrics();append("DUNGEON_START")
                }
                return@register
            }
            val camp=DungeonBloodCamp.view()
            if(camp.running&&campAt==null){campAt=now()-started;append("CAMP_START")}
            if(campAt!=null&&camp.phase in setOf("SCORE","ENTER","DONE")&&DungeonListener.watcherClearTime!=null) {
                val success=M3TrialPolicy.qualifies(campAt ?: -1,true,false)
                finish(success,if(success)"Watcher cleared; camp started under 45 seconds"else "Camp completed but start missed 45 seconds")
            } else if(campAt!=null&&camp.phase=="FAILED")fail("Blood Camp failed: ${camp.status}")
            else if(DungeonListener.dungeonEnded||!LocationUtils.inDungeon)fail("Dungeon ended or world left before Watcher clear")
            else if(campAt==null&&now()-started>=45000)fail("45-second camp-start deadline exceeded")
            else if(now()-started>300000)fail("Camp did not finish within five minutes")
        }
        EventBus.register<ChatMessageEvent> {
            if(active&&(event.unformattedText.contains("You were killed by")||event.unformattedText.contains("You died")||event.unformattedText.contains("Sending packets too fast")))fail(event.unformattedText)
        }
        EventBus.register<WorldChangeEvent>{if(active&&started>0)fail("World transition before camp completion")}
    }
    fun begin() {
        if(active)fail("Superseded by another developer test")
        id=UUID.randomUUID().toString();requested=now();started=0;finished=0;campAt=null;active=true;outcome="Setup";append("BEGIN")
    }
    fun fail(reason:String){if(active)finish(false,reason)}
    private fun finish(success:Boolean,reason:String) {
        finished=now();active=false;streak=if(success)streak+1 else 0;outcome=if(success)"SUCCESS"else "FAILURE"
        append(outcome,reason)
    }
    private fun append(event:String,reason:String="") {
        val record=view()+mapOf("event" to event,"time" to Instant.now().toString(),"build" to AutomationJournal.buildId(),"reason" to reason,
            "admissionWaits" to if(event in setOf("SUCCESS","FAILURE"))com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics.waitMetrics()else null)
        val json=Gson().toJson(record);NoammAddons.logger.info("[Crits M3 Trial] $json")
        writer.execute {try {Files.createDirectories(file.parent);Files.writeString(file,json+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND)}catch(e:Exception){NoammAddons.logger.warn("[Crits M3 Trial] Journal write failed",e)}}
    }
}
