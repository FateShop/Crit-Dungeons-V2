package com.github.noamm9.untitled.dev

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.*
import com.google.gson.Gson
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPOutputStream

/** Opt-in replay evidence: immutable terrain only, never live world access on the writer. */
object DeveloperSearchCapture {
    private val busy=AtomicBoolean()
    private val writer=Executors.newSingleThreadExecutor {Thread(it,"Crits-Search-Fixture").apply {isDaemon=true}}
    @Volatile private var nextAt=0L
    fun capture(start:Vec,goal:Block,world:EtherwarpWorldSnapshot,rules:EtherwarpRules,
                layout:EtherwarpPortalPlanner.Layout,scores:Map<Block,Double>,reason:String) {
        val now=System.currentTimeMillis()
        if(now<nextAt||!busy.compareAndSet(false,true))return
        writer.execute {
            try {
                val dev=FabricLoader.getInstance().configDir.resolve("crits-addons/dev")
                val lease=dev.resolve("control-until.txt")
                if(!Files.isRegularFile(lease)||Instant.parse(Files.readString(lease).trim()).toEpochMilli()<=now)return@execute
                val root=dev.resolve("search-fixtures");Files.createDirectories(root)
                if(Files.list(root).use {it.count()}>=64)return@execute
                nextAt=now+10000
                fun roomAt(x:Double,z:Double)=layout.rooms().firstOrNull {r->r.tiles().any {x>=it.x()-15&&x<it.x()+16&&z>=it.z()-15&&z<it.z()+16}}?.id()
                val corridor=EtherwarpPortalPlanner.corridor(roomAt(start.x(),start.z()),roomAt(goal.x()+.5,goal.z()+.5),layout)
                val tiles=layout.rooms().filter {it.id() in corridor}.flatMap {it.tiles()}
                val x0=maxOf(world.min.x(),minOf(minOf(start.x().toInt(),goal.x())-32,tiles.minOfOrNull {it.x()-17} ?: Int.MAX_VALUE))
                val z0=maxOf(world.min.z(),minOf(minOf(start.z().toInt(),goal.z())-32,tiles.minOfOrNull {it.z()-17} ?: Int.MAX_VALUE))
                val y0=world.min.y()
                val sx=minOf(world.min.x()+world.sizeX,maxOf(maxOf(start.x().toInt(),goal.x())+33,tiles.maxOfOrNull {it.x()+18} ?: Int.MIN_VALUE))-x0
                val sz=minOf(world.min.z()+world.sizeZ,maxOf(maxOf(start.z().toInt(),goal.z())+33,tiles.maxOfOrNull {it.z()+18} ?: Int.MIN_VALUE))-z0
                val sy=world.sizeY
                if(sx<=0||sy<=0||sz<=0||sx.toLong()*sy*sz>4000000)return@execute
                val palette=linkedMapOf<EtherwarpWorldSnapshot.Cell,Short>();val cells=ShortArray(sx*sy*sz)
                for(y in 0 until sy)for(z in 0 until sz)for(x in 0 until sx) {
                    val cell=world.get(Block(x+x0,y+y0,z+z0))
                    cells[(y*sz+z)*sx+x]=palette.getOrPut(cell){check(palette.size<65535);palette.size.toShort()}
                }
                val dense=EtherwarpWorldSnapshot(Block(x0,y0,z0),sx,sy,sz,cells,palette.keys.toList(),world.revision)
                    .withLandingExclusions(world.landingExclusions())
                val data=mapOf("version" to 1,"build" to AutomationJournal.buildId(),"start" to start,"goal" to goal,
                    "rules" to rules,"layout" to layout,"world" to dense,"reason" to reason,
                    "scores" to scores.entries.filter {dense.contains(it.key)}.map {mapOf("block" to it.key,"score" to it.value)})
                val file=root.resolve("search-$now.json.gz")
                GZIPOutputStream(Files.newOutputStream(file)).bufferedWriter().use {Gson().toJson(data,it)}
                NoammAddons.logger.info("[Crits Search Fixture] Saved $file")
            } catch(e:Exception) {NoammAddons.logger.warn("[Crits Search Fixture] Capture failed",e)}
            finally {busy.set(false)}
        }
    }
}
