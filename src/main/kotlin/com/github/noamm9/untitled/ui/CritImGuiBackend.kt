package com.github.noamm9.untitled.ui

import com.github.noamm9.NoammAddons
import com.mojang.blaze3d.opengl.GlTexture
import imgui.ImGui
import imgui.ImFont
import imgui.ImFontConfig
import imgui.flag.ImGuiCol
import imgui.flag.ImGuiConfigFlags
import imgui.glfw.ImGuiImplGlfw
import imgui.gl3.ImGuiImplGl3
import imgui.internal.ImGuiContext
import org.lwjgl.opengl.GL30.*
import org.lwjgl.opengl.GL11.*

/** Own ImGui context, no installed GLFW callbacks and no changes to Minecraft's renderer choice. */
object CritImGuiBackend {
    private var context: ImGuiContext? = null
    private val platform by lazy { ImGuiImplGlfw() }
    private val renderer by lazy { ImGuiImplGl3() }
    private var framebuffer = 0
    private var failed = false
    private var baseStyle=emptyList<Pair<java.lang.reflect.Method,Any>>()
    private fun captureStyle() {
        val style=ImGui.getStyle()
        baseStyle=style.javaClass.methods.mapNotNull {getter->
            if(!getter.name.startsWith("get")||getter.parameterCount!=0)return@mapNotNull null
            val type=getter.returnType
            if(type!=Float::class.javaPrimitiveType&&type!=Int::class.javaPrimitiveType&&type!=Boolean::class.javaPrimitiveType&&type!=imgui.ImVec2::class.java)return@mapNotNull null
            val setter=runCatching {style.javaClass.getMethod("set"+getter.name.removePrefix("get"),type)}.getOrNull() ?: return@mapNotNull null
            val value=getter.invoke(style)
            setter to if(value is imgui.ImVec2)imgui.ImVec2(value.x,value.y)else value
        }
    }
    private fun applyStyleScale(value:Float) {
        val style=ImGui.getStyle()
        baseStyle.forEach {(setter,base)->setter.invoke(style,base)}
        style.scaleAllSizes(value)
        style.setWindowMinSize(style.windowMinSizeX.coerceAtLeast(1f),style.windowMinSizeY.coerceAtLeast(1f))
        scale=value
    }
    fun verifyStyleScaling() {
        check(java.lang.Boolean.getBoolean("crits.menuPreview"))
        val previous=ImGui.getCurrentContext();val original=scale
        try {
            ImGui.setCurrentContext(context)
            repeat(1000){applyStyleScale(if(it%2==0).1f else 1.3f);check(ImGui.getStyle().windowMinSizeX>=1f&&ImGui.getStyle().windowMinSizeY>=1f)}
            applyStyleScale(original)
            NoammAddons.logger.info("Task HUD scaling: 1000 menu/HUD scale transitions passed")
        }finally{ImGui.setCurrentContext(previous)}
    }
    var failureMessage: String? = null
        private set
    lateinit var heading: ImFont
        private set
    lateinit var small: ImFont
        private set
    var scale = 1f
        private set
    var hudCapturesInput=false
        private set

    private fun initialize() {
        context = ImGui.createContext()
        val io = ImGui.getIO()
        io.iniFilename = null
        io.addConfigFlags(ImGuiConfigFlags.NavEnableKeyboard)
        io.addConfigFlags(ImGuiConfigFlags.NoMouseCursorChange)
        val bytes = checkNotNull(javaClass.getResourceAsStream("/assets/untitled/fonts/Roboto-Medium.ttf")).use { it.readBytes() }
        val config = ImFontConfig()
        config.oversampleH = 3; config.oversampleV = 3
        io.fonts.addFontFromMemoryTTF(bytes, 16f, config)
        heading = io.fonts.addFontFromMemoryTTF(bytes, 22f, config)
        small = io.fonts.addFontFromMemoryTTF(bytes, 13f, config)
        config.destroy()
        check(platform.init(NoammAddons.mc.window.handle(), false))
        check(renderer.init("#version 330 core"))
        framebuffer = glGenFramebuffers()
        ImGui.styleColorsDark()
        val style = ImGui.getStyle()
        style.windowPadding = imgui.ImVec2(18f, 18f)
        style.framePadding = imgui.ImVec2(10f, 7f)
        style.itemSpacing = imgui.ImVec2(10f, 10f)
        style.windowRounding = 14f; style.childRounding = 10f
        style.frameRounding = 7f; style.popupRounding = 9f
        style.scrollbarRounding = 8f; style.grabRounding = 5f
        style.windowBorderSize = 0f
        style.childBorderSize = 1f
        style.scrollbarSize = 5f
        style.antiAliasedFill = true; style.antiAliasedLines = true
        fun color(id: Int, r: Int, g: Int, b: Int, a: Int = 255) = style.setColor(id, r, g, b, a)
        color(ImGuiCol.WindowBg, 24, 27, 37); color(ImGuiCol.ChildBg, 31, 34, 47)
        color(ImGuiCol.PopupBg, 37, 40, 55); color(ImGuiCol.Text, 229, 230, 240)
        color(ImGuiCol.TextDisabled, 140, 145, 166); color(ImGuiCol.Border, 59, 63, 81, 160)
        color(ImGuiCol.FrameBg, 42, 46, 62); color(ImGuiCol.FrameBgHovered, 49, 52, 72)
        color(ImGuiCol.FrameBgActive, 62, 50, 89)
        color(ImGuiCol.Button, 48, 51, 69); color(ImGuiCol.ButtonHovered, 64, 61, 88)
        color(ImGuiCol.ButtonActive, 79, 65, 110)
        color(ImGuiCol.Header, 62, 46, 94); color(ImGuiCol.HeaderHovered, 78, 57, 114)
        color(ImGuiCol.HeaderActive, 99, 70, 145)
        color(ImGuiCol.CheckMark, 178, 142, 255); color(ImGuiCol.SliderGrab, 163, 123, 244)
        color(ImGuiCol.SliderGrabActive, 197, 168, 255); color(ImGuiCol.Separator, 47, 48, 65)
        color(ImGuiCol.Tab, 33, 32, 49); color(ImGuiCol.TabActive, 74, 52, 111)
        color(ImGuiCol.TabHovered, 89, 62, 134); color(ImGuiCol.NavHighlight, 178, 142, 255)
        captureStyle()
        NoammAddons.logger.info("Crit menu: Dear ImGui OpenGL backend initialized")
    }

