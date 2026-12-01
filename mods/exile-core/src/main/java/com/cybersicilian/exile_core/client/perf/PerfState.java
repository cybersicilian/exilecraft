package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.PerfTier;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.neoforged.fml.loading.FMLPaths;

/**
 * The player's graphics choice, kept in {@code config/exile_core/graphics.json}: Auto or a fixed tier, the tier in
 * force (Auto's pick after any step-downs), the machine Auto last looked at, and the settings the player set by hand.
 * No file means a first launch.
 *
 * @param auto        Auto is on: it picked {@code tier} and may step it down
 * @param tier        the tier in force
 * @param detected    what Auto picked from the hardware, before any step-down
 * @param fingerprint the machine Auto looked at ({@link HardwareProbe#fingerprint})
 * @param applied     every setting's value right after the last profile was applied ({@link PerfSettings})
 * @param pinned      the settings the player changed since, which Auto leaves alone until a fixed profile is picked
 */
record PerfState(boolean auto, PerfTier tier, PerfTier detected, String fingerprint, Map<String, String> applied,
                 Set<String> pinned) {
    PerfState {
        applied = Map.copyOf(applied);
        pinned = Set.copyOf(pinned);
    }
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** The file's shape: plain strings, so a hand edit with a bad tier name falls back instead of crashing. */
    private record Stored(boolean auto, String tier, String detected, String fingerprint, Map<String, String> applied,
                          List<String> pinned) {}

    static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ExileCore.MODID).resolve("graphics.json");
    }

    /** The saved state, or null on a first launch (or an unreadable file, which Auto then rewrites). */
    static PerfState load() {
        Path f = file();
        if (!Files.isRegularFile(f)) return null;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            Stored s = GSON.fromJson(r, Stored.class);
            PerfTier tier = s == null ? null : PerfTier.byId(s.tier());
            if (tier == null) return null;
            PerfTier detected = PerfTier.byId(s.detected());
            return new PerfState(s.auto(), tier, detected == null ? tier : detected, s.fingerprint() == null ? "" : s.fingerprint(),
                    s.applied() == null ? Map.of() : s.applied(), s.pinned() == null ? Set.of() : new TreeSet<>(s.pinned()));
        } catch (IOException | RuntimeException e) {
            ExileCore.LOGGER.warn("Graphics: can't read {} ({}); detecting again", f, e.getMessage());
            return null;
        }
    }

    void save() {
        Path f = file();
        try {
            Files.createDirectories(f.getParent());
            Files.writeString(f, GSON.toJson(new Stored(auto, tier.id(), detected.id(), fingerprint, applied, List.copyOf(new TreeSet<>(pinned)))), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Graphics: can't write {}: {}", f, e.getMessage());
        }
    }
}
