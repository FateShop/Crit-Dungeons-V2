package com.github.noamm9.untitled.features.impl.critaddons

import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import com.github.noamm9.features.impl.dungeon.map.MapConfig
import com.github.noamm9.untitled.crit.control.ClientControlAdapter
import com.github.noamm9.NoammAddons

internal class DungeonMapScreen : Screen(Component.literal("Dungeon Map")) {
    private val sizeHint = Component.literal("Increase the window size or lower GUI Scale to view the map.")
    private val unavailable = Component.literal("Room clearing and secrets are unavailable in this version.")
    private val secondary = 0xffd4d4d8.toInt()
    private val primary = 0xfffafafa.toInt()
    private val surface = 0xff27272a.toInt()
    private var rendered: MapHitSnapshot? = null
    private var acceptedFeedback: String? = null
    private var feedbackEpoch: Long? = null
    private var feedbackRequestId: String? = null
    private var rejectedFeedback: String? = null
    private var rejectedReason: MapClickReason? = null
    private var decisionLogs = 0
    private var detailsRect: IntArray? = null
    private var detailsScroll = 0
    private var maximumScroll = 0

    override fun isPauseScreen() = false
    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val nativeSerial = ClientControlAdapter.mapInputSerial()
        val snapshot = rendered
        var clickedRoom: String? = null
        val adapterReason = if (event.button() != 0 || event.hasControlDown() || event.hasShiftDown())
            MapClickReason.IGNORED else NoammMapAdapter.rejection(snapshot)
        val decision = if (adapterReason != null) MapClickDecision(adapterReason)
            else MapContract.decideTravel(snapshot, event.x(), event.y(), event.button(),
                event.hasControlDown(), event.hasShiftDown(), ClientControlAdapter.coordinator.state,
                width, height, MapConfig.mapExtraInfo.value) { room, epoch, generation ->
                    clickedRoom = room.displayName
                    ClientControlAdapter.enqueueTravel(room, epoch, generation)
                }
        val result = decision.enqueueResult
        if (result?.accepted == true) {
            rejectedFeedback = null
            rejectedReason = null
            acceptedFeedback = "Queued travel: $clickedRoom · " +
                if (result.pendingPosition == 0) "Active request" else "Position: ${result.pendingPosition}"
            feedbackEpoch = snapshot?.epoch
            feedbackRequestId = result.requestId
            detailsScroll = 0
        } else if (decision.reason.message != null) {
            rejectedReason = decision.reason
            rejectedFeedback = "Selection blocked [${decision.reason}]: ${decision.reason.message}"
            detailsScroll = 0
        }
        logDecision(decision.reason, snapshot, event, nativeSerial)
        // All buttons are consumed: no gameplay click or Noamm teammate-leap fallthrough.
        return true
    }

    private fun logDecision(reason: MapClickReason, snapshot: MapHitSnapshot?, event: MouseButtonEvent,
                            nativeSerial: Long) {
        // Hard per-screen and process budgets. Unsupported modifiers are logged too so a
        // delivered-but-ignored callback cannot be mistaken for upstream input loss.
        if (decisionLogs >= 32 || processDecisionLogs >= 64) return
        decisionLogs++
        processDecisionLogs++
        val state = ClientControlAdapter.coordinator.state
        NoammAddons.logger.info("Crit map click reason=$reason callback=$processDecisionLogs screenCallback=$decisionLogs nativeSerial=$nativeSerial " +
            "frameEpoch=${snapshot?.epoch} currentEpoch=${state.runEpoch} " +
            "frameGeneration=${snapshot?.generation} currentGeneration=${state.executionGeneration} " +
            "stopped=${state.stoppedRunEpoch == state.runEpoch && state.runEpoch != null} " +
            "pauses=${state.pauseReasons} frameAreas=${snapshot?.areas?.size} " +
            "frameView=${snapshot?.viewWidth}x${snapshot?.viewHeight} currentView=${width}x$height " +
            "click=${event.x().toInt()},${event.y().toInt()} " +
            "button=${event.button()} control=${event.hasControlDown()} shift=${event.hasShiftDown()} " +
            "extraInfo=${MapConfig.mapExtraInfo.value}")
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontal: Double, vertical: Double): Boolean {
        val r = detailsRect ?: return true
        if (mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3]) {
            detailsScroll = (detailsScroll - (vertical * 3).toInt()).coerceIn(0, maximumScroll)
        }
        return true
    }

    private fun diagnosticText(): List<String> {
        val state = ClientControlAdapter.coordinator.state
        if (feedbackEpoch != state.runEpoch || (feedbackRequestId != state.activeTaskId &&
                feedbackRequestId !in state.pendingTaskIds)) acceptedFeedback = null
        val status = ClientControlAdapter.travelStatus()
        return buildList {
            rejectedFeedback?.let(::add)
            acceptedFeedback?.let(::add)
            add("Destination: ${status?.request?.room?.displayName ?: "None active"}")
            add("Queued: ${state.pendingTaskIds.size}")
            if (status == null) {
                add("No travel queued")
                add("Left click a known room to queue travel. Close the map with ${DungeonMapPopup.popupKey.displayName()} to allow travel to continue.")
            } else {
                add("Activity: ${status.activity.label}")
                add("Geometry: ${if (status.gates.roomCoverageComplete) "complete for model ${status.modelId ?: "unavailable"}" else "incomplete — missing room geometry/connectivity evidence"}")
                add("Physical verification: ${status.counters.confirmedTransitions} transitions confirmed; remaining untested: unknown")
                status.missingInputs.forEach { add("Missing: $it") }
            }
        }
    }

    private fun drawDetails(ctx: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int) {
        detailsRect = intArrayOf(x, y, width, height)
        val pinned = rejectedReason?.let { wrap(Component.literal("Selection blocked [$it]"), width, 12) }
            ?: emptyList()
        val pinnedHeight = pinned.size * 18
        val scrollHeight = (height - pinnedHeight).coerceAtLeast(0)
        val content = diagnosticText().flatMap { wrap(Component.literal(it), width, 12) }
        val overflow = content.size * 18 > scrollHeight
        val hintHeight = if (overflow && scrollHeight >= 36) 18 else 0
        val visible = ((scrollHeight - hintHeight) / 18).coerceAtLeast(0)
        maximumScroll = (content.size - visible).coerceAtLeast(0)
        detailsScroll = detailsScroll.coerceIn(0, maximumScroll)
        ctx.fill(x, y, x + width, y + height, surface)
        ctx.enableScissor(x, y, x + width, y + height)
        try {
            // Keep the complete failure code visible while corrective text and
            // other diagnostics scroll, using the existing label typography.
            lines(ctx, pinned, x, y, 12, 18, primary)
            lines(ctx, content.drop(detailsScroll).take(visible), x, y + pinnedHeight, 12, 18, primary)
            if (hintHeight > 0) lines(ctx, wrap(Component.literal("Scroll for details"), width, 12),
                x, y + height - 18, 12, 18, secondary)
        } finally {
            ctx.disableScissor()
        }
    }

    private fun wrap(text: Component, width: Int, size: Int): List<FormattedCharSequence> =
        font.split(text, (width * font.lineHeight / size).coerceAtLeast(1))

    private fun lines(ctx: GuiGraphicsExtractor, text: List<FormattedCharSequence>, x: Int, y: Int,
                      size: Int, spacing: Int, color: Int) {
        val pose = ctx.pose()
        text.forEachIndexed { i, line ->
            withMapStack({ pose.pushMatrix() }, { pose.popMatrix() }) {
                pose.translate(x.toFloat(), (y + i * spacing).toFloat())
                pose.scale(size.toFloat() / font.lineHeight)
                ctx.text(font, line, 0, 0, color, false)
            }
        }
    }

    private fun sizeCorrection(ctx: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int) {
        val fit = (12 downTo 1).firstOrNull {
            width > 0 && wrap(sizeHint, width, it).size * (it + 2) <= height
        } ?: return
        lines(ctx, wrap(sizeHint, width, fit), x, y, fit, fit + 2, primary)
    }

    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        rendered = null
        detailsRect = null
        val p = MapPanel(width, height)
        val x = p.x + p.padding
        val hint = Component.empty()
            .append(Component.literal(DungeonMapPopup.popupKey.displayName()).withColor(0xa78bfa))
            .append(": Close map · ")
            .append(Component.literal("Esc: Stop automation and clear queued work").withColor(0xf87171))
        val footer = wrap(Component.literal("Left click: Queue travel"), p.innerWidth, 12) +
            wrap(hint, p.innerWidth, 12) + wrap(unavailable, p.innerWidth, 12)
        val bodyHeight = p.contentHeight(footer.size)
        ctx.fill(0, 0, width, height, 0x59000000)
        ctx.fill(p.x, p.y, p.x + p.width, p.y + p.height, 0xff18181b.toInt())
        if (bodyHeight <= 0 || p.innerWidth <= 0) {
            // Keep the correction readable even when the usual header and footer cannot fit.
            sizeCorrection(ctx, x, p.y + p.padding, p.innerWidth, p.height - 2 * p.padding)
            return
        }
        ctx.fill(p.x, p.y, p.x + p.width, p.contentY - p.gap, surface)
        lines(ctx, listOf(title.copy().withStyle(ChatFormatting.BOLD).visualOrderText), x, p.y + p.padding,
            20, 24, primary)
        val footerY = p.contentY + bodyHeight + p.gap
        ctx.fill(p.x, footerY - p.gap, p.x + p.width, p.y + p.height, surface)
        lines(ctx, footer, x, footerY, 12, 18, secondary)
        when (val state = NoammMapAdapter.availability()) {
            MapAvailability.LIVE -> {
                val usualDiagnosticHeight = minOf(72, (bodyHeight - p.gap) / 3) / 18 * 18
                // A rejection needs a pinned code plus at least one scrollable line
                // so its complete corrective message remains reachable.
                val rejectionHeight = rejectedReason?.let {
                    (wrap(Component.literal("Selection blocked [$it]"), p.innerWidth, 12).size + 1) * 18
                } ?: 0
                val diagnosticHeight = maxOf(rejectionHeight, usualDiagnosticHeight)
                val mapHeight = bodyHeight - diagnosticHeight - p.gap
                if (diagnosticHeight < 18 || mapHeight <= 0) {
                    sizeCorrection(ctx, x, p.contentY, p.innerWidth, bodyHeight)
                    return
                }
                rendered = NoammMapAdapter.draw(ctx, x, p.contentY, p.innerWidth, mapHeight, width, height)
                drawDetails(ctx, x, p.contentY + mapHeight + p.gap, p.innerWidth, diagnosticHeight)
            }
            else -> {
                val outside = state == MapAvailability.OUTSIDE
                val heading = if (outside) "No dungeon map" else "No map information yet"
                val body = if (outside) "Enter a dungeon to view Noamm's available map information."
                    else "Noamm has not supplied map information for this run. The map updates as information becomes available."
                val message = Component.literal(body)
                val bodySize = if (p.compact) 12 else 16
                val titleLines = wrap(Component.literal(heading).withStyle(ChatFormatting.BOLD), p.innerWidth, 20)
                val bodyLines = wrap(message, p.innerWidth, bodySize)
                val messageHeight = titleLines.size * 24 + p.gap + bodyLines.size * bodySize * 3 / 2
                if (messageHeight > bodyHeight) {
                    sizeCorrection(ctx, x, p.contentY, p.innerWidth, bodyHeight)
                    return
                }
                val separation = if (messageHeight + 24 - p.gap <= bodyHeight) 24 else p.gap
                lines(ctx, titleLines, x, p.contentY, 20, 24, primary)
                lines(ctx, bodyLines, x, p.contentY + titleLines.size * 24 + separation,
                    bodySize, bodySize * 3 / 2, primary)
            }
        }
    }

    companion object {
        private var processDecisionLogs = 0
    }
}
