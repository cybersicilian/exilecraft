package com.cybersicilian.exile.rules.look;

import java.util.List;
import java.util.Map;

/**
 * What marks a species' body: its build, the parts it is born with ({@code features}, part by slot) and the slots it
 * has nothing in unless picked ({@code bare}: scaled folk have no hair).
 */
public record Form(String species, Build build, Map<String, String> features, List<String> bare) {
    public Form {
        features = Map.copyOf(features);
        bare = List.copyOf(bare);
    }

    /** A species the kit says nothing of: a human's build and no parts of its own. */
    public static Form plain(String species) { return new Form(species, Build.HUMAN, Map.of(), List.of()); }
}
