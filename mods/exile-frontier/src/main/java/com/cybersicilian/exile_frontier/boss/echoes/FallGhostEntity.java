package com.cybersicilian.exile_frontier.boss.echoes;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Remembered Fall's ghost (docs/bosses/21-echoes.md § The Remembered Fall; #3111): the planner, three seconds ahead.
 * {@link FallFight} moves it and has it act; the star replays it 60 ticks later. It never hurts and cannot be struck.
 * Drawn see-through ({@code client/FallGhostRenderer}); never saved.
 */
public class FallGhostEntity extends Entity implements GeoEntity {
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public FallGhostEntity(EntityType<? extends FallGhostEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void fly(Vec3 at, float yaw) {
        setDeltaMovement(at.subtract(position()));
        setPos(at.x, at.y, at.z);
        setYRot(yaw);
    }

    void act(String clip) {
        triggerAnim("action", clip);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation fly = RawAnimation.begin().thenLoop("animation.remembered_fall.fly");
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(fly)));
        AnimationController<FallGhostEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        for (String clip : EchoesRig.Echo.FALL.clips) {
            action.triggerableAnim(clip, RawAnimation.begin().thenPlay("animation.remembered_fall." + clip));
        }
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
