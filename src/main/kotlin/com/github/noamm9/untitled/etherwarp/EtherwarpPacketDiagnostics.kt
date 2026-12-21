package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.event.impl.ChatMessageEvent
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.etherwarp.core.PacketTrafficMeter
import com.github.noamm9.untitled.etherwarp.core.PacketSourceTracker
import com.github.noamm9.untitled.etherwarp.core.AutomationTrafficBudget
import com.github.noamm9.untitled.etherwarp.core.PacketTrafficTimeline
import com.github.noamm9.utils.ChatUtils
import net.minecraft.client.Minecraft
import net.minecraft.network.Connection
import net.minecraft.network.protocol.Packet

/** Global observer survives feature disable/disconnect long enough to emit the post-run report. */
object EtherwarpPacketDiagnostics : ISelfInit {
    private val writes = PacketTrafficMeter()
    private val attempts = PacketTrafficMeter()
    private val sourceWrites = PacketTrafficMeter()
    private val sourceAttempts = PacketTrafficMeter()
    private val sources = PacketSourceTracker()
    private val owners = mutableSetOf<String>()
    private val traffic = AutomationTrafficBudget()
    private val waits=com.github.noamm9.untitled.etherwarp.core.ActionWaitMetrics()
    fun resetWaitMetrics()=waits.reset()
    fun waitMetrics()=waits.snapshot(now())
    private val tickActions=com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy()
    @Volatile private var clientTick=0L
    private var trafficConnection:Connection?=null
    private val timeline=PacketTrafficTimeline()
    @Volatile private var lastWarpUse=Long.MIN_VALUE
    private var lastKickReport=0L
    private var lastBudgetLog = 0L
    private var lastLog = 0L
    private var finalized = true
    private fun now() = System.nanoTime() / 1_000_000
    override fun init() {
        EventBus.register<TickEvent.Start>(priority=com.github.noamm9.event.priority.EventPriority.HIGHEST) {clientTick++}
        EventBus.register<com.github.noamm9.event.impl.WorldChangeEvent> {tickActions.reset()}
        EventBus.register<TickEvent.Start> {
            val time = now()
            if (!finalized && time-lastLog >= 1000) {
                lastLog=time
                log("PERIODIC",time)
                if(writes.complete(time))finalized=true
            }
        }
        EventBus.register<ChatMessageEvent> {
            val text=event.unformattedText
            if(com.github.noamm9.untitled.autoclear.AutomationWarningLatch.warning(text)!=null) {
                // Capture before resource reload/world cleanup can remove the active connection.
                val time=now()
                if(time-lastKickReport>2000) {
                    lastKickReport=time
                    val kind=when {
                        text.contains("badly behaving modifications",true)->"SERVER_MODIFICATION_WARNING"
                        text.contains("Sending packets too fast",true)->"SERVER_RATE_LIMIT"
                        else->"SERVER_KICK"
                    }
                    log(kind,time)
                    NoammAddons.logger.info("[Crits Packet Timeline] Up to 10000ms of bounded queued/write history (diagnostics only, no long-window limiter); ${traffic.summary(time)}")
                    timeline.recent(time,10000).forEach {NoammAddons.logger.info("[Crits Packet Timeline] $it")}
                }
            }
        }
    }
    @JvmStatic fun record(connection: Connection, packet: Packet<*>, written: Boolean) {
        val current = Minecraft.getInstance().connection ?: return
        if(current.connection !== connection)return
        val name=packet.javaClass.name.substringAfterLast('.')
        val time=now()
        if(written){writes.record(name,time);observeTraffic(connection,packet,true,time)} else attempts.record(name,time)
        if(!written) {
            val action=name.startsWith("ServerboundMovePlayerPacket")||name.startsWith("ServerboundUseItem")||
                name.startsWith("ServerboundSwing")||name.startsWith("ServerboundInteract")||
                name.startsWith("ServerboundPlayerInput")||name.startsWith("ServerboundPlayerCommand")||
                name.startsWith("ServerboundPlayerAction")||name.startsWith("ServerboundSetCarriedItem")||
                name.startsWith("ServerboundContainerClick")||name.startsWith("ServerboundContainerClose")||name.startsWith("ServerboundChatCommand")
            sources.tag(packet,if(action)PacketSourceTracker.classify(Thread.currentThread().stackTrace)else "protocol",time)
        }
        if(!writes.monitoring(time))return
        if(written&&name=="ServerboundUseItemPacket"&&sources.source(packet,time)=="etherwarp/use")lastWarpUse=time
        val key="${sources.source(packet,time)}|$name"
        if(written)sourceWrites.record(key,time)else sourceAttempts.record(key,time)
        if(written)timeline.record(time,"WRITE",name,sources.source(packet,time))
    }
    fun claimNative(packet:Packet<*>,source:String)=sources.claimNative(packet,source,now())
    private fun observeTraffic(connection:Connection,packet:Packet<*>,written:Boolean,time:Long)=synchronized(traffic) {
        if(Minecraft.getInstance().connection?.connection!==connection)return@synchronized
        if(trafficConnection!==connection){traffic.reset();timeline.clear();trafficConnection=connection}
        val source=sources.source(packet,time)
        val automation=PacketSourceTracker.addon(source)
        if(written)traffic.recordWrite(packet,time,automation)else {
            traffic.recordQueued(packet,time,automation)
            val kind=when(packet.javaClass.simpleName) {
                "ServerboundSetCarriedItemPacket"->com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.HOTBAR
                "ServerboundSwingPacket","ServerboundAttackPacket"->com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.LEFT_CLICK
                "ServerboundUseItemPacket","ServerboundUseItemOnPacket"->com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.RIGHT_CLICK
                "ServerboundContainerClickPacket"->com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.INVENTORY
                "ServerboundChatCommandPacket"->com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.COMMAND
                else->null
            }
            // Etherwarp retains its pre-gate timing and does not consume the ordinary click group.
            if(!source.startsWith("etherwarp/"))tickActions.record(kind,clientTick)
        }
    }
    @JvmStatic fun queued(connection:Connection,packet:Packet<*>) {
        if(Minecraft.getInstance().connection?.connection!==connection)return
        val time=now();observeTraffic(connection,packet,false,time)
        if(writes.monitoring(time))timeline.record(time,"QUEUE",packet.javaClass.name.substringAfterLast('.'),sources.source(packet,time))
    }
    /** Called before mutating a runner's pending/ack state, never from the network packet filter. */
    fun allowAction(action:String,cost:Int,urgent:Boolean=false,kind:com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group?=com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.classify(action),critical:Boolean=false):Boolean {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return false
        val time=now()
        val player=Minecraft.getInstance().player
        val hurt=player?.let {AutomationTrafficBudget.healthUrgent(it.health.toDouble(),it.maxHealth.toDouble())}==true
        val effectiveUrgent=urgent||critical||hurt||com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.active()
        if(!tickActions.ready(kind,clientTick)){waits.denied(action,"tick separation",time);return false}
        // The configured shared ceiling is 50, not an additional implicit 45 for ordinary work.
        if(traffic.acquire(cost,time,effectiveUrgent)){waits.allowed(action,time);tickActions.record(kind,clientTick);return true}
        waits.denied(action,"packet budget",time)
        if(time-lastBudgetLog>=1000) {
            lastBudgetLog=time
            NoammAddons.logger.info("[Crits Packet Budget] Waiting before $action urgent=$effectiveUrgent; ${traffic.summary(time)}")
        }
        return false
    }
    /** Separate expensive menu transitions from a just-sent teleport, without delaying protocol replies. */
    fun allowMenuAfterTeleport(action:String,cost:Int):Boolean {
        if(!AutomationTrafficBudget.menuTransitionReady(now(),lastWarpUse))return false
        return allowAction(action,cost)
    }
    private fun owner(mode:String)=if(mode=="confirmed"||mode=="speculative")"etherwarp" else mode
    fun begin(mode: String) {
        val time=now();owners.add(owner(mode))
        if(!finalized&&!writes.complete(time)) {
            // A child Etherwarp route must not erase its parent's combat history or the post-run window.
            writes.resume();attempts.resume();sourceWrites.resume();sourceAttempts.resume()
            NoammAddons.logger.info("[Crits Packet Diagnostics] JOIN $mode owners=$owners")
            return
        }
        writes.begin(mode,time);attempts.begin(mode,time);sourceWrites.begin(mode,time);sourceAttempts.begin(mode,time)
        lastLog=0;finalized=false
        NoammAddons.logger.info("[Crits Packet Diagnostics] BEGIN $mode; baseline up to 5 seconds, 100ms buckets; source=send call site; counts only, no packet payloads")
    }
    fun end(mode:String="etherwarp") {
        if(!owners.remove(owner(mode))||owners.isNotEmpty())return
        val time=now();writes.end(time);attempts.end(time);sourceWrites.end(time);sourceAttempts.end(time)
        log("STOP",time)
    }
    private fun log(reason:String,time:Long) {
        NoammAddons.logger.info("[Crits Packet Sources] $reason owners=$owners; packet tags=${sources.size()}; write means queued to channel, not server acceptance")
        NoammAddons.logger.info("[Crits Packet Diagnostics] $reason WRITES ${writes.summary(time)}")
        NoammAddons.logger.info("[Crits Packet Diagnostics] $reason SEND_ATTEMPTS ${attempts.summary(time)}")
        NoammAddons.logger.info("[Crits Packet Sources] $reason WRITES ${sourceWrites.summary(time)}")
        NoammAddons.logger.info("[Crits Packet Sources] $reason SEND_ATTEMPTS ${sourceAttempts.summary(time)}")
    }
    fun report() {
        val time=now()
        log("MANUAL",time)
        ChatUtils.modMessage("[Crits] Packet sources written to logs/latest.log. Labels identify send call sites; client-other does not distinguish manual input from another mod. Post-run capture lasts 10 seconds.")
    }
}
