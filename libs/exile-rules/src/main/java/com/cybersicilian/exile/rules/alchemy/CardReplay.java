package com.cybersicilian.exile.rules.alchemy;

import java.util.HashSet;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * A recipe records the hand movements and effects, but old cards omit the author's
 * catch distance. Recreate that route without borrowing the author's potency.
 * Field order is independent of reach. Only entering a field or crossing the blend
 * threshold can change a landing. Check those intervals, including the original
 * three-effect limit on old cards. Each trial runs the real path in the actual pot.
 */
final class CardReplay {
    private CardReplay() {}

    static Optional<AlchemyCauldron> recover(AlchemyRecipeCard card, AlchemyMap map, AlchemyConfig cfg,
                                             AlchemySkill.Brewer maker, Function<String, AlchemyIngredient> items) {
        var positions = new HashSet<Vec3>();
        var narrow = maker.trace(0, 0);
        var base = AlchemyCauldron.replay(map, cfg, narrow, card.steps(), items, positions::add);
        if (card.matches(base)) return Optional.of(base);
        if (base.isSludge()) return Optional.empty();

        var reach = new TreeSet<Double>();
        reach.add(0.0);
        reach.add(Math.max(maker.catchBonus(), AlchemySkill.CARD_CATCH));
        for (Vec3 at : positions) for (var node : map.nodes()) {
            double d = node.pos().distance(at) / node.catchRadius();
            boundary(reach, d - 1);
            if (cfg.blendFloor() < 1) boundary(reach, d / (1 - cfg.blendFloor()) - 1);
        }

        double last = 0;
        for (double next : reach) {
            double[] probes = next == last ? new double[]{next} : new double[]{next, (next + last) / 2};
            last = next;
            for (double at : probes) {
                var replay = AlchemyCauldron.replay(map, cfg, maker.trace(at, 0), card.steps(), items);
                if (card.matches(replay)) return Optional.of(replay);
                if (card.effectIds().size() == cfg.maxEffects() && replay.landings().size() > cfg.maxEffects()) {
                    var legacy = AlchemyCauldron.replay(map, cfg, maker.trace(at, cfg.maxEffects()), card.steps(), items);
                    if (card.matches(legacy)) return Optional.of(legacy);
                }
            }
        }
        return Optional.empty();
    }

    private static void boundary(TreeSet<Double> reach, double value) {
        if (value > 0 && value < reach.last()) reach.add(value);
    }
}
