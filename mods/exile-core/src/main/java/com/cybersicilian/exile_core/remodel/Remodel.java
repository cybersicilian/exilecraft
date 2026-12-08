package com.cybersicilian.exile_core.remodel;

import java.util.List;

import net.minecraft.resources.ResourceLocation;

/**
 * Another mod's mob drawn with our own GeckoLib model in its place (docs/creatures.md): the mob keeps its behaviour,
 * sounds and drops, and only its look is ours. Its assets sit under {@code exile_core} as
 * {@code geo/entity/remodel/<model>.geo.json}, {@code animations/entity/remodel/<model>.animation.json} (clips named
 * {@code animation.<model>.<clip>}) and {@code textures/entity/remodel/<model>_<variant>.png}, written by
 * {@code tools/textures/creatures.py} from the drafts in {@code tools/textures/creature_drafts/}.
 *
 * @param entity the mob's entity type; a remodel whose mod is absent is skipped
 * @param model the model's name under {@code remodel/}
 * @param shadow the shadow's radius in blocks
 * @param fallback the variant drawn when the mob has none, or one with no texture of ours
 * @param clips the looping clips, in order of precedence: the first whose state holds plays
 *     ({@link ClipStates} says how a state is read)
 */
public record Remodel(ResourceLocation entity, String model, float shadow, String fallback, List<String> clips) {
    /** Every remodel. A new one needs its row here and its draft in tools/textures/creatures.py. */
    public static final List<Remodel> ALL = List.of(
            new Remodel(ResourceLocation.fromNamespaceAndPath("naturalist", "rat"), "rat", 0.3F, "brown",
                    List.of("sleep", "sit", "swim", "standing", "run", "walk", "idle")));
}
