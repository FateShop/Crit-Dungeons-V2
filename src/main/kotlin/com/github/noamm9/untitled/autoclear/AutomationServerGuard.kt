package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.ChatMessageEvent
import com.github.noamm9.event.impl.MainThreadPacketReceivedEvent
import com.github.noamm9.event.priority.EventPriority
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.dev.DeveloperM3Test
import com.github.noamm9.untitled.dungeonmap.SecretRouteExecutor
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder
import com.github.noamm9.utils.ChatUtils
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket

object AutomationServerGuard:ISelfInit {
    private val latch=AutomationWarningLatch()
    fun blocked()=latch.blocked()
    fun reason()="Stopped after server warning: ${latch.reason()}. /crit safety reset clears the automation stop."
    fun report(){ChatUtils.modMessage(if(blocked())reason()else "Automation server-warning stop is clear")}
    fun reset(){latch.reset();ChatUtils.modMessage("Automation stop cleared. No task was restarted.")}
    override fun init() {
        // Packet hook trips the latch before vanilla chat/event/world-switch processing can advance a runner.
        EventBus.register<MainThreadPacketReceivedEvent.Pre>(priority=EventPriority.HIGHEST,receiveCancelled=true) {
            val packet=event.packet as? ClientboundSystemChatPacket ?: return@register
            if(!packet.overlay())observe(packet.content.string)
        }
        EventBus.register<ChatMessageEvent>(priority=EventPriority.HIGHEST,receiveCancelled=true) {observe(event.unformattedText)}
    }
    private fun observe(text:String) {
        if(!latch.trip(text))return
        NoammAddons.mc.execute {
            val why=reason()
            AutomationJournal.stop("server-warning",why,mapOf("warning" to latch.reason()))
            DeveloperM3Test.stop("Server warning; developer setup stopped")
            stopDungeonTasks(why)
            SecretRouteExecutor.cancel()
            DungeonDoorLeap.cancel()
            InventoryTools.cancel()
            DungeonHealthRecovery.cancel()
            EtherwarpPathFinder.clear(false)
            ChatUtils.modMessage("Server warning received. All Crits automation stopped; no automatic retry.")
        }
    }
}
