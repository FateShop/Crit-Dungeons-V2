package com.github.noamm9.untitled.dev

import com.github.noamm9.NoammAddons
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.untitled.features.impl.untitled.*
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.items.ItemUtils.lore
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.location.LocationUtils
import com.google.gson.Gson
import com.google.gson.JsonObject
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Opt-in file bridge for supervised developer testing when desktop capture is unavailable. */
object DeveloperControl:ISelfInit {
    private val directory get()=FabricLoader.getInstance().configDir.resolve("crits-addons/dev")
    private val worker=Executors.newSingleThreadExecutor {Thread(it,"Crits-Developer-Control").apply {isDaemon=true}}
    private val polling=AtomicBoolean(false)
    private val gson=Gson()
    private var nextPoll=0L
    private var lastRequest:Map<String,String> = emptyMap()
    override fun init() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register {
            val time=System.currentTimeMillis()
            if(time<nextPoll||!polling.compareAndSet(false,true))return@register
            nextPoll=time+500
            // Game state is captured on the client thread; only immutable data crosses to I/O.
            val mc=NoammAddons.mc;val p=mc.player
            val state=mapOf("time" to Instant.now().toString(),"build" to AutomationJournal.buildId(),
                "connected" to (mc.connection!=null),"inDungeon" to LocationUtils.inDungeon,
                "dungeonStarted" to DungeonListener.dungeonStarted,"dungeonEnded" to DungeonListener.dungeonEnded,
                "health" to p?.health,"alive" to p?.isAlive,"room" to p?.let {ScanUtils.getRoomFromPos(it.position())?.name},
                "position" to p?.let {listOf(it.x,it.y,it.z)},"screen" to mc.gui.screen()?.javaClass?.simpleName,
                "menu" to mc.gui.screen()?.let {screen->mapOf("title" to screen.title.string,"slots" to p?.containerMenu?.slots
                    ?.filter {it.container!==p.inventory&&!it.item.isEmpty}
                    ?.map {mapOf("slot" to it.index,"name" to it.item.hoverName.string,"lore" to it.item.lore)})},
                "blood" to DungeonBloodClear.view(),"camp" to DungeonBloodCamp.view(),
                "clear" to DungeonAutoClear.view(),"test" to DeveloperM3Test.view(),"trial" to DeveloperM3Trials.view(),"lastRequest" to lastRequest)
            worker.execute {
                try {
                    val lease=directory.resolve("control-until.txt")
                    val until=if(Files.isRegularFile(lease)&&Files.size(lease)<100)runCatching {Instant.parse(Files.readString(lease).trim()).toEpochMilli()}.getOrDefault(0L)else 0L
                    if(until<=time||until-time>7_200_000)return@execute
                    writeStatus(state)
                    val incoming=directory.resolve("request.json")
                    if(!Files.isRegularFile(incoming))return@execute
                    // Consume even malformed input once, instead of logging/retrying it every tick.
                    val claimed=directory.resolve("claimed-request.json")
                    Files.move(incoming,claimed,StandardCopyOption.REPLACE_EXISTING)
                    check(Files.size(claimed)<=4096){"Developer request exceeds 4096 bytes"}
                    val json=gson.fromJson(Files.readString(claimed),JsonObject::class.java)
                    fun value(name:String)=json.get(name)?.asString.orEmpty()
                    val id=value("id");val action=value("action")
                    val error=DeveloperControlProtocol.validate(id,action,value("issuedAt"),value("build"),AutomationJournal.buildId(),System.currentTimeMillis(),until)
                    if(error!=null){NoammAddons.mc.execute {lastRequest=mapOf("id" to id,"action" to action,"result" to error)};return@execute}
                    val archive=directory.resolve("requests")
                    Files.createDirectories(archive)
                    val saved=archive.resolve("$id.json")
                    if(Files.exists(saved)) {
                        NoammAddons.mc.execute {lastRequest=mapOf("id" to id,"action" to action,"result" to "Duplicate request ignored")}
                        return@execute
                    }
                    Files.move(claimed,saved)
                    NoammAddons.mc.execute {
                        val result=runCatching {dispatch(action);"submitted"}.getOrElse {"failed: ${it.message}"}
                        lastRequest=mapOf("id" to id,"action" to action,"result" to result)
                        NoammAddons.logger.info("[Crits Dev Control] id=$id action=$action result=$result")
                    }
                } catch(e:Exception) {
                    NoammAddons.logger.warn("[Crits Dev Control] Request/status failed",e)
                } finally {polling.set(false)}
            }
        }
    }
    private fun writeStatus(state:Map<String,Any?>) {
        Files.createDirectories(directory)
        val temp=directory.resolve("status.tmp")
        Files.writeString(temp,gson.toJson(state))
        Files.move(temp,directory.resolve("status.json"),StandardCopyOption.REPLACE_EXISTING)
    }
    fun arm(enabled:Boolean) {
        worker.execute {
            Files.createDirectories(directory)
            Files.writeString(directory.resolve("control-until.txt"),if(enabled)Instant.now().plusSeconds(3600).toString()else Instant.EPOCH.toString())
            NoammAddons.mc.execute {ChatUtils.modMessage("[Crits Dev] Local developer control ${if(enabled)"armed for one hour" else "disabled"}")}
        }
    }
    private fun send(command:String) {
        val connection=NoammAddons.mc.connection ?: error("Not connected to a server")
        connection.sendCommand(command)
    }
    private fun dispatch(action:String) {
        when(action) {
            "status"->Unit
            "restart"->DeveloperRestart.request()
            "restart-hypixel"->DeveloperRestart.request(hypixel=true)
            "restart-check"->DeveloperRestart.request(check=true)
            "connect-hypixel"->{
                check(NoammAddons.mc.connection==null){"Already connected; no server switch submitted"}
                val mc=NoammAddons.mc
                net.minecraft.client.gui.screens.ConnectScreen.startConnecting(
                    mc.gui.screen() ?: net.minecraft.client.gui.screens.TitleScreen(),mc,
                    net.minecraft.client.multiplayer.resolver.ServerAddress.parseString("mc.hypixel.net"),
                    net.minecraft.client.multiplayer.ServerData("Hypixel","mc.hypixel.net",net.minecraft.client.multiplayer.ServerData.Type.OTHER),false,null)
            }
            "skyblock"->send("skyblock")
            "dungeon-hub"->send("warp dhub")
            "ready"->send("ready")
            "queue-m3"->DeveloperM3Test.start()
            "blood-start"->{check(LocationUtils.inDungeon){"Not in a dungeon"};DungeonBloodClear.start()}
            "stop"->{
                DeveloperM3Test.stop()
                DungeonBloodCamp.stop("Developer test stopped",false)
                DungeonBloodClear.stop("Developer test stopped",false)
                DungeonAutoClear.stop("Developer test stopped",false)
                com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel.stop("Developer test stopped")
                EtherwarpPathFinder.stopRun(false)
                DungeonStartOpener.stop("Developer test stopped",false)
            }
            else->error("Unsupported developer action")
        }
    }
}
