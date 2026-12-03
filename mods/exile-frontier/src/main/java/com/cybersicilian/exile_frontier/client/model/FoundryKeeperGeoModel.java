package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Foundry Keeper's GeckoLib model ({@code geo/entity/foundry_keeper.geo.json}, built by
 * {@code tools/textures/boss_drafts/foundry_keeper_rig.py} and {@code bosses.py}). Its head follows its gaze. The five
 * lamps on its belt light one for every 20 heat, the meter the group reads to time a quench; the molten glow of its
 * crucible and grate face burns brighter as it heats, and everything cools out over its death clip. Broken parts show
 * through {@link BossWear}: the door grate beaten off the bowl, the left tongs broken away.
 */
public class FoundryKeeperGeoModel extends DefaultedEntityGeoModel<FoundryKeeperEntity>
        implements BossGeoRenderer.GlowStrength {
    private static final String[] ZONES = {"door_grate", "left_tongs"};
    private static final int LAMPS = 5;
    /** The molten glow's strength cold (it never goes out while the Keeper works) and the death clip's length. */
    private static final float COLD_GLOW = 0.45F;
    private static final float DEATH_TICKS = 40.0F;

    /** The Keeper being drawn: its heat (0 to 1), lamps lit, and how far it has cooled in death (1 alive, 0 cold). */
    private float heat;
    private int lit;
    private float alive = 1.0F;

    public FoundryKeeperGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "foundry_keeper"), true);
    }

    @Override
    public void setCustomAnimations(FoundryKeeperEntity keeper, long instanceId, AnimationState<FoundryKeeperEntity> state) {
        super.setCustomAnimations(keeper, instanceId, state);
        BossWear.apply(this, keeper.parts(), ZONES);
        int level = keeper.heatLevel();
        heat = Mth.clamp(level / (float) ThermalShock.WHITE_HOT, 0.0F, 1.0F);
        lit = level / (ThermalShock.WHITE_HOT / LAMPS);
        alive = keeper.deathTime > 0
                ? Mth.clamp(1.0F - (keeper.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.equals("root")) return alive; // every glow below rides on this one
        if (name.equals("crucible") || name.equals("head")) return COLD_GLOW + (1.0F - COLD_GLOW) * heat;
        if (name.startsWith("heat_")) return name.charAt(5) - '0' <= lit ? 1.0F : 0.12F;
        return -1.0F;
    }
}
