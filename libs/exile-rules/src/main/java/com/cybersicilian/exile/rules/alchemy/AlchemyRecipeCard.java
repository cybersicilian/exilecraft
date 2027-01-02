package com.cybersicilian.exile.rules.alchemy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A recipe card (Alchemy tab, "Learning the map"): a brew you've made once, written down as its steps so it can be
 * repeated without steering, by hand (a little XP) or by a machine (none). Repeating a card replays its steps on a
 * fresh cauldron of the same base, which is deterministic, so the card makes what it says.
 */
public record AlchemyRecipeCard(String mapId, List<AlchemyStep> steps, BrewKind kind, List<String> effectIds) {
    public AlchemyRecipeCard {
        steps = List.copyOf(steps);
        effectIds = List.copyOf(effectIds);
    }

    /** Writes a card from a cauldron's brew; empty steps or no brew make no card. */
    public static java.util.Optional<AlchemyRecipeCard> of(AlchemyCauldron cauldron) {
        var brew = cauldron.result();
        if (brew.isEmpty() || brew.get().sludge()) return java.util.Optional.empty();
        List<String> ids = new ArrayList<>();
        for (AlchemyBrew.Effect e : brew.get().effects()) ids.add(e.id());
        return java.util.Optional.of(new AlchemyRecipeCard(cauldron.map().id(), cauldron.steps(), brew.get().kind(), ids));
    }

    /** Ingredient ids and how many of each the card uses, in the order first added. */
    public Map<String, Integer> ingredients() {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (AlchemyStep s : steps) {
            if (s instanceof AlchemyStep.Add a) out.merge(a.ingredient(), 1, Integer::sum);
            else if (s instanceof AlchemyStep.AddEssence ae) out.merge(ae.ingredient(), 1, Integer::sum);
        }
        return out;
    }

    /** Salt ids and how many pinches of each. */
    public Map<String, Integer> salts() {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (AlchemyStep s : steps) if (s instanceof AlchemyStep.Salt a) out.merge(a.salt(), 1, Integer::sum);
        return out;
    }

    /** Repeats the card on a fresh cauldron. */
    public AlchemyCauldron repeat(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                  Function<String, AlchemyIngredient> ingredients) {
        if (!map.id().equals(mapId)) throw new IllegalArgumentException("card is for " + mapId + ", not " + map.id());
        AlchemyCauldron normal = AlchemyCauldron.replay(map, cfg, brewer, steps, ingredients);
        if (matches(normal) || effectIds.isEmpty() || effectIds.size() > brewer.maxEffects(cfg)
                || effectIds.stream().anyMatch(id -> map.node(id).filter(n -> n.kind() == kind).isEmpty())) return normal;
        return CardReplay.recover(this, map, cfg, brewer, ingredients).orElse(normal);
    }

    /** Exact ordered identity, not just any non-empty result. Check this before taking supplies. */
    public boolean matches(AlchemyCauldron pot) {
        if (effectIds.isEmpty() || !mapId.equals(pot.map().id()) || pot.isSludge()
                || pot.kind().orElse(null) != kind || pot.landings().size() != effectIds.size()) return false;
        for (int i = 0; i < effectIds.size(); i++) {
            if (!effectIds.get(i).equals(pot.landings().get(i).nodeId())) return false;
        }
        return true;
    }
}
