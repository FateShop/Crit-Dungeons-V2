package crit

import com.github.noamm9.untitled.features.impl.critaddons.MapFit
import com.github.noamm9.untitled.features.impl.critaddons.MapPanel
import com.github.noamm9.untitled.features.impl.critaddons.withMapStack
import com.github.noamm9.untitled.features.impl.critaddons.MapContract
import com.github.noamm9.untitled.features.impl.critaddons.MapHitSnapshot
import com.github.noamm9.untitled.crit.control.SessionState
import com.github.noamm9.untitled.crit.movement.TravelRoom
import com.github.noamm9.untitled.crit.movement.TravelEnqueueResult
import kotlin.math.abs

fun runMapLayout() {
    for ((width, height) in listOf(1920 to 1080, 960 to 540, 640 to 360, 427 to 240, 320 to 180, 160 to 90)) {
        val panel = MapPanel(width, height)
        check(panel.width % 4 == 0 && panel.height % 4 == 0)
        check(panel.width <= 360 && panel.width <= width * .75)
        check(panel.height <= 360 && panel.height <= height * .75)
        check(abs(panel.x - (width - panel.width) / 2f) <= .5f)
        check(abs(panel.y - (height - panel.height) / 2f) <= .5f)
        check(panel.x > 0 && panel.y > 0)
        val bodyHeight = panel.contentHeight(3)
        if (bodyHeight <= 0) continue // Production uses the size correction and native keyboard exits.
        for (bounds in listOf(128f to 128f, 128f to 140f, 200f to 100f)) {
            val fit = MapFit.inside(panel.x + panel.padding, panel.contentY, panel.innerWidth, bodyHeight, bounds)
            val usedWidth = bounds.first * fit.scale
            val usedHeight = bounds.second * fit.scale
            check(usedWidth <= panel.innerWidth + .001f && usedHeight <= bodyHeight + .001f)
            check(abs((fit.x - panel.x - panel.padding) * 2 + usedWidth - panel.innerWidth) < .001f)
            check(abs((fit.y - panel.contentY) * 2 + usedHeight - bodyHeight) < .001f)
        }
    }
    check(MapPanel(960, 540).width == 360)
    check(MapPanel(160, 90).contentHeight(3) <= 0)
    val events = mutableListOf<String>()
    val failure = runCatching {
        withMapStack({ events += "resolution+" }, { events += "resolution-" }) {
            withMapStack({ events += "pose+" }, { events += "pose-" }) { error("renderer failure") }
        }
    }
    check(failure.isFailure)
    check(events == listOf("resolution+", "pose+", "pose-", "resolution-"))
    check(runCatching { MapFit.inside(0, 0, 100, 100, Float.NaN to 128f) }.isFailure)

    // A two-cell room's actual connector is clickable; the absent lower-right tile is not.
    val room = TravelRoom("observed-L", "Observed L room")
    val areas = listOf(
        MapContract.roomArea(room, 0, 0, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 1, 0, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 2, 0, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 0, 1, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 0, 2, 16, 4, 6f, 6f))
    val state = SessionState(runEpoch = 7, executionGeneration = 3)
    for (bounds in listOf(128f to 128f, 128f to 140f)) {
        for ((w, h) in listOf(960 to 540, 427 to 240)) {
            val fit = MapFit.inside(10, 20, w / 2, h / 2, bounds)
            val snapshot = MapHitSnapshot(7, 3, w, h, bounds.second == 140f, fit, areas)
            fun hit(localX: Double, localY: Double) = MapContract.dispatchTravel(snapshot,
                fit.x + localX * fit.scale, fit.y + localY * fit.scale, 0, false, false,
                state, w, h, bounds.second == 140f) { selected, epoch, generation ->
                    check(selected == room && epoch == 7L && generation == 3L)
                    TravelEnqueueResult(true, 1, "observed-request")
                }
            check(hit(24.0, 10.0)?.accepted == true) { "Actual horizontal separator must select the same room" }
            check(hit(10.0, 24.0)?.accepted == true)
            check(hit(30.0, 30.0) == null) { "L-room bounding-box hole cannot enqueue guessed geometry" }
            check(hit(5.0, 10.0) == null) { "Noamm start-corner margin is not a room" }
        }
    }
}
