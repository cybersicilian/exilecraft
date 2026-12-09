package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Splinter Matriarch's GeckoLib model ({@code geo/entity/splinter_matriarch.geo.json}, built by
 * {@code tools/textures/boss_drafts/splinter_matriarch_rig.py} and {@code bosses.py}). Her spires' glass cores flare
 * through a volley's tell, the shards rising in them, and her Resonance dims out over her death clip. A spire broken
 * off, or her core cracked through, hides by {@link BossWear}.
 */
public class SplinterMatriarchGeoModel extends DefaultedEntityGeoModel<SplinterMatriarchEntity>
        implements BossGeoRenderer.GlowStrength {
    /** Her death clip's length, over which her glow goes out. */
    private static final float DEATH_TICKS = 60.0F;

    /** The Matriarch being drawn: her spires' glow, and how far she has dimmed in death (1 alive, 0 dark). */
    private float spires = SplinterMatriarchEntity.SPIRES_IDLE;
    private float alive = 1.0F;

    public SplinterMatriarchGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "splinter_matriarch"));
    }

    @Override
    public void setCustomAnimations(SplinterMatriarchEntity her, long instanceId, AnimationState<SplinterMatriarchEntity> state) {
        super.setCustomAnimations(her, instanceId, state);
        BossWear.apply(this, her.parts());
        MatriarchLegs.pose(this, her, state); // her legs reach for the ground she stands on (IK)
        float partial = state.getPartialTick();
        spires = her.spireGlow(partial);
        alive = her.deathTime > 0 ? Mth.clamp(1.0F - (her.deathTime + partial) / DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.equals("root")) return alive; // every glow below rides on this one
        if (name.startsWith("spire_") && name.endsWith("_core")) return spires * alive;
        return -1.0F;
    }
}
