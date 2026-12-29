package com.cybersicilian.exile_wilderness.block.cavern;

import com.cybersicilian.exile_wilderness.entity.WildEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lightweight invisible seat entity anchored to a {@link CavernChairBlock} or {@link CavernCouchBlock}. Discards itself
 * as soon as its rider dismounts or the supporting furniture block is removed.
 */
public class CavernSeatEntity extends Entity {
    public CavernSeatEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static InteractionResult sit(Level level, BlockPos pos, Player player, Direction facing, double seatY) {
        if (player.isShiftKeyDown() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        List<CavernSeatEntity> existing = level.getEntitiesOfClass(CavernSeatEntity.class, new AABB(pos));
        if (!existing.isEmpty()) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            CavernSeatEntity seat = new CavernSeatEntity(WildEntities.CAVERN_SEAT.get(), level);
            seat.setPos(pos.getX() + 0.5, pos.getY() + seatY, pos.getZ() + 0.5);
            seat.setYRot(facing.toYRot());
            level.addFreshEntity(seat);
            player.startRiding(seat);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            BlockState state = level().getBlockState(blockPosition());
            boolean valid = state.getBlock() instanceof CavernChairBlock || state.getBlock() instanceof CavernCouchBlock;
            if (getPassengers().isEmpty() || !valid) {
                discard();
            } else if (tickCount % 20 == 0 && state.is(com.cybersicilian.exile_wilderness.block.WildBlocks.CHAIR.get())
                    && getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer player) {
                com.cybersicilian.exile_core.stamina.Stamina.restore(player, 10);
            }
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Direction facing = Direction.fromYRot(getYRot());
        BlockPos front = blockPosition().relative(facing);
        if (level().getBlockState(front).getCollisionShape(level(), front).isEmpty()) {
            return new Vec3(front.getX() + 0.5, front.getY() + 0.1, front.getZ() + 0.5);
        }
        return new Vec3(getX(), blockPosition().getY() + 1.0, getZ());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }
}
