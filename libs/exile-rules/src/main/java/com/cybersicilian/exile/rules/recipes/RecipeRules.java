package com.cybersicilian.exile.rules.recipes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Which recipes the pack removes, from rule files ({@code data/<ns>/exile/recipe_rules/**.json}, read by Exile Core):
 * <ul>
 *   <li>{@code remove}: recipe ids or globs. Applied before recipes are parsed, exactly as a {@code neoforge:false}
 *       override of that id would be, so no mod ever sees the recipe.</li>
 *   <li>{@code remove_types}: recipe type ids or globs ({@code tconstruct:part_builder}).</li>
 *   <li>{@code remove_outputs}: result item ids or globs, read from the parsed recipe's result. This survives a mod
 *       renaming its recipe ids, but only sees what the recipe reports as its result.</li>
 *   <li>{@code keep}: recipe ids or globs never removed by any rule above, whichever file it came from.</li>
 * </ul>
 * Type and output rules run once recipes are parsed, still inside the recipe load, before any other mod reads them.
 * Every file's lists are merged; there is no order between files.
 */
public final class RecipeRules {
    public static final RecipeRules NONE = new RecipeRules(IdPatterns.NONE, IdPatterns.NONE, IdPatterns.NONE, IdPatterns.NONE);

    /** One rule file's lists, as written. */
    public record Spec(List<String> remove, List<String> keep, List<String> removeTypes, List<String> removeOutputs) {
        public Spec {
            remove = List.copyOf(remove);
            keep = List.copyOf(keep);
            removeTypes = List.copyOf(removeTypes);
            removeOutputs = List.copyOf(removeOutputs);
        }
    }

    private final IdPatterns remove;
    private final IdPatterns keep;
    private final IdPatterns removeTypes;
    private final IdPatterns removeOutputs;

    private RecipeRules(IdPatterns remove, IdPatterns keep, IdPatterns removeTypes, IdPatterns removeOutputs) {
        this.remove = remove;
        this.keep = keep;
        this.removeTypes = removeTypes;
        this.removeOutputs = removeOutputs;
    }

    /** Every file's lists, merged. */
    public static RecipeRules of(Collection<Spec> specs) {
        List<String> remove = new ArrayList<>(), keep = new ArrayList<>(), types = new ArrayList<>(), outputs = new ArrayList<>();
        for (Spec s : specs) {
            remove.addAll(s.remove());
            keep.addAll(s.keep());
            types.addAll(s.removeTypes());
            outputs.addAll(s.removeOutputs());
        }
        return new RecipeRules(new IdPatterns(remove), new IdPatterns(keep), new IdPatterns(types), new IdPatterns(outputs));
    }

    /** Removed before parsing: the recipe's id alone decides. */
    public boolean removesById(String recipeId) {
        return remove.matches(recipeId) && !keep.matches(recipeId);
    }

    /** Whether any type or output rule exists, so the parsed pass can be skipped when none does. */
    public boolean hasParsedRules() {
        return !removeTypes.isEmpty() || !removeOutputs.isEmpty();
    }

    /** Removed after parsing: by its type or its result item (either may be null when unknown). */
    public boolean removesParsed(String recipeId, String typeId, String outputId) {
        if (keep.matches(recipeId)) return false;
        return removeTypes.matches(typeId) || removeOutputs.matches(outputId);
    }

    /** How many patterns, per list: remove, keep, remove_types, remove_outputs. */
    public String describe() {
        return remove.size() + " remove, " + keep.size() + " keep, " + removeTypes.size() + " type and "
                + removeOutputs.size() + " output patterns";
    }
}
