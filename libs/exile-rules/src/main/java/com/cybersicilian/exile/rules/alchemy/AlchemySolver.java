package com.cybersicilian.exile.rules.alchemy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Finds steps that brew a list of effects (#1219, design call 7). A recipe card or a remembered recipe replays its steps,
 * so when ingredient paths change (reagents now move the brew up or down instead of across), an old card can miss
 * its node. {@link #resolve} keeps a card that still makes what it says and re-solves one that no longer does, so a
 * player's discovery is never lost.
 *
 * <p>The search is greedy and deterministic. For each effect in turn: while it gets closer, add whichever ingredient
 * (herb, creature or reagent: position alone decides, Ian 1 Dec 2026) at whichever grind takes the marker nearest the
 * node's centre without curdling, and stir it out; then pump the bellows. The card's own ingredients are tried first,
 * so a re-solved card stays close to the player's.
 */
public final class AlchemySolver {
    /** Grind levels a pestle reaches (0, a quarter, ..., fully ground). */
    private static final double[] GRINDS = {1, 0.75, 0.5, 0.25, 0};
    /** Plain ingredients added per effect before the search gives up. */
    static final int MAX_ADDS = 8;
    /** Stop steering once this close, as a share of the node's catch radius: a clean grade, not a perfect one. */
    static final double AIM = 0.2;

    private AlchemySolver() {}

    /** Whether replaying the card brews exactly its effects, in order. */
    public static boolean makes(AlchemyRecipeCard card, AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                Map<String, AlchemyIngredient> ingredients) {
        if (!map.id().equals(card.mapId())) return false;
        if (!ingredients.keySet().containsAll(card.ingredients().keySet())) return false;
        return card.matches(card.repeat(map, cfg, brewer, ingredients::get));
    }

    /**
     * The card to brew from: this one if it still makes its effects, else a re-solved card of the same effects, else
     * this one unchanged (nothing found; it brews what it brews).
     */
    public static AlchemyRecipeCard resolve(AlchemyRecipeCard card, AlchemyMap map, AlchemyConfig cfg,
                                            AlchemySkill.Brewer brewer, Map<String, AlchemyIngredient> ingredients) {
        if (makes(card, map, cfg, brewer, ingredients)) return card;
        return solve(map, cfg, brewer, card.effectIds(), ingredients, card.ingredients().keySet())
                .map(steps -> new AlchemyRecipeCard(card.mapId(), steps, card.kind(), card.effectIds()))
                .filter(replacement -> makes(replacement, map, cfg, brewer, ingredients))
                .orElse(card);
    }

    /** Steps that brew {@code effectIds} in order on a fresh cauldron, preferring {@code prefer}'s ingredients. */
    public static Optional<List<AlchemyStep>> solve(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                                    List<String> effectIds, Map<String, AlchemyIngredient> ingredients,
                                                    Collection<String> prefer) {
        if (effectIds.isEmpty() || effectIds.size() > brewer.maxEffects(cfg)) return Optional.empty();
        List<AlchemyIngredient> pool = candidates(ingredients, prefer);
        List<AlchemyStep> steps = new ArrayList<>();
        for (String effect : effectIds) {
            Optional<AlchemyMap.Node> node = map.node(effect);
            if (node.isEmpty()) return Optional.empty();
            if (!steer(map, cfg, brewer, node.get(), ingredients, pool, steps)) return Optional.empty();
            for (int i = 0; i < cfg.heatPumps(); i++) steps.add(new AlchemyStep.Heat());
            AlchemyCauldron c = replay(map, cfg, brewer, steps, ingredients);
            List<String> got = landed(c);
            if (got.isEmpty() || !got.get(got.size() - 1).equals(effect)) return Optional.empty();
        }
        return Optional.of(List.copyOf(steps));
    }

    /** Steers onto the node; false when the marker can't be brought into its field as the strongest one. */
    private static boolean steer(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer, AlchemyMap.Node node,
                                 Map<String, AlchemyIngredient> ingredients, List<AlchemyIngredient> pool,
                                 List<AlchemyStep> steps) {
        AlchemyCauldron c = replay(map, cfg, brewer, steps, ingredients);
        double reach = node.catchRadius() * brewer.catchMultiplier();
        for (int i = 0; i < MAX_ADDS && (c.held().isEmpty() || c.marker().distance(node.pos()) > reach * AIM); i++) {
            // the bare base brews nothing, so the first ingredient goes in even where it can't bring the marker closer
            double best = c.held().isEmpty() ? Double.MAX_VALUE : c.marker().distance(node.pos()) - 1e-9;
            List<AlchemyStep> bestSteps = null;
            for (AlchemyIngredient ing : pool) {
                for (double g : GRINDS) {
                    List<AlchemyStep> trial = new ArrayList<>(steps);
                    addAndStir(map, cfg, brewer, ingredients, trial, List.of(ing.id()), g);
                    AlchemyCauldron t = replay(map, cfg, brewer, trial, ingredients);
                    if (t.isSludge() || !t.pendingPath().isEmpty()) continue;
                    double d = t.marker().distance(node.pos());
                    if (d < best) {
                        best = d;
                        bestSteps = trial;
                    }
                }
            }
            if (bestSteps == null) break;
            steps.clear();
            steps.addAll(bestSteps);
            c = replay(map, cfg, brewer, steps, ingredients);
        }
        return c.catching().filter(n -> n.id().equals(node.id())).isPresent();
    }

    /** Every ingredient to steer with: {@code prefer}'s first, then the rest by id. */
    private static List<AlchemyIngredient> candidates(Map<String, AlchemyIngredient> ingredients, Collection<String> prefer) {
        Set<String> order = new LinkedHashSet<>(prefer);
        order.addAll(new TreeSet<>(ingredients.keySet()));
        List<AlchemyIngredient> out = new ArrayList<>();
        for (String id : order) {
            AlchemyIngredient ing = ingredients.get(id);
            if (ing != null) out.add(ing);
        }
        return out;
    }

    /** Appends adding {@code ids} at {@code grind} and stirring the whole queued path out. */
    private static void addAndStir(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                   Map<String, AlchemyIngredient> ingredients, List<AlchemyStep> steps, List<String> ids,
                                   double grind) {
        for (String id : ids) steps.add(new AlchemyStep.Add(id, grind));
        AlchemyCauldron c = replay(map, cfg, brewer, steps, ingredients);
        double len = 0;
        Vec3 at = c.marker();
        for (Vec3 p : c.pendingPath()) {
            Vec3 q = p.atDepth(map.clampDepth(p.z()));   // the marker rides the ceiling or floor, as a stir does
            len += at.distance(q);
            at = q;
        }
        if (len > 0) steps.add(new AlchemyStep.Stir(len + 1e-6));
    }

    private static AlchemyCauldron replay(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                          List<AlchemyStep> steps, Map<String, AlchemyIngredient> ingredients) {
        return AlchemyCauldron.replay(map, cfg, brewer, steps, ingredients::get);
    }

    private static List<String> landed(AlchemyCauldron c) {
        List<String> out = new ArrayList<>();
        for (AlchemyCauldron.Landing l : c.landings()) out.add(l.nodeId());
        return out;
    }
}
