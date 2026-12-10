package com.cybersicilian.exile.rules.look;

import java.util.List;
import java.util.Map;

/**
 * What marks a species' body: its build, the parts it is born with ({@code features}, part by slot) and the slots it
 * has nothing in unless picked ({@code bare}: scaled folk have no hair). Then what changes in play (#1744): a faint
 * {@code glow} over the body in the dark ({@code 0xRRGGBB} added at full light, 0 for none), a particle it
 * {@code trail}s ("" for none), and a slot whose boxes {@code grows} a step at each turning of its blood ("" for none).
 */
public record Form(String species, Build build, Map<String, String> features, List<String> bare, int glow, String trail,
                   String grows) {
    /** How much a growing slot's boxes swell at each turning: a fifth again. */
    public static final float GROWTH = 0.2f;

    public Form {
        features = Map.copyOf(features);
        bare = List.copyOf(bare);
        trail = trail == null ? "" : trail;
        grows = grows == null ? "" : grows;
    }

    /** A form that changes nothing in play. */
    public Form(String species, Build build, Map<String, String> features, List<String> bare) {
        this(species, build, features, bare, 0, "", "");
    }

    /** A species the kit says nothing of: a human's build and no parts of its own. */
    public static Form plain(String species) { return new Form(species, Build.HUMAN, Map.of(), List.of()); }

    /** How many times its size a box in {@code slot} is drawn after {@code turnings} turnings: 1 but for the slot that grows. */
    public float growth(String slot, int turnings) {
        return !grows.isEmpty() && grows.equals(slot) && turnings > 0 ? 1 + GROWTH * turnings : 1;
    }
}
