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
 * One of the Broken Chord's four notes (docs/bosses/21-echoes.md § The Broken Chord; #3111): a tall crystal that flies
 * on its own, orbiting the heart, planted over a call or diving on a circle. The Chord's fight ({@link ChordFight})
 * places it every tick; this is only the body, the model ({@code chord_note}) and its two clips. Never saved: the Chord
 * calls its notes out again when it loads. Blows pass through it (the heart is what is struck).
 */
public class ChordNoteEntity extends Entity implements GeoEntity {
    static final String IDLE = "idle", STRIKE = "strike";
    private static final RawAnimation IDLE_LOOP = RawAnimation.begin().thenLoop("animation.chord_note." + IDLE);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public ChordNoteEntity(EntityType<? extends ChordNoteEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Moves it to {@code at} (its foot), easing so a client sees it fly rather than jump. */
    void glide(Vec3 at) {
        Vec3 d = at.subtract(position());
        setDeltaMovement(d);
        setPos(at.x, at.y, at.z);
    }

    void strike() {
        triggerAnim("action", STRIKE);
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
        controllers.add(new AnimationController<>(this, "move", 0, state -> state.setAndContinue(IDLE_LOOP)));
        AnimationController<ChordNoteEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        action.triggerableAnim(STRIKE, RawAnimation.begin().thenPlay("animation.chord_note." + STRIKE));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
