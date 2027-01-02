package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A single-seat roller. Only the server moves it and spends its hopper stock. */
public final class AsphaltPaver extends Entity {
    private static final int CAPACITY = 256;
    private static final ResourceLocation ASPHALT = ResourceLocation.parse("createdieselgenerators:asphalt_block");
    private static final EntityDataAccessor<Integer> LOAD = SynchedEntityData.defineId(AsphaltPaver.class, EntityDataSerializers.INT);
    private Vec3 target;
    private float targetYaw;
    private int steps;
    private BlockPos lastRow;

    public AsphaltPaver(EntityType<? extends AsphaltPaver> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(LOAD, 0); }
    public int load() { return entityData.get(LOAD); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { tag.putInt("Asphalt", load()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(LOAD, Mth.clamp(tag.getInt("Asphalt"), 0, CAPACITY));
    }
    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean canBeCollidedWith() { return isAlive(); }
    @Override protected boolean canAddPassenger(Entity passenger) { return !isVehicle() && passenger instanceof Player; }
    @Override public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player driver ? driver : null;
    }
    @Override public boolean isControlledByLocalInstance() { return !level().isClientSide; }
    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        if (hasPassenger(passenger)) move.accept(passenger, getX(), getY() + .92, getZ());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isVehicle() || !isAlive() || !player.isAlive()) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean asphalt = !held.isEmpty() && ASPHALT.equals(BuiltInRegistries.ITEM.getKey(held.getItem()));
        if (!asphalt && !held.isEmpty()) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer driver) || !level().mayInteract(player, blockPosition())) return InteractionResult.FAIL;
        if (asphalt) {
            int count = Math.min(held.getCount(), CAPACITY - load());
            if (count == 0) {
                Cue.no(driver, blockPosition(), Why.FULL);
                return InteractionResult.FAIL;
            }
            entityData.set(LOAD, load() + count);
            held.shrink(count);
            showLoad(driver);
        } else if (player.isShiftKeyDown()) {
            Item asphaltItem = BuiltInRegistries.ITEM.getOptional(ASPHALT).orElse(null);
            if (load() > 0 && asphaltItem == null) return InteractionResult.FAIL;
            for (int left = load(); left > 0; ) {
                int count = Math.min(left, asphaltItem.getDefaultMaxStackSize());
                player.getInventory().placeItemBackInInventory(new ItemStack(asphaltItem, count));
                left -= count;
            }
            player.getInventory().placeItemBackInInventory(new ItemStack(CommonsRegistries.ASPHALT_PAVER.get()));
            discard();
        } else {
            if (!player.startRiding(this)) return InteractionResult.FAIL;
            showLoad(driver);
        }
        return InteractionResult.CONSUME;
    }

    private void showLoad(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("entity.exile_commons.asphalt_paver.load", load(), CAPACITY), true);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int ticks) {
        target = new Vec3(x, y, z);
        targetYaw = yaw;
        steps = Math.max(1, ticks);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (steps > 0) {
                double f = 1.0 / steps--;
                setPos(position().lerp(target, f));
                setYRot(getYRot() + Mth.wrapDegrees(targetYaw - getYRot()) * (float) f);
            }
            return;
        }
        if (!(level() instanceof ServerLevel level)) return;
        ServerPlayer driver = getControllingPassenger() instanceof ServerPlayer p ? p : null;
        float forward = driver == null || !Float.isFinite(driver.zza) ? 0 : Mth.clamp(driver.zza, -1, 1);
        if (driver != null && onGround() && Float.isFinite(driver.xxa))
            setYRot(getYRot() - Mth.clamp(driver.xxa, -1, 1) * 3);
        Vec3 travel = Vec3.directionFromRotation(0, getYRot()).scale(forward * .12);
        Vec3 before = position();
        move(MoverType.SELF, new Vec3(travel.x, Math.max(-.7, getDeltaMovement().y - .08), travel.z));
        setDeltaMovement(0, onGround() ? 0 : getY() - before.y, 0);
        if (driver == null || forward <= 0 || !onGround() || position().subtract(before).dot(travel) <= 0) {
            lastRow = null;
            return;
        }
        Direction facing = Direction.fromYRot(getYRot());
        BlockPos row = BlockPos.containing(getX(), getY() - .05, getZ()).relative(facing.getOpposite());
        if (!row.equals(lastRow)) {
            lastRow = row;
            pave(level, driver, row, facing);
        }
    }

    void pave(ServerLevel level, ServerPlayer driver, BlockPos row, Direction facing) {
        if (load() == 0) return;
        Item item = BuiltInRegistries.ITEM.getOptional(ASPHALT).orElse(null);
        if (item == null) return;
        BlockState asphalt = RoadSurfaces.of(new ItemStack(item)).orElse(null);
        if (asphalt == null) return;
        int stock = load();
        Direction side = facing.getClockWise();
        for (int i = 0; i < 3 && stock > 0; i++) {
            BlockPos tile = i == 0 ? row : row.relative(i == 1 ? side : side.getOpposite());
            if (RoadPlacement.lay(level, driver, tile, asphalt, ItemStack.EMPTY, Direction.UP) == null) stock--;
        }
        if (stock != load()) {
            entityData.set(LOAD, stock);
            showLoad(driver);
        }
    }
}
