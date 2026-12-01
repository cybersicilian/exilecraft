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
 * <p>The search is greedy and deterministic. For each effect in turn: add the node's reagents and its element's
 * reagent, fully ground, and stir them out (that sets the depth); then, while it gets closer, add whichever plain
 * ingredient at whichever grind takes the marker nearest the node's centre without curdling, and stir it out; then pump
 * the bellows. The card's own ingredients are tried first, so a re-solved card stays close to the player's.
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
        AlchemyCauldron c = AlchemyCauldron.replay(map, cfg, brewer, card.steps(), ingredients::get);
        return !c.isSludge() && landed(c).equals(card.effectIds());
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
                .orElse(card);
    }

    /** Steps that brew {@code effectIds} in order on a fresh cauldron, preferring {@code prefer}'s ingredients. */
    public static Optional<List<AlchemyStep>> solve(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                                    List<String> effectIds, Map<String, AlchemyIngredient> ingredients,
                                                    Collection<String> prefer) {
        if (effectIds.isEmpty() || effectIds.size() > brewer.maxEffects(cfg)) return Optional.empty();
        List<AlchemyIngredient> plain = candidates(ingredients, prefer);
        List<AlchemyStep> steps = new ArrayList<>();
        for (String effect : effectIds) {
            Optional<AlchemyMap.Node> node = map.node(effect);
            if (node.isEmpty()) return Optional.empty();
            if (!steer(map, cfg, brewer, node.get(), ingredients, plain, steps)) return Optional.empty();
            for (int i = 0; i < cfg.heatPumps(); i++) steps.add(new AlchemyStep.Heat());
            AlchemyCauldron c = replay(map, cfg, brewer, steps, ingredients);
            List<String> got = landed(c);
            if (got.isEmpty() || !got.get(got.size() - 1).equals(effect)) return Optional.empty();
        }
        return Optional.of(List.copyOf(steps));
    }

    /** Adds the node's reagents, then steers onto it; false when the marker can't be brought within its catch. */
    private static boolean steer(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer, AlchemyMap.Node node,
                                 Map<String, AlchemyIngredient> ingredients, List<AlchemyIngredient> plain,
                                 List<AlchemyStep> steps) {
        AlchemyCauldron c = replay(map, cfg, brewer, steps, ingredients);
        List<String> reagents = new ArrayList<>();
        for (String r : needed(node, ingredients)) {
            if (!ingredients.containsKey(r)) return false;
            if (!c.held().contains(r)) reagents.add(r);
        }
        if (!reagents.isEmpty()) {   // queued together and stirred out at once, so rising and sinking legs cancel
            addAndStir(map, cfg, brewer, ingredients, steps, reagents, 1);
            c = replay(map, cfg, brewer, steps, ingredients);
            if (c.isSludge()) return false;
        }
        double reach = node.catchRadius() * brewer.catchMultiplier();
        for (int i = 0; i < MAX_ADDS && c.marker().distance(node.pos()) > reach * AIM; i++) {
            double best = c.marker().distance(node.pos()) - 1e-9;
            List<AlchemyStep> bestSteps = null;
            for (AlchemyIngredient ing : plain) {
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

    /** The node's reagents and its element's reagent (the first ingredient carrying it, by id), sorted. */
    private static Set<String> needed(AlchemyMap.Node node, Map<String, AlchemyIngredient> ingredients) {
        Set<String> out = new TreeSet<>(node.reagents());
        if (node.element() != null) {
            boolean has = false;
            for (String r : out) has |= ingredients.containsKey(r) && node.element().equals(ingredients.get(r).element());
            if (!has) new TreeSet<>(ingredients.keySet()).stream()
                    .filter(id -> node.element().equals(ingredients.get(id).element())).findFirst().ifPresent(out::add);
        }
        return out;
    }

    /** Plain ingredients (no rise or sink, no element) to steer with: {@code prefer}'s first, then the rest by id. */
    private static List<AlchemyIngredient> candidates(Map<String, AlchemyIngredient> ingredients, Collection<String> prefer) {
        Set<String> order = new LinkedHashSet<>(prefer);
        order.addAll(new TreeSet<>(ingredients.keySet()));
        List<AlchemyIngredient> out = new ArrayList<>();
        for (String id : order) {
            AlchemyIngredient ing = ingredients.get(id);
            if (ing != null && !ing.reagent() && ing.element() == null) out.add(ing);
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
