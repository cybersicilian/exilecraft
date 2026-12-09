package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.BeltDriveHolder;
import com.cybersicilian.exile_core.compat.belt.BeltDrives;
import com.cybersicilian.exile_core.compat.belt.DrivePulley;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The drive pulley (#2383, {@link BeltDrives}) on Create's belt segments: the segment it is fitted to keeps it and runs
 * it each server tick, and every segment of a driven belt reports the drive's speed as its own, so items, riders, the
 * scrolling texture and the pulley's shaft all move at it. The belt's kinetic speed in the shaft network is left alone:
 * the drive puts nothing into it, so it never turns a shaft out. Saved and sent with the belt's own data. Applied only
 * with Create loaded.
 */
@Mixin(value = BeltBlockEntity.class, remap = false)
abstract class BeltDriveMixin extends KineticBlockEntity implements BeltDriveHolder {
    @Unique private static final String EXILE$PULLEY = "ExileDrivePulley", EXILE$DRIVE = "ExileBeltDrive";
    @Unique private @Nullable DrivePulley exile$pulley;
    @Unique private boolean exile$driven;
    @Unique private float exile$driveRpm;

    private BeltDriveMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public @Nullable DrivePulley exile$pulley() { return exile$pulley; }

    @Override
    public void exile$setPulley(@Nullable DrivePulley pulley) { exile$pulley = pulley; }

    @Override
    public boolean exile$driven() { return exile$driven; }

    @Override
    public float exile$driveRpm() { return exile$driveRpm; }

    @Override
    public void exile$setDrive(boolean driven, float rpm) {
        exile$driven = driven;
        exile$driveRpm = rpm;
    }

    /** A driven belt runs at its drive's speed, not its shaft's. */
    @Override
    public float getSpeed() {
        return exile$driven ? exile$driveRpm : super.getSpeed();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void exile$runDrive(CallbackInfo ci) {
        if (exile$pulley != null && level != null && !level.isClientSide) BeltDrives.tick((BeltBlockEntity) (Object) this, exile$pulley);
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void exile$writeDrive(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (exile$pulley != null) tag.put(EXILE$PULLEY, exile$pulley.save());
        if (exile$driven) tag.putFloat(EXILE$DRIVE, exile$driveRpm);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void exile$readDrive(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        exile$pulley = tag.contains(EXILE$PULLEY) ? DrivePulley.load(tag.getCompound(EXILE$PULLEY)) : null;
        exile$driven = tag.contains(EXILE$DRIVE);
        exile$driveRpm = exile$driven ? tag.getFloat(EXILE$DRIVE) : 0f;
    }
}
