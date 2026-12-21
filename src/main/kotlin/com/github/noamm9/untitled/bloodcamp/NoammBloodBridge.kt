package com.github.noamm9.untitled.bloodcamp

import com.github.noamm9.features.impl.dungeon.BloodCamp
import com.github.noamm9.config.types.ToggleSetting
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.location.LocationUtils

/** Pinned 1.3.7 private data, checked with javap. Read only; never enables/modifies upstream settings.
 * Reflection is isolated and fail-closed to avoid injecting a required mixin into upstream.
 */
internal object NoammBloodBridge {
    private val fields by lazy { runCatching {
        listOf("moveTimes","killTimerEnd","mobSkulls","watcherSkulls","bloodTb\$delegate").associateWith {
            BloodCamp::class.java.getDeclaredField(it).apply { isAccessible=true }
        }
    }.getOrNull() }
    private class SpawnAccess {
        val data=Class.forName("com.github.noamm9.features.impl.dungeon.BloodCamp\$BloodEntity")
        val mobs=BloodCamp::class.java.getDeclaredField("bloodMobs").apply {isAccessible=true}
        val helper=BloodCamp::class.java.getDeclaredField("bloodCamp\$delegate").apply {isAccessible=true}
        val ping=BloodCamp::class.java.getDeclaredField("pingCompensation\$delegate").apply {isAccessible=true}
        val end=data.getDeclaredMethod("getEndVector").apply {isAccessible=true}
        val started=data.getDeclaredMethod("getStarted").apply {isAccessible=true}
        val clicked=data.getDeclaredMethod("getTbClicked").apply {isAccessible=true}
        val ticks=BloodCamp::class.java.getDeclaredMethod("getTicksLeft",data).apply {isAccessible=true}
        val box=BloodCamp::class.java.getDeclaredMethod("getEndBox",net.minecraft.world.phys.Vec3::class.java).apply {isAccessible=true}
    }
    private val spawnAccess by lazy {runCatching {SpawnAccess()}.getOrNull()}
    data class Spawn(val key:String,val entity:net.minecraft.world.entity.decoration.ArmorStand,val ticks:Long,val box:net.minecraft.world.phys.AABB,val clicked:Boolean)
    fun trackingActive()=BloodCamp.enabled&&runCatching {(spawnAccess?.helper?.get(null) as? ToggleSetting)?.value==true}.getOrDefault(false)
    fun clickTicks():Double = if(runCatching {(spawnAccess?.ping?.get(null) as? ToggleSetting)?.value==true}.getOrDefault(false))
        com.github.noamm9.utils.ServerUtils.averagePing/50.0 else 1.0
    /** Client-thread read of upstream's live tracker; no duplicated spawn prediction/timer math. */
    fun spawns():List<Spawn> {
        val a=spawnAccess ?: error("Pinned Noamm Blood spawn methods unavailable")
        check(com.github.noamm9.NoammAddons.mc.isSameThread)
        @Suppress("UNCHECKED_CAST")
        val map=a.mobs.get(null) as Map<net.minecraft.world.entity.decoration.ArmorStand,Any>
        return map.mapNotNull {(entity,data)->
            val end=a.end.invoke(data) as? net.minecraft.world.phys.Vec3 ?: return@mapNotNull null
            if(entity.isRemoved)return@mapNotNull null
            Spawn("${entity.uuid}:${a.started.invoke(data)}",entity,a.ticks.invoke(BloodCamp,data) as Long,
                a.box.invoke(BloodCamp,end) as net.minecraft.world.phys.AABB,a.clicked.invoke(data) as Boolean)
        }
    }
    @Volatile private var namesStarted=false
    @Volatile private var namesRetryAt=0L
    @Volatile private var liveNames:Set<String> = emptySet()
    fun warmMobNames() {
        if(namesStarted||System.nanoTime()/1_000_000<namesRetryAt)return
        namesStarted=true
        java.util.concurrent.CompletableFuture.runAsync {
            runCatching {com.github.noamm9.init.DataDownloader.loadJson<List<String>>("watcherMobsNames.json").toSet()}
                .onSuccess {liveNames=it}
                .onFailure {namesRetryAt=System.nanoTime()/1_000_000+5000;namesStarted=false;com.github.noamm9.NoammAddons.logger.warn("[Crits Camp] Could not read pinned Noamm watcher mob names; will retry asynchronously",it)}
        }
    }
    fun mobNames()=liveNames
    fun available()=fields!=null
    fun triggerbotActive()=BloodCamp.enabled && runCatching {
        (fields?.get("bloodTb\$delegate")?.get(null) as? ToggleSetting)?.value==true
    }.getOrDefault(true)
    fun remaining():Long? = runCatching {
        val f=fields ?: return null
        val floor=LocationUtils.dungeonFloorNumber ?: return null
        val open=DungeonListener.bloodOpenTime?.ticks ?: return null
        val times=f.getValue("moveTimes").get(null) as IntArray
        val duration=times.getOrNull(floor) ?: return null
        val expected=open+duration
        val displayed=f.getValue("killTimerEnd").getLong(null)
        // The HUD only assigns its endpoint when its Move Timer setting is on at BloodOpenEvent.
        // Otherwise read the SAME table, open timestamp and server clock, with no local countdown.
        val end=if(BloodCamp.enabled && displayed==expected)displayed else expected
        end-DungeonListener.currentTime
    }.getOrNull()
    fun skulls(watcher:Boolean):Set<String> = runCatching {
        @Suppress("UNCHECKED_CAST")
        (fields?.get(if(watcher)"watcherSkulls" else "mobSkulls")?.get(null) as? Set<String>).orEmpty()
    }.getOrDefault(emptySet())
}
