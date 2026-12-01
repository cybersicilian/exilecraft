package com.cybersicilian.exile.rules.alchemy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * The brews a player remembers (#1220; Ian, 30 Nov 2026: "once you discover one, you shouldn't have to redo it").
 * Every brew is remembered as its recipe card, keyed by its base's map and the set of effects it makes, so a pure
 * brew and a compound that shares one of its effects are two recipes. A better brew of the same key (closer to the
 * centre on average) replaces the remembered one and keeps its bookmark; an equal or worse one changes nothing.
 * Remembering trains nothing: the XP was paid when the brew was made.
 *
 * <p>Bookmarked recipes are the ones a cauldron offers: with an empty hand on a fresh cauldron the first bookmark of
 * its base whose makings you carry is repeated, exactly as a recipe card would be.
 */
public final class AlchemyMemory {
    /** A remembered brew: its card, how close to the centre it landed (the mean over its effects), its ribbon. */
    public record Recipe(AlchemyRecipeCard card, double accuracy, boolean bookmarked) {
        public String key() { return AlchemyMemory.key(card.mapId(), card.effectIds()); }

        public String mapId() { return card.mapId(); }

        Recipe marked(boolean on) { return new Recipe(card, accuracy, on); }
    }

    /** What remembering a brew did. */
    public enum Outcome { NEW, BETTER, KEPT, NOT_A_RECIPE }

    /** Accuracy a new brew must beat the remembered one by to replace it (rounding in saves is not "better"). */
    static final double BETTER_BY = 1e-6;

    private final Map<String, Recipe> recipes = new LinkedHashMap<>();

    /** A recipe's key: the map id and its effects, sorted, so the order effects landed in doesn't matter. */
    public static String key(String mapId, Collection<String> effectIds) {
        return mapId + "/" + String.join("+", new TreeSet<>(effectIds));
    }

    /** The mean accuracy over a brew's effects (0 for none). */
    public static double accuracy(AlchemyBrew brew) {
        if (brew.effects().isEmpty()) return 0;
        double sum = 0;
        for (AlchemyBrew.Effect e : brew.effects()) sum += e.accuracy();
        return sum / brew.effects().size();
    }

    /** Remembers the brew on this cauldron, if it is one worth a card (brewed, and not sludge). */
    public Outcome remember(AlchemyCauldron cauldron) {
        Optional<AlchemyRecipeCard> card = AlchemyRecipeCard.of(cauldron);
        Optional<AlchemyBrew> brew = cauldron.result();
        if (card.isEmpty() || brew.isEmpty()) return Outcome.NOT_A_RECIPE;
        return remember(card.get(), accuracy(brew.get()));
    }

    /** Remembers a card made at {@code accuracy}; a better one replaces the old and keeps its bookmark. */
    public Outcome remember(AlchemyRecipeCard card, double accuracy) {
        if (card.effectIds().isEmpty() || card.steps().isEmpty()) return Outcome.NOT_A_RECIPE;
        String key = key(card.mapId(), card.effectIds());
        Recipe old = recipes.get(key);
        if (old == null) {
            recipes.put(key, new Recipe(card, accuracy, false));
            return Outcome.NEW;
        }
        if (accuracy <= old.accuracy() + BETTER_BY) return Outcome.KEPT;
        recipes.put(key, new Recipe(card, accuracy, old.bookmarked()));
        return Outcome.BETTER;
    }

    /** Puts a recipe back as saved (loading); replaces any with the same key. */
    public void restore(Recipe r) { recipes.put(r.key(), r); }

    public Optional<Recipe> get(String key) { return Optional.ofNullable(recipes.get(key)); }

    /** Every remembered recipe, in the order first remembered. */
    public List<Recipe> all() { return List.copyOf(recipes.values()); }

    public boolean isEmpty() { return recipes.isEmpty(); }

    public void clear() { recipes.clear(); }

    /** Sets or clears a recipe's bookmark; false when no such recipe is remembered. */
    public boolean bookmark(String key, boolean on) {
        Recipe r = recipes.get(key);
        if (r == null) return false;
        recipes.put(key, r.marked(on));
        return true;
    }

    /** The bookmarked recipes for one base's map, in the order remembered. */
    public List<Recipe> bookmarks(String mapId) {
        List<Recipe> out = new ArrayList<>();
        for (Recipe r : recipes.values()) if (r.bookmarked() && r.mapId().equals(mapId)) out.add(r);
        return out;
    }

    /** The first bookmark for this map that {@code canMake} accepts (its makings are in hand). */
    public Optional<Recipe> firstMakeable(String mapId, Predicate<AlchemyRecipeCard> canMake) {
        for (Recipe r : bookmarks(mapId)) if (canMake.test(r.card())) return Optional.of(r);
        return Optional.empty();
    }

    /** The effects remembered on a map: the nodes the scheme inks as brewed. */
    public Set<String> effectsOn(String mapId) {
        Set<String> out = new LinkedHashSet<>();
        for (Recipe r : recipes.values()) if (r.mapId().equals(mapId)) out.addAll(r.card().effectIds());
        return out;
    }
}