    @JvmStatic fun render() {
        val mc = NoammAddons.mc
        val screen = mc.gui.screen() as? CritImGuiSurface
        val hud=(mc.level!=null||TaskStatusOverlay.preview)&&TaskStatusOverlay.visible()
        if(screen==null&&!hud)return
        if (failed) return
        val target = mc.gameRenderer.mainRenderTarget()
        val texture = target.colorTexture as? GlTexture ?: run {
            failureMessage = "The ImGui menu needs OpenGL. Select Prefer OpenGL in Video Settings, then restart Minecraft."
            return
        }
        val previous = ImGui.getCurrentContext()
        var previousFramebuffer = -1
        try {
            if (context == null) initialize()
            ImGui.setCurrentContext(context)
            platform.newFrame(); renderer.newFrame()
            val io = ImGui.getIO()
            val nextScale = if(screen!=null)(minOf((io.displaySizeX - 48) / 1280f, (io.displaySizeY - 48) / 780f) * screen.uiScaleMultiplier).coerceIn(0.1f, 1.75f)
                else (io.displaySizeY/1000f).coerceIn(.7f,1.3f)*com.github.noamm9.untitled.features.impl.untitled.TaskStatusHud.size()
            if(nextScale!=scale)applyStyleScale(nextScale)
            io.fontGlobalScale = scale
            ImGui.newFrame()
            if(hud)TaskStatusOverlay.draw()
            screen?.drawImGui()
            ImGui.render()
            hudCapturesInput=screen==null&&hud&&(io.wantCaptureMouse||io.wantCaptureKeyboard)
            previousFramebuffer = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING)
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, framebuffer)
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture.glId(), 0)
            check(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE)
            renderer.renderDrawData(ImGui.getDrawData())
        } catch (error: Throwable) {
            failed = true
            failureMessage = "ImGui could not initialize. See latest.log; existing /crit etherwarp commands still work."
            NoammAddons.logger.error("Crit ImGui rendering failed", error)
        } finally {
            if (previousFramebuffer >= 0) glBindFramebuffer(GL_DRAW_FRAMEBUFFER, previousFramebuffer)
            ImGui.setCurrentContext(previous)
        }
        // UI actions run after ImGui has balanced its frame and restored GL state.
        screen?.applyPendingAction()
    }

    fun input(action: (ImGuiImplGlfw, Long) -> Unit) {
        if (context == null || failed) return
        val previous = ImGui.getCurrentContext()
        try { ImGui.setCurrentContext(context); action(platform, NoammAddons.mc.window.handle()) }
        finally { ImGui.setCurrentContext(previous) }
    }

    fun releaseInput() = input { _, _ ->
        ImGui.getIO().clearEventsQueue()
        for (button in 0..4) ImGui.getIO().addMouseButtonEvent(button, false)
        ImGui.getIO().addFocusEvent(false)
        org.lwjgl.glfw.GLFW.glfwSetCursor(NoammAddons.mc.window.handle(), 0L)
    }

    fun shutdown() {
        val owned = context ?: return
        val previous = ImGui.getCurrentContext()
        try {
            ImGui.setCurrentContext(owned)
            renderer.shutdown()
            platform.shutdown()
            if (framebuffer != 0) glDeleteFramebuffers(framebuffer)
            ImGui.destroyContext(owned)
        } finally {
            context = null; framebuffer = 0
            ImGui.setCurrentContext(if (previous?.ptr == owned.ptr) null else previous)
        }
    }
}
