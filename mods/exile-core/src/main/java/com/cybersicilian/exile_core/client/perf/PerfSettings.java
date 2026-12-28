package com.cybersicilian.exile_core.client.perf;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.neoforged.fml.ModList;

/**
 * The single settings a graphics profile sets, by key, as text: what a profile wants and what the game has now. Auto
 * compares the two with {@link com.cybersicilian.exile.rules.perf.ManualPins} to find the ones the player changed.
 * Sodium's leaves and weather and Iris's shaders are listed only while those mods are loaded.
 */
final class PerfSettings {
    static final String LEAVES = "leaves";
    static final String WEATHER = "weather";
    static final String SHADERS = "shaders";

    private PerfSettings() {}

    /** One vanilla video option and the profile field that sets it. */
    private record Vanilla<T>(String key, Function<Options, OptionInstance<T>> option, Function<PerfProfiles.Profile, T> wanted) {
        String now(Options o) {
            return text(option.apply(o).get());
        }

        void set(Options o, PerfProfiles.Profile p) {
            option.apply(o).set(wanted.apply(p));
        }
    }

    private static final List<Vanilla<?>> VANILLA = List.of(
            new Vanilla<>("render_distance", Options::renderDistance, PerfProfiles.Profile::renderDistance),
            new Vanilla<>("simulation_distance", Options::simulationDistance, PerfProfiles.Profile::simulationDistance),
            new Vanilla<>("graphics", Options::graphicsMode, PerfProfiles.Profile::graphics),
            new Vanilla<>("smooth_lighting", Options::ambientOcclusion, PerfProfiles.Profile::smoothLighting),
            new Vanilla<>("biome_blend", Options::biomeBlendRadius, PerfProfiles.Profile::biomeBlend),
            new Vanilla<>("particles", Options::particles, PerfProfiles.Profile::particles),
            new Vanilla<>("entity_distance", Options::entityDistanceScaling, PerfProfiles.Profile::entityDistance),
            new Vanilla<>("entity_shadows", Options::entityShadows, PerfProfiles.Profile::entityShadows),
            new Vanilla<>("mipmaps", Options::mipmapLevels, PerfProfiles.Profile::mipmaps),
            new Vanilla<>("clouds", Options::cloudStatus, PerfProfiles.Profile::clouds));

    /** Every setting's value in the game now. */
    static Map<String, String> now() {
        Map<String, String> m = new TreeMap<>();
        Options o = Minecraft.getInstance().options;
        for (Vanilla<?> v : VANILLA) m.put(v.key(), v.now(o));
        if (sodium()) {
            m.put(LEAVES, SodiumBridge.leaves());
            m.put(WEATHER, SodiumBridge.weather());
        }
        if (iris()) m.put(SHADERS, PerfApplier.shadersOn() ? "on" : "off");
        return m;
    }

    /** Sets the vanilla options a profile names, except the pinned ones, and saves options.txt. */
    static void applyVanilla(PerfProfiles.Profile p, Set<String> pinned) {
        Options o = Minecraft.getInstance().options;
        for (Vanilla<?> v : VANILLA) if (!pinned.contains(v.key())) v.set(o, p);
        o.save();
    }

    static boolean sodium() {
        return ModList.get().isLoaded("sodium");
    }

    static boolean iris() {
        return !PerfProfiles.skipShaders() && ModList.get().isLoaded("iris");
    }

    static String text(Object v) {
        return v instanceof Enum<?> e ? e.name().toLowerCase(Locale.ROOT) : String.valueOf(v);
    }
}
