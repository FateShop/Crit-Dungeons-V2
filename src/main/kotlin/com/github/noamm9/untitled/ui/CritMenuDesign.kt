package com.github.noamm9.untitled.ui

import imgui.ImGui
import imgui.flag.ImGuiCol

/** Menu-only primitives: no game state or feature behavior belongs in this file. */
internal object CritMenuDesign {
    val accent = color(186, 151, 242)
    val text = color(230, 232, 242)
    val muted = color(144, 149, 171)
    val border = color(62, 67, 87)
    val card = color(38, 42, 57)
    val green = color(126, 215, 175)
    val s get() = CritImGuiBackend.scale
    private val switches = mutableMapOf<String, Float>()
    fun color(r: Int, g: Int, b: Int, a: Int = 255) = (a shl 24) or (b shl 16) or (g shl 8) or r
    fun label(value: String, x: Float, y: Float, tint: Int = text) = ImGui.getWindowDrawList().addText(x, y, tint, value)
    fun small(value: String, tint: Int = muted) {
        ImGui.pushFont(CritImGuiBackend.small)
        ImGui.textColored(tint, value)
        ImGui.popFont()
    }
    fun title(value: String) { ImGui.pushFont(CritImGuiBackend.heading); ImGui.text(value); ImGui.popFont() }
    fun line() { ImGui.spacing(); ImGui.separator(); ImGui.spacing() }
    fun transparentButton(id: String, w: Float, h: Float): Boolean {
        listOf(ImGuiCol.Button, ImGuiCol.ButtonHovered, ImGuiCol.ButtonActive).forEach { ImGui.pushStyleColor(it, 0) }
        val hit = ImGui.button("##$id", w, h)
        ImGui.popStyleColor(3)
        return hit
    }
    fun switch(id: String, value: Boolean): Boolean {
        val x = ImGui.getCursorScreenPosX(); val y = ImGui.getCursorScreenPosY()
        val clicked = transparentButton(id, 36 * s, 20 * s)
        val hovered = ImGui.isItemHovered()
        val target = if (value) 1f else 0f
        val t = switches.getOrDefault(id, target).let { it + (target - it) * (ImGui.getIO().deltaTime * 14).coerceIn(0f, 1f) }
        switches[id] = t
        val draw = ImGui.getWindowDrawList()
        val fill = color((68 + 112 * t).toInt(), (73 + 66 * t).toInt(), (94 + 143 * t).toInt())
        draw.addRectFilled(x, y, x + 36 * s, y + 20 * s, fill, 10 * s)
        draw.addCircleFilled(x + (10 + 16 * t) * s, y + 10 * s, 7 * s, color(242, 239, 250))
        if (hovered || ImGui.isItemFocused()) draw.addRect(x - s, y - s, x + 37 * s, y + 21 * s, accent, 11 * s)
        return clicked
    }
    fun icon(type: String, x: Float, y: Float, size: Float, tint: Int = muted) {
        val d = ImGui.getWindowDrawList()
        fun l(x1: Float, y1: Float, x2: Float, y2: Float) = d.addLine(x + x1 * size, y + y1 * size, x + x2 * size, y + y2 * size, tint, 1.4f * s)
        when (type) {
            "modules" -> for (i in 0..1) for (j in 0..1) d.addRect(x + i * .55f * size, y + j * .55f * size, x + (i * .55f + .38f) * size, y + (j * .55f + .38f) * size, tint, 2 * s)
            "route" -> { d.addCircle(x + .15f * size, y + .8f * size, .14f * size, tint); d.addCircle(x + .85f * size, y + .15f * size, .14f * size, tint); l(.28f,.8f,.65f,.8f); l(.65f,.8f,.65f,.15f); l(.65f,.15f,.71f,.15f) }
            "overview" -> { l(.05f,.45f,.5f,.05f); l(.5f,.05f,.95f,.45f); l(.2f,.32f,.2f,.95f); l(.2f,.95f,.8f,.95f); l(.8f,.95f,.8f,.32f) }
            "pulse" -> { l(0f,.55f,.25f,.55f); l(.25f,.55f,.4f,.1f); l(.4f,.1f,.6f,.9f); l(.6f,.9f,.75f,.55f); l(.75f,.55f,1f,.55f) }
            "close" -> { l(.2f,.2f,.8f,.8f); l(.2f,.8f,.8f,.2f) }
            "search" -> { d.addCircle(x + .4f * size, y + .4f * size, .3f * size, tint); l(.64f,.64f,.95f,.95f) }
            "settings" -> { d.addCircle(x + size/2,y + size/2,size*.28f,tint); l(.5f,0f,.5f,.18f); l(.5f,.82f,.5f,1f); l(0f,.5f,.18f,.5f); l(.82f,.5f,1f,.5f) }
            else -> { l(.5f,0f,1f,.5f); l(1f,.5f,.5f,1f); l(.5f,1f,0f,.5f); l(0f,.5f,.5f,0f); l(.5f,.2f,.5f,.8f) }
        }
    }
}
