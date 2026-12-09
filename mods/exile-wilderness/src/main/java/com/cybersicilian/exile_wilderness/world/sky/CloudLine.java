package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import net.minecraft.world.level.levelgen.VerticalAnchor;

/**
 * The snow line is the cloud line (docs/welkin.md, "The cloud layer"; #1888). Both worlds hold the same terrain from
 * the Welkin's floor to the overworld's top, and since the cloud is see-through (#1887) you see 18 blocks of it as you
 * cross. So the overworld's surface from the layer's underside ({@link Welkin#DECK_BASE}) up is built by the Welkin's
 * own surface rule (snow, bare stone where steep, plain stone under it), on the same terrain and the same surface noise
 * (one seed, one noise registry): the ground is the same block for block on both sides of the crossing.
 *
 * <p>The overworld's own rule runs as before under the underside, and wherever the Welkin's rule leaves a block alone.
 * Applied by {@code mixin/CloudLineMixin} to the overworld's generation only, told apart by its
 * SurfaceSystem (one per RandomState).
 */
public final class CloudLine {
    /** The Welkin's noise settings, whose surface rule the overworld borrows above the cloud line. */
    public static final ResourceKey<NoiseGeneratorSettings> WELKIN_SETTINGS =
            ResourceKey.create(Registries.NOISE_SETTINGS, ExileWilderness.id("welkin"));

    /** An overworld rule and the same rule with the cloud line put first, kept so chunks don't rebuild it. */
    private record Wrapped(SurfaceRules.RuleSource from, SurfaceRules.RuleSource to) {
    }

    private static volatile @Nullable SurfaceSystem overworld;
    private static volatile @Nullable SurfaceRules.RuleSource band;
    private static volatile @Nullable Wrapped last;

    private CloudLine() {
    }

    /** On the overworld's load, after its wiring: the band's rule is the Welkin's, over the underside. */
    public static void install(ServerLevel level) {
        Optional<NoiseGeneratorSettings> welkin = level.registryAccess().registry(Registries.NOISE_SETTINGS)
                .flatMap(r -> r.getOptional(WELKIN_SETTINGS));
        if (welkin.isEmpty()) {
            ExileWilderness.LOGGER.error("The Welkin: no noise settings {}, so the overworld keeps its own ground in the "
                    + "cloud band and it changes at the crossing.", WELKIN_SETTINGS.location());
            return;
        }
        NoiseGeneratorSettings s = welkin.get();
        band = SurfaceRules.ifTrue(SurfaceRules.yBlockCheck(VerticalAnchor.absolute(Welkin.DECK_BASE), 0),
                SurfaceRules.sequence(s.surfaceRule(), SurfaceRules.state(s.defaultBlock())));
        last = null;
        overworld = level.getChunkSource().randomState().surfaceSystem();
        ExileWilderness.LOGGER.info("The Welkin: the overworld's ground from {} up is the Welkin's (the snow line is the "
                + "cloud line).", Welkin.DECK_BASE);
    }

    /** The surface rule to build a chunk with: the overworld's gets the cloud line first; any other is left alone. */
    public static SurfaceRules.RuleSource rule(SurfaceSystem system, SurfaceRules.RuleSource rule) {
        SurfaceRules.RuleSource b = band;
        if (b == null || system != overworld) {
            return rule;
        }
        Wrapped w = last;
        if (w == null || w.from() != rule) {
            w = new Wrapped(rule, SurfaceRules.sequence(b, rule));
            last = w;
        }
        return w.to();
    }

    public static void reset() {
        overworld = null;
        band = null;
        last = null;
    }
}
