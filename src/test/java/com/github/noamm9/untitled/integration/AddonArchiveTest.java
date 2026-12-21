package com.github.noamm9.untitled.integration;

import com.github.noamm9.lib.io.github.classgraph.ClassGraph;
import com.github.noamm9.lib.io.github.classgraph.ClassInfoList;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.jar.JarFile;

/** Check the packaged mod, without initializing Minecraft or any feature singleton. */
public final class AddonArchiveTest {
    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static JsonObject json(JarFile jar, String path) throws IOException {
        try (var input = new InputStreamReader(jar.getInputStream(jar.getJarEntry(path)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(input).getAsJsonObject();
        }
    }

    private static void compare(JsonObject baseline, String kind, TreeSet<String> actual) {
        var expected = new TreeSet<String>();
        baseline.getAsJsonArray(kind).forEach(name -> expected.add(name.getAsString()));
        require(actual.equals(expected), kind + " changed. Expected " + expected + ", found " + actual);
    }

    private static void discovery(JsonObject baseline, String kind, ClassInfoList candidates, Path archive) {
        var addon = candidates.filter(info -> archive.toFile().equals(info.getClasspathElementFile()));
        compare(baseline, kind, new TreeSet<>(addon.getNames()));
        for (var info : addon) require(info.hasDeclaredField("INSTANCE"), "Missing singleton " + info);
    }

    public static void main(String[] args) throws Exception {
        var archive = Path.of(args[0]);
        JsonObject baseline;
        try (var input = new InputStreamReader(AddonArchiveTest.class.getResourceAsStream("/addon-discovery.json"),
                StandardCharsets.UTF_8)) {
            baseline = JsonParser.parseReader(input).getAsJsonObject();
        }
        try (var jar = new JarFile(archive.toFile())) {
            var mod = json(jar, "fabric.mod.json");
            require(mod.get("id").getAsString().equals("untitled"), "Saved addon identity changed");
            var depends = mod.getAsJsonObject("depends");
            require(depends.get("noammaddons").getAsString().equals(args[1]), "Wrong Noamm version");
            require(depends.get("minecraft").getAsString().equals(args[2]), "Wrong Minecraft version");
            var entry = mod.getAsJsonObject("entrypoints").getAsJsonArray("client").get(0)
                .getAsJsonObject().get("value").getAsString();
            for (var path : new String[]{entry.replace('.', '/') + ".class", mod.get("icon").getAsString(),
                    "assets/untitled/fonts/Roboto-Medium.ttf", "assets/untitled/fonts/LICENSE-Roboto.txt",
                    "crits-build.properties", "crits-dev-restart.ps1"}) {
                require(jar.getJarEntry(path) != null, "Missing " + path);
            }
            var manifest = json(jar, mod.getAsJsonArray("mixins").get(0).getAsString());
            var base = manifest.get("package").getAsString().replace('.', '/') + "/";
            var mixins = new TreeSet<String>();
            for (var group : new String[]{"mixins", "client"}) {
                for (var name : manifest.getAsJsonArray(group)) {
                    require(mixins.add(name.getAsString()), "Duplicate mixin " + name);
                    require(jar.getJarEntry(base + name.getAsString() + ".class") != null, "Missing mixin " + name);
                }
            }
            compare(baseline, "mixins", mixins);
            require(jar.getJarEntry("com/github/noamm9/NoammAddons.class") == null, "Bundled upstream classes");
            require(mod.getAsJsonArray("jars").size() == 5, "Expected five ImGui libraries");
            for (var nested : mod.getAsJsonArray("jars")) {
                var path = nested.getAsJsonObject().get("file").getAsString();
                require(path.startsWith("META-INF/jars/imgui-java-") && jar.getJarEntry(path) != null, path);
            }
        }
        var upstream = ClassGraph.class.getProtectionDomain().getCodeSource().getLocation();
        try (var scan = new ClassGraph().enableClasspathEntries(archive.toFile(), upstream)
                .enableClassInfo().ignoreClassVisibility().enableFieldInfo().ignoreFieldVisibility()
                .enableMethodInfo().ignoreMethodVisibility()
                .acceptPackages("com.github.noamm9").rejectPackages("com.github.noamm9.lib").scan()) {
            var provider = scan.getClassInfo("com.github.noamm9.untitled.commands.CritCommands");
            require(provider != null && provider.getClasspathElementFile().equals(archive.toFile()),
                "Expected command provider from the packaged addon");
            require(scan.getClassInfo("com.github.noamm9.features.impl.misc.ZeroPingCamera") != null,
                "Expected the cheat variant");
            var dungeon = "com.github.noamm9.features.impl.dungeon.";
            require(scan.getClassInfo(dungeon + "StarMobESP").hasDeclaredField("starMobs"), "StarMobESP changed");
            var camp = scan.getClassInfo(dungeon + "BloodCamp");
            for (var field : new String[]{"moveTimes", "killTimerEnd", "mobSkulls", "watcherSkulls",
                    "bloodTb$delegate", "bloodMobs", "bloodCamp$delegate", "pingCompensation$delegate"}) {
                require(camp.hasDeclaredField(field), "Missing BloodCamp." + field);
            }
            require(camp.hasDeclaredMethod("getTicksLeft") && camp.hasDeclaredMethod("getEndBox"),
                "BloodCamp timing or geometry helper changed");
            var entity = scan.getClassInfo(dungeon + "BloodCamp$BloodEntity");
            for (var method : new String[]{"getEndVector", "getStarted", "getTbClicked"}) {
                require(entity.hasDeclaredMethod(method), "Missing BloodEntity." + method);
            }
            discovery(baseline, "features.Feature", scan.getAllSubclasses("com.github.noamm9.features.Feature"), archive);
            for (var type : new String[]{"ISelfInit", "ICommandProvider", "ICustomMenu"}) {
                var kind = "init.types." + type;
                discovery(baseline, kind, scan.getAllClassesImplementing("com.github.noamm9." + kind), archive);
            }
        }
        System.out.println("Archive verified: metadata, assets, mixins, ImGui, 18 features, 18 services, one command provider.");
    }
}
