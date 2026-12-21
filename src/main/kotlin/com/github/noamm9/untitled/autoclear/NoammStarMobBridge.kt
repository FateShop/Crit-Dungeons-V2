package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.features.impl.dungeon.StarMobESP

/** Read-only pinned 1.3.7 entity IDs used by StarMobESP -> Box3D. Client thread only.
 * Null means ESP is disabled/unavailable; an empty set means it currently highlights no stars.
 * Never toggle upstream features or modify their cache.
 */
internal object NoammStarMobBridge {
    private val field by lazy {runCatching {
        StarMobESP::class.java.getDeclaredField("starMobs").apply {isAccessible=true}
    }.getOrNull()}
    private var warned=false
    fun snapshot():Set<Int>? {
        if(!StarMobESP.enabled)return null
        return runCatching {
            val ids=checkNotNull(field).get(null) as Set<*>
            ids.map {it as Int}.toSet()
        }.onFailure {
            if(!warned){warned=true;NoammAddons.logger.warn("[Crits Auto Clear] Pinned StarMobESP IDs unavailable; using nametag fallback",it)}
        }.getOrNull()
    }
}
