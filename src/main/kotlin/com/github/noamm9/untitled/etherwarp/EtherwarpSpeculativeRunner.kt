package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.Aim
import net.minecraft.world.phys.Vec3
import kotlin.math.ceil
import kotlin.math.min

/** Same-client-tick speculative batches, reconciled later by vanilla server position packets. */
object EtherwarpSpeculativeRunner {
    val queue = EtherwarpPredictionQueue(EtherwarpChainPolicy.MAX_PENDING)
    private var aims = emptyList<Aim>()
    private var sneak = false
    private var preparedAt = 0L
    private var eyeHeight = 1.27
    var active = false; private set
    var predictCamera = true
    var pauseRequested=false;private set
    fun pauseAfterBatch(){pauseRequested=true}

    fun start(route: List<Aim>, first: Int, source: Vec, world: EtherwarpWorldSnapshot, rules: EtherwarpRules, sneak: Boolean, now: Long) {
        val validated = EtherwarpChainPreflight.validate(route, first, source, world, rules) { false }
        aims = validated; this.sneak = sneak; eyeHeight = rules.eyeHeight()
        queue.start(route.size, first)
        preparedAt = -1
        active = true;pauseRequested=false
    }

    fun tick(now: Long) {
        check(active)
        queue.expire(now)
        check(queue.failure().isEmpty()) { queue.failure() }
        if(pauseRequested)return
        if(preparedAt<0) {
            val cost=EtherwarpPacketSender.preparationCost(aims[queue.next()].rotation(),sneak)
            if(cost>0&&!EtherwarpPacketDiagnostics.allowAction("speculative prepare",cost))return
            EtherwarpPacketSender.prepare(aims[queue.next()].rotation(),sneak)
            preparedAt=now
        }
        if (now - preparedAt < EtherwarpChainPolicy.PREPARATION_MS) return
        val mc = NoammAddons.mc
        val level = checkNotNull(mc.level)
        while (queue.canSend()) {
            if(queue.pending()>0||EtherwarpPacketSender.pacingWaitMillis()>0)return
            val aim = aims[queue.next()]
            check(!EtherwarpNpcLandings.blocked(Vec3(aim.landing().x(),aim.landing().y(),aim.landing().z()))) { "Mort occupies the next landing" }
            val distance = aim.sourceEye().distance(aim.point())
            for (sample in 0..ceil(distance * 2).toInt()) {
                val pos = Geometry.Block.at(aim.sourceEye().add(aim.rotation().direction().scale(min(distance, sample / 2.0))))
                check(level.hasChunk(pos.x() shr 4, pos.z() shr 4)) { "Speculative hop crosses unloaded chunks" }
            }
            val cost=1+EtherwarpPacketSender.preparationCost(aim.rotation(),sneak)
            if(!EtherwarpPacketDiagnostics.allowAction("speculative use",cost,urgent=true))return
            EtherwarpPacketSender.prepare(aim.rotation(), sneak)
            queue.enqueue(aim.landing(), now)
            val sequence = EtherwarpPacketSender.use()
            NoammAddons.logger.info("[Crits Etherwarp] Speculative use step=${queue.next()} sequence=$sequence expected=${aim.landing()} pending=${queue.pending()}")
        }
    }

    fun confirm(id: Int, position: Vec): Boolean = queue.confirm(id, position)
    @JvmStatic fun cameraPosition(): Vec3? {
        if (!active || !predictCamera || !NoammAddons.mc.options.cameraType.isFirstPerson) return null
        return queue.predicted()?.add(Vec(0.0, eyeHeight, 0.0))?.mc()
    }
    fun stop() { active = false;pauseRequested=false; queue.stop(); aims = emptyList(); EtherwarpPacketSender.release() }
}
