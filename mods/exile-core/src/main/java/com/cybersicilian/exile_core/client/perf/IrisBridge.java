package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;

/**
 * Shaders on or off through Iris's public API, and a shader pack profile (Exile Lantern's CANDLE, LANTERN, HEARTH,
 * STARGLASS) by writing that profile's option values into the pack's option file ({@code shaderpacks/<pack>.txt}),
 * which Iris reads when it loads the pack. Works for any pack whose {@code shaders.properties} declares
 * {@code profile.<NAME>} lines. Also lists the shader packs and chooses one, for the Ledger's Video pages (Iris's own
 * classes, not its api.v0, which cannot choose a pack). Only loaded when Iris is ({@link PerfApplier}).
 */
final class IrisBridge {
    private IrisBridge() {}

    /** Iris's shader pack screen, coming back to {@code parent}. */
    static net.minecraft.client.gui.screens.Screen screen(net.minecraft.client.gui.screens.Screen parent) {
        return IrisApi.getInstance().openMainIrisScreenObj(parent) instanceof net.minecraft.client.gui.screens.Screen s ? s : null;
    }

    static boolean shadersOn() {
        return IrisApi.getInstance().getConfig().areShadersEnabled();
    }

    static void shaders(boolean on) {
        if (on != shadersOn()) IrisApi.getInstance().getConfig().setShadersEnabledAndApply(on);
    }

    /** The shader packs in the shaderpacks folder, by file name. */
    static java.util.List<String> packs() {
        try {
            return net.irisshaders.iris.Iris.getShaderpacksDirectoryManager().enumerate();
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't list shader packs: {}", e.getMessage());
            return java.util.List.of();
        }
    }

    /** The pack Iris loads, or "" for none. */
    static String pack() { return net.irisshaders.iris.Iris.getIrisConfig().getShaderPackName().orElse(""); }

    /** Chooses a pack, turns shaders on and loads it (what Iris's own screen does on Apply). */
    static void choose(String pack) {
        var config = net.irisshaders.iris.Iris.getIrisConfig();
        config.setShaderPackName(pack);
        config.setShadersEnabled(true);
        try {
            config.save();
            net.irisshaders.iris.Iris.reload();
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't load shader pack {}: {}", pack, e.getMessage());
        }
    }

    static java.nio.file.Path folder() { return net.irisshaders.iris.Iris.getShaderpacksDirectory(); }

    /** Turns shaders on or off and, when on, sets the pack's profile; reloads Iris only when something changed. */
    static void apply(boolean shaders, String profile) {
        boolean profileChanged = shaders && !profile.isEmpty() && writeProfile(profile);
        if (shaders != shadersOn() || (shaders && profileChanged)) {
            IrisApi.getInstance().getConfig().setShadersEnabledAndApply(shaders);
        }
    }

    /** Writes the selected pack's profile into its option file; true when that changed the file. */
    private static boolean writeProfile(String profile) {
        Path game = Minecraft.getInstance().gameDirectory.toPath();
        String pack = selectedPack(game.resolve("config").resolve("iris.properties"));
        if (pack.isEmpty()) return false;
        Path packPath = game.resolve("shaderpacks").resolve(pack);
        Properties profiles = shaderProperties(packPath);
        Properties values = new Properties();
        expand(profiles, profile, values, new HashSet<>());
        if (values.isEmpty()) {
            ExileCore.LOGGER.warn("Graphics: shader pack {} has no profile {}", pack, profile);
            return false;
        }
        Path options = game.resolve("shaderpacks").resolve(pack + ".txt");
        Properties current = read(options);
        boolean changed = false;
        for (String k : values.stringPropertyNames()) {
            if (!values.getProperty(k).equals(current.getProperty(k))) changed = true;
            current.setProperty(k, values.getProperty(k));
        }
        if (!changed) return false;
        try (Writer w = Files.newBufferedWriter(options, StandardCharsets.UTF_8)) {
            current.store(w, null);
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't write {}: {}", options, e.getMessage());
            return false;
        }
        return true;
    }

    /**
     * One profile line: {@code OPTION} sets it on, {@code !OPTION} off, {@code OPTION:value} sets a value and
     * {@code profile.OTHER} takes another profile's values first (as OptiFine and Iris read them).
     */
    static void expand(Properties profiles, String name, Properties into, Set<String> seen) {
        String line = profiles.getProperty("profile." + name);
        if (line == null || !seen.add(name)) return;
        for (String token : line.trim().split("\\s+")) {
            if (token.isEmpty()) continue;
            if (token.startsWith("profile.")) expand(profiles, token.substring("profile.".length()), into, seen);
            else if (token.startsWith("!")) into.setProperty(token.substring(1), "false");
            else if (token.contains(":")) into.setProperty(token.substring(0, token.indexOf(':')), token.substring(token.indexOf(':') + 1));
            else into.setProperty(token, "true");
        }
    }

    private static String selectedPack(Path irisProperties) {
        return read(irisProperties).getProperty("shaderPack", "").trim();
    }

    private static Properties shaderProperties(Path pack) {
        Properties p = new Properties();
        try {
            if (Files.isDirectory(pack)) {
                Path f = pack.resolve("shaders").resolve("shaders.properties");
                if (Files.isRegularFile(f)) try (InputStream in = Files.newInputStream(f)) { p.load(in); }
            } else if (Files.isRegularFile(pack)) {
                try (ZipFile zip = new ZipFile(pack.toFile())) {
                    ZipEntry e = zip.getEntry("shaders/shaders.properties");
                    if (e != null) try (InputStream in = zip.getInputStream(e)) { p.load(in); }
                }
            }
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't read shader pack {}: {}", pack, e.getMessage());
        }
        return p;
    }

    private static Properties read(Path f) {
        Properties p = new Properties();
        if (Files.isRegularFile(f)) {
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException e) {
                ExileCore.LOGGER.warn("Graphics: can't read {}: {}", f, e.getMessage());
            }
        }
        return p;
    }
}
