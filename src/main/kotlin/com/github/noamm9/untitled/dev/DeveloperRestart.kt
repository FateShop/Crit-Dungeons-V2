package com.github.noamm9.untitled.dev

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.utils.ChatUtils
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Explicit developer command only. No automatic restarts or private launcher-account handling. */
object DeveloperRestart:com.github.noamm9.init.types.ISelfInit {
    private val helperBytes=DeveloperRestart::class.java.getResourceAsStream("/crits-dev-restart.ps1")?.use {it.readAllBytes()}
        ?: error("Restart helper resource missing")
    override fun init() {Class.forName(PrismRestartPlan::class.java.name)}
    private val worker=Executors.newSingleThreadExecutor {Thread(it,"Crits-Developer-Restart").apply {isDaemon=true}}
    private val busy=AtomicBoolean(false)
    @Volatile private var status="Idle. /crit dev restart check validates without restarting."
    private fun message(text:String)=ChatUtils.modMessage("[Crits Dev] $text")
    fun report()=message(status)
    private fun launcher():Path {
        val candidates=mutableListOf<Path>()
        var parent=ProcessHandle.current().parent().orElse(null)
        repeat(8) {
            parent?.info()?.command()?.orElse(null)?.let {path->
                if(Path.of(path).fileName.toString().equals("prismlauncher.exe",true))candidates.add(Path.of(path))
            }
            parent=parent?.parent()?.orElse(null)
        }
        System.getenv("LOCALAPPDATA")?.let {candidates.add(Path.of(it,"Programs","PrismLauncher","prismlauncher.exe"))}
        System.getenv("ProgramFiles")?.let {candidates.add(Path.of(it,"PrismLauncher","prismlauncher.exe"))}
        return candidates.firstOrNull {Files.isRegularFile(it)} ?: error("Prism Launcher executable not found; Minecraft will remain open")
    }
    fun request(hypixel:Boolean=false,check:Boolean=false, installStagedUpdate:Boolean=true, restartLauncher:Boolean=false) {
        if(!busy.compareAndSet(false,true)){message("A restart/check is already pending");return}
        status=if(check)"Checking Prism restart setup" else "Preparing clean restart"
        message(status)
        worker.execute {
            var helper:Process?=null
            try {
                check(System.getProperty("os.name").startsWith("Windows",true)){"Developer restart currently supports Windows only"}
                val plan=PrismRestartPlan.resolve(FabricLoader.getInstance().gameDir,launcher())
                val directory=FabricLoader.getInstance().configDir.resolve("crits-addons/dev")
                Files.createDirectories(directory)
                val script=directory.resolve("restart-prism.ps1")
                Files.write(script,helperBytes)
                val id=java.util.UUID.randomUUID().toString()
                val log=directory.resolve("restart-$id.log")
                val ready=directory.resolve("restart-$id.ready")
                val go=directory.resolve("restart-$id.go")
                Files.writeString(log,"${Instant.now()} build=${AutomationJournal.buildId()} instance=${plan.instanceId()}\n")
                val powershell=Path.of(requireNotNull(System.getenv("SystemRoot")),"System32","WindowsPowerShell","v1.0","powershell.exe")
                check(Files.isRegularFile(powershell)){"Windows PowerShell is missing"}
                val arguments=plan.helperArguments(powershell,script,ProcessHandle.current().pid(),log,ready,go,hypixel,check).toMutableList()
                if (restartLauncher) arguments.add("-RestartLauncher")
                val staged=directory.resolve("staged/Untitled-1.0.jar")
                if(installStagedUpdate && Files.isRegularFile(staged)) {
                    val active=FabricLoader.getInstance().getModContainer("untitled").orElseThrow().origin.paths.singleOrNull()
                        ?: error("Cannot identify the running addon JAR")
                    val hash=java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(staged))
                    arguments.addAll(listOf("-StagedJar",staged.toString(),"-ActiveJar",active.toString(),"-ExpectedSha256",java.util.HexFormat.of().formatHex(hash)))
                }
                helper=ProcessBuilder(arguments)
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start()
                if(check) {
                    check(helper.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)){"Restart helper validation timed out; see $log"}
                    check(helper.exitValue()==0){"Restart helper validation failed; see $log"}
                    status="Validated instance ${plan.instanceId()}; no restart performed. Log: $log"
                    NoammAddons.mc.execute {message(status)}
                } else {
                    val deadline=System.nanoTime()+10_000_000_000
                    while(!Files.exists(ready)&&helper.isAlive&&System.nanoTime()<deadline)Thread.sleep(100)
                    check(Files.exists(ready)&&helper.isAlive){"Restart helper did not become ready; Minecraft kept open. See $log"}
                    status="Restarting Prism instance ${plan.instanceId()}${if(hypixel)" and joining Hypixel" else ""}. Log: $log"
                    NoammAddons.logger.info("[Crits Dev] $status")
                    NoammAddons.mc.execute {
                        try {
                            // Only a validated, ready helper can authorize clean client shutdown.
                            Files.writeString(go,"GO")
                            NoammAddons.mc.stop()
                        } catch(e:Exception) {
                            helper.destroy();busy.set(false);status="Restart canceled: ${e.message}";message(status)
                        }
                    }
                }
            } catch(e:Exception) {
                helper?.takeIf {it.isAlive}?.destroy()
                status="Restart/check failed: ${e.message}"
                NoammAddons.logger.warn("[Crits Dev] $status",e)
                NoammAddons.mc.execute {message(status)}
            } finally {if(check || !status.startsWith("Restarting Prism"))busy.set(false)}
        }
    }
}
