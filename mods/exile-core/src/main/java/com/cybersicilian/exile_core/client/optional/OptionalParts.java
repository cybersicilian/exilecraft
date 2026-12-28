package com.cybersicilian.exile_core.client.optional;

import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;

/**
 * {@code config/exile_core-optional.toml} (client): the parts of the pack each player may switch off (Ian, 2026-12-11:
 * "make the custom soundtrack and distant horizons both optional ... not just the launcher but actually in-game").
 * The Ledger's Extras spread shows them as ticked boxes ({@code ConfigInk}); both take effect at once, no restart.
 *
 * <ul>
 *   <li>The soundtrack: the pack's own score ({@code MusicDirector}). Off, vanilla's music plays as it would without
 *       the pack. Scenes keep their own cues.</li>
 *   <li>Distant Horizons: its far terrain, drawn and generated. Off holds DH's rendering and distant generation off
 *       through its API (an override, never written to DH's own file), which frees the memory and threads it uses.
 *       A launcher that left DH out entirely (it is an optional file in the .mrpack) simply has no DH to switch.</li>
 * </ul>
 *
 * <p>Shaders already have their switch on the Video spread (Iris's own setting), so they are not repeated here.
 */
public final class OptionalParts {
    private static final ModConfigSpec.BooleanValue SOUNDTRACK;
    private static final ModConfigSpec.BooleanValue DISTANT_HORIZONS, COMPACT_HORIZONS;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        SOUNDTRACK = b.comment("The pack's own music: themes for places, bosses and events. Off plays vanilla's music instead.")
                .define("soundtrack", true);
        DISTANT_HORIZONS = b.comment("Distant Horizons' far terrain past your render distance. Off frees the memory and threads it uses.")
                .define("distantHorizons", true);
        COMPACT_HORIZONS = b.comment("Far terrain in the launcher's 8 GB mode. Separate from the standard profile.")
                .define("compactDistantHorizons", false);
        SPEC = b.build();
    }

    /** DH's state as last handed to its API; null until it has been. */
    private static Boolean dhApplied;
    private static final boolean DH = ModList.get().isLoaded("distanthorizons");

    private OptionalParts() {}

    /** Registers the client file and the watcher that applies the DH switch; called once from Core's constructor. */
    public static void init(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC, "exile_core-optional.toml");
        if (DH) {
            if (PerfProfiles.compact()) OptionalDh.whenReady();
            NeoForge.EVENT_BUS.addListener(OptionalParts::tick);
        }
    }

    /** Whether the pack's own score plays. */
    public static boolean soundtrack() { return read(SOUNDTRACK); }

    /** Whether Distant Horizons draws and generates. */
    public static boolean distantHorizons() { return read(PerfProfiles.compact() ? COMPACT_HORIZONS : DISTANT_HORIZONS); }

    private static boolean read(ModConfigSpec.BooleanValue v) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }

    /** Hands a changed DH switch to DH, retrying each tick until DH's API is up. */
    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        refreshDh();
    }

    static void refreshDh() {
        boolean want = distantHorizons();
        if (dhApplied != null && dhApplied == want) return;
        if (OptionalDh.apply(want)) dhApplied = want;
    }
}
