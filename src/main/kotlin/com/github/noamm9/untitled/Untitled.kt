package com.github.noamm9.untitled

import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.untitled.dev.ClientPreview
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear
import com.github.noamm9.untitled.ui.CritImGuiBackend
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents

object Untitled : ClientModInitializer {
    override fun onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STOPPING.register {
            DungeonRoomTravel.stop("Client stopping", false)
            DungeonAutoClear.stop("Client stopping", false)
            CritImGuiBackend.shutdown()
            AutomationJournal.shutdown()
        }
        if (java.lang.Boolean.getBoolean("crits.menuPreview")) ClientPreview.install()
    }
}
