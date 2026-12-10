package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A boss's own projectile (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles"): a body with
 * a model of its own, painted from its boss's palette and drawn turned along its flight by
 * {@code client/BossShotRenderer}, never a vanilla projectile or a vanilla item flying. Its model is named for its
 * entity type ({@code geo/entity/<type>.geo.json}, built by {@code tools/textures/bosses.py} from
 * {@code boss_drafts/<type>_rig.py}), its nose toward the model's front (-z, as every boss model faces), and it plays
 * its looping {@code flight} clip the whole way. A shot with more than one look (the Matriarch's venom or web) shows
 * the bone {@code look_<n>} for its {@link #look()} and hides the others. Its flight clip may throw a trail from its
 * boss's particle set ({@link BossFx}, client side). Subclasses keep their own flight (gravity, life), hits and the
 * splash where they land.
 */
public abstract class BossShot extends ThrowableProjectile implements GeoEntity {
    private static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(BossShot.class, EntityDataSerializers.BYTE);
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    protected BossShot(EntityType<? extends BossShot> type, Level level) {
        super(type, level);
    }

    protected BossShot(EntityType<? extends BossShot> type, LivingEntity owner, Level level) {
        super(type, owner, level);
    }

    /** Which of its model's looks it shows (the bone {@code look_<n>}); 0 for a shot with one look. */
    public int look() {
        return entityData.get(LOOK);
    }

    protected void setLook(int look) {
        entityData.set(LOOK, (byte) look);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LOOK, (byte) 0);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Look", (byte) look());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setLook(tag.getByte("Look"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String model = BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath();
        RawAnimation flight = RawAnimation.begin().thenLoop("animation." + model + ".flight");
        AnimationController<BossShot> controller = new AnimationController<>(this, "flight", 0,
                state -> state.setAndContinue(flight));
        // its trail, if its flight clip throws one (boss_drafts/<model>.effects.json, from its boss's particle set)
        controllers.add(BossFx.on(controller));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
