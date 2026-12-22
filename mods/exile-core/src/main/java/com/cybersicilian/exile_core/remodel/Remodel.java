package com.cybersicilian.exile_core.remodel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.resources.ResourceLocation;

/**
 * Another mod's mob drawn with our own GeckoLib model in its place (docs/creatures.md): the mob keeps its behaviour,
 * sounds and drops, and only its look is ours. Its assets sit under {@code exile_core} as
 * {@code geo/entity/remodel/<model>.geo.json}, {@code animations/entity/remodel/<model>.animation.json} (clips named
 * {@code animation.<model>.<clip>}) and {@code textures/entity/remodel/<model>_<variant>.png} (with a
 * {@code _glowmask} beside it when something glows), written by {@code tools/textures/creatures.py} from the drafts
 * in {@code tools/textures/creature_drafts/}.
 *
 * <p>By its bones' names, a model also says: {@code dye...} bones show only while the mob is dyed and take the dye's
 * colour (Naturalist's hats); {@code only_<variant>...} bones show only on that variant (the bearded dragon's beard).
 *
 * @param entity the mob's entity type; a remodel whose mod is absent is skipped
 * @param model the model's name under {@code remodel/}
 * @param shadow the shadow's radius in blocks
 * @param fallback the variant drawn when the mob has none, or one with no texture of ours
 * @param clips the clips in order of precedence: the first whose state holds plays ({@link ClipStates}); the last
 *     plays when none does
 * @param once clips that play once and give way when they end (opening, digging down)
 * @param hold clips that play once and keep their last frame while their state lasts (curled up)
 * @param shows bones shown only while the mob's boolean method of that name is true (a tail: {@code hasTail})
 * @param glow the boolean method that lights the glowmask ({@code isGlowing}), {@code "always"}, or null for none
 */
public record Remodel(ResourceLocation entity, String model, float shadow, String fallback, List<String> clips,
        Set<String> once, Set<String> hold, Map<String, String> shows, String glow) {
    /** Every remodel. A new one needs its row here and its draft in tools/textures/creatures.py. */
    public static final List<Remodel> ALL = List.of(
            of("naturalist:rat", 0.3F, "brown", "sleep", "sit", "swim", "standing", "run", "walk", "idle"),
            // Exile Legends' black rat (Rattus rattus, the store raider) wears the same model in its black coat
            of("exile_legends:rat", 0.3F, "black", "swim", "run", "walk", "idle"),
            of("naturalist:butterfly", 0.15F, "monarch", "fly", "idle"),
            of("naturalist:caterpillar", 0.15F, "caterpillar", "crawl", "idle"),
            of("naturalist:firefly", 0.15F, "firefly", "fly", "walk", "idle").glow("isGlowing"),
            of("naturalist:clam", 0.3F, "brown", "open", "close", "idleOpen", "idleClosed").once("open", "close")
                    .show("pearl", "hasTreasure"),
            of("naturalist:starfish", 0.25F, "orange", "idle"),
            of("naturalist:ant", 0.15F, "ant", "walk", "idle"),
            of("naturalist:mole", 0.3F, "mole", "digDown", "digUp", "spawn", "peek", "underground", "walk", "idle")
                    .once("digDown", "digUp", "spawn", "peek"),
            of("naturalist:hedgehog", 0.3F, "brown", "unhide", "hide", "rollAir", "rollGround", "sit", "walk",
                    "idleEvent", "idle").once("unhide", "idleEvent").hold("hide"),
            of("naturalist:lizard", 0.3F, "green", "sit", "walk", "idle").show("tail", "hasTail"),
            of("naturalist:lizard_tail", 0.15F, "green", "flop", "idle"),
            of("exile_wilderness:skyjelly", 0.0F, "skyjelly", "lift", "idle").glow("always"),
            of("exile_wilderness:sky_moth", 0.1F, "sky_moth", "idle"));

    /** A row for {@code mod:id}, its model named after the id. */
    public static Remodel of(String id, float shadow, String fallback, String... clips) {
        ResourceLocation at = ResourceLocation.parse(id);
        return new Remodel(at, at.getPath(), shadow, fallback, List.of(clips), Set.of(), Set.of(), Map.of(), null);
    }

    public Remodel once(String... names) {
        return new Remodel(entity, model, shadow, fallback, clips, with(once, names), hold, shows, glow);
    }

    public Remodel hold(String... names) {
        return new Remodel(entity, model, shadow, fallback, clips, once, with(hold, names), shows, glow);
    }

    public Remodel show(String bone, String flag) {
        Map<String, String> more = new HashMap<>(shows);
        more.put(bone, flag);
        return new Remodel(entity, model, shadow, fallback, clips, once, hold, Map.copyOf(more), glow);
    }

    public Remodel glow(String flag) {
        return new Remodel(entity, model, shadow, fallback, clips, once, hold, shows, flag);
    }

    private static Set<String> with(Set<String> set, String... names) {
        Set<String> more = new HashSet<>(set);
        more.addAll(List.of(names));
        return Set.copyOf(more);
    }
}
