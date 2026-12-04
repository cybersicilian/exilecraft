package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Foundry Keeper's GeckoLib model ({@code geo/entity/foundry_keeper.geo.json}, built by
 * {@code tools/textures/boss_drafts/foundry_keeper_rig.py} and {@code bosses.py}). Its head follows its gaze. Its heat
 * shows on its own iron (docs/bosses/06 § Not the Regent: the Regent's glows from inside a shell): the iron's heat
 * sheet ({@code foundry_keeper_heat.png}, drawn over the cold iron by {@code HeatSheet}) fades in with the heat meter,
 * nothing when cold, the edges warming past a third of white heat and the whole body bright at white heat, so the body
 * is the meter the group reads to time a quench. The crucible's molten iron, the eyes and the torch's pilot burn from
 * 45% cold to full at white heat (the glowmask); the cast mask never heats. The crack down the crucible shows only in
 * its Dissonant third phase. Everything cools out over its death, the quench it dies by. Broken parts show through
 * {@link BossWear}: the copper cradle beaten off the pot, the left tongs broken away, the mask destroyed.
 */
public class FoundryKeeperGeoModel extends DefaultedEntityGeoModel<FoundryKeeperEntity>
        implements BossGeoRenderer.GlowStrength {
    private static final String[] ZONES = {"head", "cradle", "left_tongs"};
    /** The bones whose iron heats; every bone under them keeps their glow. */
    private static final Set<String> IRON = Set.of("hips", "shell", "left_leg", "right_leg", "left_arm", "right_arm");
    /** The molten bones (the glowmask's): the crucible and all in it, the eyes, and the torch's pilot in its iron arm. */
    private static final Set<String> MOLTEN = Set.of("crucible", "eyes", "right_pilot");
    /** The molten glow's strength cold (it never goes out while the Keeper works). */
    private static final float COLD_GLOW = 0.45F;
    /** The share of white heat below which its iron shows no glow at all. */
    private static final float SKIN_FROM = 0.3F;
    /** Its death's length, {@code FoundryKeeperEntity.deathTicks}: it cools out over the whole of it. */
    private static final float DEATH_TICKS = 60.0F;
    private static final int DISSONANT_PHASE = 3;

    /** The Keeper being drawn: its heat (0 to 1) and how far it has cooled in death (1 alive, 0 cold). */
    private float heat;
    private float alive = 1.0F;

    public FoundryKeeperGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "foundry_keeper"), true);
    }

    @Override
    public void setCustomAnimations(FoundryKeeperEntity keeper, long instanceId, AnimationState<FoundryKeeperEntity> state) {
        super.setCustomAnimations(keeper, instanceId, state);
        BossWear.apply(this, keeper.parts(), ZONES);
        getBone("crucible_seam").ifPresent(b -> b.setHidden(keeper.phase() < DISSONANT_PHASE));
        heat = Mth.clamp(keeper.heatLevel() / (float) ThermalShock.WHITE_HOT, 0.0F, 1.0F);
        alive = keeper.deathTime > 0
                ? Mth.clamp(1.0F - (keeper.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.equals("root")) return alive; // every glow below rides on this one
        if (IRON.contains(name)) {
            float skin = Mth.clamp((heat - SKIN_FROM) / (1.0F - SKIN_FROM), 0.0F, 1.0F);
            return skin * skin * (3.0F - 2.0F * skin);
        }
        if (MOLTEN.contains(name)) return COLD_GLOW + (1.0F - COLD_GLOW) * heat;
        return -1.0F;
    }
}
