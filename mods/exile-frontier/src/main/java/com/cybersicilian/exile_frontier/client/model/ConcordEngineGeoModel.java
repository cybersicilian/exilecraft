package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile.rules.boss.ConcordRules.Coupling;
import com.cybersicilian.exile.rules.boss.ConcordRules.State;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.concord.ConcordEngineEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Concord Engine's GeckoLib model ({@code geo/entity/concord_engine.geo.json}, #2074): the coupling hardware
 * between the three engines, which their own models draw. Each coupling's lamp ({@code <coupling>_glow}) is lit while
 * it is locked, flickers through its relock, and is dark sprung or cold: a lit coupling is cover, a dark one a window.
 * The whole of it is hidden while the engines are apart; the yard's hoists ({@code f_hoist_0..3}) show only through
 * the couple and the Split; the bedplate's bolts ({@code bolt_0..3}) drop out once it has sprung, and their line
 * ({@code bolts_glow}) lights while an overreach has bared them.
 */
public class ConcordEngineGeoModel extends DefaultedEntityGeoModel<ConcordEngineEntity> implements BossGeoRenderer.GlowStrength {
    private static final float EASE = 0.15F;
    private final float[] lamps = new float[Coupling.values().length];
    private float bolts;

    public ConcordEngineGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "concord_engine"), false);
    }

    private static String bone(Coupling c) {
        return c == Coupling.BEDPLATE ? "bedplate" : c == Coupling.REINS ? "reins" : "perch";
    }

    @Override
    public void setCustomAnimations(ConcordEngineEntity concord, long instanceId, AnimationState<ConcordEngineEntity> state) {
        super.setCustomAnimations(concord, instanceId, state);
        boolean drawn = concord.coupledNow() || concord.hoisted() || !concord.isAlive();
        boolean hoisted = concord.hoisted();
        for (Coupling c : Coupling.values()) {
            State s = concord.coupling(c);
            boolean has = drawn && (concord.hasCoupling(c) || hoisted);
            getBone(bone(c)).ifPresent(b -> b.setHidden(!has));
            float want = !has ? 0.0F : s == State.LOCKED || hoisted ? 1.0F
                    : s == State.RELOCKING ? (concord.tickCount / 3 % 2 == 0 ? 0.9F : 0.2F) : 0.0F;
            lamps[c.ordinal()] += (want - lamps[c.ordinal()]) * EASE;
        }
        boolean sheared = concord.coupling(Coupling.BEDPLATE) == State.SPRUNG && !hoisted;
        for (int i = 0; i < 4; i++) {
            getBone("bolt_" + i).ifPresent(b -> b.setHidden(sheared));
            getBone("f_hoist_" + i).ifPresent(b -> b.setHidden(!hoisted));
        }
        bolts += ((concord.boltsBare() ? 1.0F : 0.0F) - bolts) * EASE;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.equals("bolts_glow")) return bolts;
        for (Coupling c : Coupling.values()) if (name.equals(bone(c) + "_glow")) return lamps[c.ordinal()];
        return -1.0F;
    }
}
