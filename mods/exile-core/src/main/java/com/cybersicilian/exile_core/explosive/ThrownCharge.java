package com.cybersicilian.exile_core.explosive;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * A lit charge in the world. It moves by its casing ({@link Casing}): plain rolls and settles, sticky holds to the
 * first block face or creature it touches (riding the creature), bouncy keeps bouncing. When the fuse runs out its
 * burst goes off ({@link Blasts}). It is a thrown projectile (#exile_core:projectiles/thrown), so harm it does trains
 * Throwing, and a dispenser can throw it.
 */
public final class ThrownCharge extends Projectile implements ItemSupplier {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(ThrownCharge.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> FUSE = SynchedEntityData.defineId(ThrownCharge.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(ThrownCharge.class, EntityDataSerializers.BOOLEAN);
    /** How much speed a bouncy shell keeps off a wall or floor. */
    private static final double BOUNCE = 0.75;
    /** How much a plain charge keeps off a wall it hits. */
    private static final double THUD = 0.2;
    private static final double GRAVITY = 0.04;

    /** The face of the block it sticks to, and that block; null while loose. */
    @Nullable private Direction face;
    @Nullable private BlockPos anchor;
    /** Its last real motion, for which way a bore charge cuts. */
    private Vec3 heading = Vec3.ZERO;
    private int bumpCooldown;
    /** A buried mine waits for a hostile to step on its supporting block. */
    private boolean mine;
    private boolean tripped;
    private static final int TRIPPED_FUSE = 10;

    public ThrownCharge(EntityType<? extends ThrownCharge> type, Level level) {
        super(type, level);
    }

    public ThrownCharge(Level level, LivingEntity thrower, ItemStack stack) {
        this(Explosives.THROWN_CHARGE.get(), level);
        setOwner(thrower);
        setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        arm(stack);
    }

    public ThrownCharge(Level level, double x, double y, double z, ItemStack stack) {
        this(Explosives.THROWN_CHARGE.get(), level);
        setPos(x, y, z);
        arm(stack);
    }

    private void arm(ItemStack stack) {
        entityData.set(ITEM, stack.copyWithCount(1));
        entityData.set(FUSE, ChargeTable.fuse(kind()));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
        builder.define(FUSE, ChargeKind.POWDER_BOMB.fuse);
        builder.define(STUCK, false);
    }

    @Override
    public ItemStack getItem() {
        return entityData.get(ITEM);
    }

    public ChargeKind kind() {
        return getItem().getItem() instanceof ChargeItem c ? c.kind() : ChargeKind.POWDER_BOMB;
    }

    public Casing casing() {
        return Casing.of(getItem());
    }

    /** Ticks left on the fuse. */
    public int fuse() {
        return entityData.get(FUSE);
    }

    boolean stuck() {
        return entityData.get(STUCK);
    }

    void setFuse(int ticks) {
        entityData.set(FUSE, Math.max(1, ticks));
    }

    public boolean tripped() { return tripped; }

    /** Keep the support and firing position separate from the concealed entity. */
    void bury(BlockPos on) {
        setPos(on.getX() + 0.5, on.getY() + 1.0, on.getZ() + 0.5);
        stick(Direction.UP);
        setPos(getX(), on.getY() + 1 - getBbHeight() - .02, getZ());
        setInvisible(true);
        mine = true;
    }

    /** Return to Sender: off whatever held it and thrown on by {@code by}, its fuse still burning. */
    void throwBack(LivingEntity by) {
        stopRiding();
        face = null;
        anchor = null;
        mine = false;
        setInvisible(false);
        entityData.set(STUCK, false);
        setNoGravity(false);
        setOwner(by);
        setPos(by.getX(), by.getEyeY() - 0.1, by.getZ());
        shootFromRotation(by, by.getXRot(), by.getYRot(), 0.0F, ChargeTable.speed(kind()), 1.0F);
        knock(SoundEvents.SNOWBALL_THROW);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return Defusing.use(this, player, hand);
    }

    /** Which way a bore cuts: into the face it sticks to, else on along its last flight. */
    public Direction boreDirection() {
        if (face != null) return face.getOpposite();
        return heading.lengthSqr() < 1.0E-6 ? Direction.DOWN : Direction.getNearest(heading.x, heading.y, heading.z);
    }

    @Override
    public void tick() {
        super.tick();
        if (!isPassenger()) {
            if (entityData.get(STUCK)) hold();
            else fly();
        }
        if (level().isClientSide) {
            if (!isInvisible() && tickCount % 2 == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY() + getBbHeight(), getZ(), 0, 0.02, 0);
            return;
        }
        if (mine) {
            if (anchor == null) {
                mine = false;
                setInvisible(false);
                return;
            }
            var plate = new net.minecraft.world.phys.AABB(anchor.above());
            if (level().getEntitiesOfClass(LivingEntity.class, plate,
                    e -> e instanceof Enemy && e.isAlive() && e.onGround() && e.getOnPos().equals(anchor)).isEmpty()) return;
            mine = false;
            tripped = true;
            setInvisible(false);
            setPos(getX(), anchor.getY() + 1, getZ());
            entityData.set(FUSE, TRIPPED_FUSE);
            knock(SoundEvents.TRIPWIRE_CLICK_ON);
        }
        int left = fuse() - 1;
        entityData.set(FUSE, left);
        if (left <= 0) {
            try {
                Blasts.burst((ServerLevel) level(), this, getOwner(), kind(), position().add(0, getBbHeight() / 2, 0), boreDirection(),
                        BlackPowder.power(getItem()));   // the powder's grade (#986)
            } finally {
                discard();
            }
        }
    }

    private void fly() {
        Vec3 v = getDeltaMovement();
        if (!level().isClientSide && --bumpCooldown <= 0) {
            EntityHitResult hit = ProjectileUtil.getEntityHitResult(level(), this, position(), position().add(v),
                    getBoundingBox().expandTowards(v).inflate(1.0), this::canHitEntity);
            if (hit != null && !EventHooks.onProjectileImpact(this, hit)) {
                bump(hit.getEntity(), v);
                if (isPassenger()) return;
                v = getDeltaMovement();
            }
        }
        if (v.lengthSqr() > 1.0E-4) heading = v;
        move(MoverType.SELF, v);
        Vec3 after = getDeltaMovement();
        boolean hitX = v.x != 0 && after.x == 0, hitZ = v.z != 0 && after.z == 0;
        if (hitX || hitZ || verticalCollision) land(v, hitX, verticalCollision, hitZ);
        if (entityData.get(STUCK)) return;
        Vec3 n = getDeltaMovement().scale(isInWater() ? 0.8 : 0.98);
        if (onGround() && casing() != Casing.BOUNCY) n = n.multiply(0.6, 1, 0.6);
        if (!isNoGravity()) n = n.add(0, -GRAVITY, 0);
        setDeltaMovement(n);
    }

    private void land(Vec3 v, boolean hitX, boolean hitY, boolean hitZ) {
        double speed = v.length();
        switch (casing()) {
            case STICKY -> stick(hitY ? (v.y < 0 ? Direction.UP : Direction.DOWN)
                    : hitX ? (v.x > 0 ? Direction.WEST : Direction.EAST) : (v.z > 0 ? Direction.NORTH : Direction.SOUTH));
            case BOUNCY -> setDeltaMovement(hitX ? -v.x * BOUNCE : v.x,
                    hitY ? (Math.abs(v.y) > 0.12 ? -v.y * BOUNCE : 0) : v.y, hitZ ? -v.z * BOUNCE : v.z);
            case PLAIN -> {
                Vec3 now = getDeltaMovement();
                setDeltaMovement(hitX ? -v.x * THUD : now.x, now.y, hitZ ? -v.z * THUD : now.z);
            }
        }
        if (speed > 0.2) knock(casing() == Casing.BOUNCY ? SoundEvents.SLIME_BLOCK_HIT : SoundEvents.STONE_HIT);
    }

    private void stick(Direction on) {
        face = on;
        anchor = BlockPos.containing(position()).relative(on.getOpposite());
        entityData.set(STUCK, true);
        setDeltaMovement(Vec3.ZERO);
        setNoGravity(true);
        knock(SoundEvents.HONEY_BLOCK_HIT);
    }

    /** Stuck to a block: drops loose when the block goes. */
    private void hold() {
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide || anchor == null || !level().getBlockState(anchor).isAir()) return;
        face = null;
        anchor = null;
        entityData.set(STUCK, false);
        setNoGravity(false);
    }

    private void bump(Entity target, Vec3 v) {
        bumpCooldown = 5;
        switch (casing()) {
            case STICKY -> {
                if (startRiding(target, true)) {
                    setDeltaMovement(Vec3.ZERO);
                    knock(SoundEvents.HONEY_BLOCK_HIT);
                }
            }
            case BOUNCY -> setDeltaMovement(-v.x * BOUNCE, Math.abs(v.y) * 0.5, -v.z * BOUNCE);
            case PLAIN -> setDeltaMovement(-v.x * 0.1, 0.1, -v.z * 0.1);
        }
    }

    private void knock(SoundEvent sound) {
        if (!level().isClientSide) playSound(sound, 0.5F, 1.2F);
    }

    @Override
    public boolean shouldBeSaved() {
        return super.shouldBeSaved() && !getItem().isEmpty();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!getItem().isEmpty()) tag.put("Item", getItem().save(registryAccess()));
        tag.putInt("Fuse", fuse());
        if (mine) tag.putBoolean("Mine", true);
        if (tripped) tag.putBoolean("Tripped", true);
        if (face != null && anchor != null) {
            tag.putString("Face", face.getName());
            tag.put("Anchor", NbtUtils.writeBlockPos(anchor));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Item")) ItemStack.parse(registryAccess(), tag.getCompound("Item")).ifPresent(s -> entityData.set(ITEM, s));
        entityData.set(FUSE, tag.getInt("Fuse"));
        mine = tag.getBoolean("Mine");
        tripped = tag.getBoolean("Tripped");
        if (mine) setInvisible(true);
        face = tag.contains("Face") ? Direction.byName(tag.getString("Face")) : null;
        anchor = NbtUtils.readBlockPos(tag, "Anchor").orElse(null);
        boolean stuck = face != null && anchor != null;
        entityData.set(STUCK, stuck);
        setNoGravity(stuck);
    }
}
