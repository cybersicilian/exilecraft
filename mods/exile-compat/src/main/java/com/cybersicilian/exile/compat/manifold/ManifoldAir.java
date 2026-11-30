package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile_core.api.ExileServices;
import io.github.stainlessstasis.manifold.pollution.ManifoldPollution;

/**
 * Manifold's factories pollute the pack's one air (#1145, docs/simulation-engine.md "Pollution through Exile Core"):
 * the engine's pollution sink adds each batch to Exile Core's air for the chunk the component stands in.
 * <p>
 * Unloaded chunks: {@code PollutionService.addAir} writes the level's {@code PollutionData}, a saved map from chunk
 * to air that holds every chunk, loaded or not, and that the air model steps as a whole. It reads no block, block
 * entity or chunk, so a distant factory's air lands without loading anything and needs no queue here.
 * {@link ExileServices#pollution()} is read on every emit, so it does not matter which mod initialises first.
 */
public final class ManifoldAir {
    private ManifoldAir() {}

    public static void install() {
        ManifoldPollution.install((level, pos, amount) -> ExileServices.pollution().addAir(level, pos.pos(), amount));
    }
}
