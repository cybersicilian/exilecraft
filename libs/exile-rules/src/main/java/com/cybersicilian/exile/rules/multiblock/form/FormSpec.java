package com.cybersicilian.exile.rules.multiblock.form;

import java.util.Map;
import java.util.Set;

/**
 * How a multiblock definition forms into one machine (Ian, 2026-12-05: "this is the immersive engineering shit";
 * docs/multiblocks.md). Read from the optional {@code "form"} block of {@code exile/multiblocks/<name>.json}:
 * <pre>"form": {
 *   "tool": "#exile_core:forming_hammers",  // the item or tag that forms it (the Engineer's Hammer)
 *   "model": "exile_core:formed/trip_hammer", // the formed model; absent, the frame's own blocks are drawn
 *   "parts": { "A": "anvil", "B": "bellows" }, // a part name per pattern key; the step files' "part" names
 *   "group": "kiln",                          // optional: sized templates share a group; the largest that fits forms
 *   "keep": ["H"]                             // optional: keys whose cells forming leaves exactly as they are
 * }</pre>
 * A kept cell keeps its block, state and block entity, and uses on it go to that block as before: a kiln's hatch
 * keeps firing when the kiln forms around it.
 * A key with no name is part of the frame ({@link #FRAME}); the controller's key defaults to {@link #CORE}.
 */
public record FormSpec(String tool, String model, Map<Character, String> parts, String group, Set<Character> keep) {
    public static final String FRAME = "frame";
    public static final String CORE = "core";
    public static final String DEFAULT_TOOL = "#exile_core:forming_hammers";

    public FormSpec {
        tool = tool == null || tool.isBlank() ? DEFAULT_TOOL : tool;
        model = model == null ? "" : model;
        parts = Map.copyOf(parts);
        group = group == null ? "" : group;
        keep = keep == null ? Set.of() : Set.copyOf(keep);
    }

    public FormSpec(String tool, String model, Map<Character, String> parts, String group) {
        this(tool, model, parts, group, Set.of());
    }

    /** The part a pattern key stands for: its name, or {@link #CORE} for the controller, or {@link #FRAME}. */
    public String partOf(char key, char controller) {
        String named = parts.get(key);
        if (named != null) return named;
        return key == controller ? CORE : FRAME;
    }

    /** Whether the formed machine has a model of its own (otherwise the frame's original blocks are drawn). */
    public boolean hasModel() { return !model.isEmpty(); }
}
