package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.Route
import com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.Status
import com.github.noamm9.untitled.etherwarp.core.EtherwarpWorldSnapshot
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block

/** Formats planner results without reading live client or feature state. */
internal object EtherwarpReport {
    fun status(result: Route): String = when (result.status()) {
        Status.OPTIMAL_PROVEN -> "OPTIMAL · ${result.detail()}"
        Status.ROUTE_FOUND_UNVERIFIED -> "UNVERIFIED · ${result.steps().size} teleports"
        else -> {
            val hint = when {
                result.detail().startsWith("No route found") ->
                    "No sampled route: check loaded terrain, snapshot bounds, and doorway visibility. More time alone will not change this result."
                result.detail().contains("budget") || result.detail().contains("interrupted") ->
                    "Search interrupted; check work limits."
                else -> "Check the target and captured terrain."
            }
            "SEARCH_INCOMPLETE · ${result.detail()} (${result.expanded()} nodes, ${result.rays()} rays). $hint"
        }
    }

    fun route(current: Route, emit: (String) -> Unit) {
        emit("${current.status()}: ${current.detail()}")
        current.steps().forEachIndexed { index, aim ->
            emit("${index + 1}: block=${aim.target()} aim=${aim.point()} yaw=${aim.rotation().yaw()} " +
                "pitch=${aim.rotation().pitch()} landing=${aim.landing()}")
        }
    }

    fun map(known: EtherwarpWorldSnapshot, goal: Block?, sections: Int, pending: Int): String =
        "Recorded $sections sections (${known.cellCount()} cells); $pending pending. " +
            "Target recorded: ${goal != null && known.get(goal).known()}. History is retained until disable, world change, or a new dungeon run."
}
