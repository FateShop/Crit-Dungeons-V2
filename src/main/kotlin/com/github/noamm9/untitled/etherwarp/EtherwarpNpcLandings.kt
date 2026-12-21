package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.autoclear.DungeonClearPolicy
import com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot
import com.github.noamm9.untitled.etherwarp.core.Geometry.Box
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.Vec3
import kotlin.math.floor

/** Client-thread capture only; workers receive immutable boxes, never live entities. */
internal object EtherwarpNpcLandings {
    fun capture():List<Box> {
        val entities=NoammAddons.mc.level?.entitiesForRendering()?.toList() ?: return emptyList()
        val named=entities.filter { entity ->
            !entity.isRemoved && listOfNotNull(entity.name.string,entity.customName?.string)
                .any {DungeonClearPolicy.plain(it).trim()=="Mort"}
        }
        // Prefer the actual NPC body. A separate floating Mort label is a fallback while bodies load.
        val bodies=named.filterNot {it is ArmorStand}
        val points=if(bodies.isNotEmpty())bodies.map {it.position()} else named.map {it.position().add(0.0,-2.2,0.0)}
        return points.map {p->
            val x=floor(p.x);val z=floor(p.z)
            // Exclude Mort's entire occupied column, including his support and a potential head landing.
            Box(x-.05,p.y-.5,z-.05,x+1.05,p.y+3.5,z+1.05)
        }
    }
    fun apply(world:EtherwarpWorldSnapshot)=world.withLandingExclusions(capture())
    fun blocked(feet:Vec3,width:Double=.6,height:Double=1.8):Boolean {
        val body=Box(feet.x-width/2,feet.y+.000001,feet.z-width/2,feet.x+width/2,feet.y+height,feet.z+width/2)
        return capture().any {it.overlaps(body)}
    }
}
