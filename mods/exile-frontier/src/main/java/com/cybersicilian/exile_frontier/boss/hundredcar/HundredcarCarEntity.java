package com.cybersicilian.exile_frontier.boss.hundredcar;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * One car's box, or one coupling's (docs/bosses/30-hundredcar.md § The path buffer, #3078). The Hundredcar's cars are
 * positions; a box stands on one only while it is within reach of a player and not inside solid ground, so something
 * can be struck there. It has no life of its own: every blow goes to the train ({@link HundredcarEntity#hurtCar}),
 * which knows whether it met plating (×0.25), an open coupling's pins or a shut one (a clang). It is never saved, and
 * it goes when its train does.
 */
public class HundredcarCarEntity extends Entity {
    private @Nullable HundredcarEntity train;
    private int piece, index;
    private boolean coupling;

    public HundredcarCarEntity(EntityType<? extends HundredcarCarEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** A box for car {@code index} of piece {@code piece}, or for the coupling behind it. */
    static @Nullable HundredcarCarEntity on(HundredcarEntity train, int piece, int index, boolean coupling) {
        HundredcarCarEntity box = (coupling ? HundredcarRegistry.COUPLING : HundredcarRegistry.CAR).get().create(train.level());
        if (box == null) return null;
        box.train = train;
        box.piece = piece;
        box.index = index;
        box.coupling = coupling;
        return box;
    }

    int piece() {
        return piece;
    }

    int index() {
        return index;
    }

    boolean coupling() {
        return coupling;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (train == null || train.isRemoved())) discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || train == null || isRemoved()) return false;
        return train.hurtCar(this, source, amount);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
