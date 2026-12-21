package com.github.noamm9.untitled.ui

/** A Minecraft Screen may host the shared ImGui backend without owning another native context. */
interface CritImGuiSurface {
    val uiScaleMultiplier:Float get()=1f
    fun drawImGui()
    fun applyPendingAction() {}
}
