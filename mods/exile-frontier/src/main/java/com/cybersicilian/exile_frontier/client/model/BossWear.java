package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import software.bernie.geckolib.model.GeoModel;

/**
 * A parted boss's damage, drawn on its GeckoLib model ({@link BossParts#wear}: 0 whole, 1 cracked, 2 shattering, 3
 * broken): a zone's bone hides once broken, and {@code <zone>_crack1}, {@code <zone>_crack2} and {@code <zone>_stump}
 * show from wear 1, 2 and 3 where the model has them. It covers every zone of the boss's spec, since every part is
 * destroyed at full damage, and any other bones a model names. Any boss model calls it from
 * {@code setCustomAnimations}.
 */
public final class BossWear {
    private BossWear() {}

    public static void apply(GeoModel<?> model, BossParts parts, String... zones) {
        Set<String> all = new LinkedHashSet<>(List.of(zones));
        for (BossParts.Zone z : parts.spec().zones()) all.add(z.name());
        for (String zone : all) {
            int wear = parts.wear(zone);
            model.getBone(zone).ifPresent(b -> b.setHidden(wear >= 3));
            model.getBone(zone + "_crack1").ifPresent(b -> b.setHidden(wear < 1 || wear >= 3));
            model.getBone(zone + "_crack2").ifPresent(b -> b.setHidden(wear < 2 || wear >= 3));
            model.getBone(zone + "_stump").ifPresent(b -> b.setHidden(wear < 3));
        }
    }
}
