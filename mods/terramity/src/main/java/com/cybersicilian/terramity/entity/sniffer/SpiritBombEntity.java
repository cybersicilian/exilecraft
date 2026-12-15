package com.cybersicilian.terramity.entity.sniffer;

import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.registry.PortDamage;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Super Sniffer's Spirit Bomb (specs/sniffers.md §5): a sun raised 28 blocks over the boss that swells for seven
 * seconds while light streams into it, is thrown along the boss's aim at 7 seconds, and bursts every 4 ticks for the
 * last two: 30 energy damage to everything living within 15 blocks, then 500 puffs of blue smoke and it is gone.
 * <p>
 * Fixed from upstream (§12.2-3): the inflowing light is drawn (upstream spawned it on the server, where nobody saw
 * it); each burst hits each victim once (upstream's lattice hit a player 4 to 12 times); and the bomb stops where it
 * lands, carving one crater of {@link #CRATER} blocks (if mobGriefing, no block entities) instead of a 30-block
 * shaft along its fall.
 */
public class SpiritBombEntity extends Entity implements GeoEntity {
    static final int THROW = 140, END = 180;
    static final double BLAST = 15;
    static final int CRATER = 8;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable
    private UUID owner;
    private boolean landed;

    public SpiritBombEntity(EntityType<? extends SpiritBombEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
        setNoGravity(true);
        setSilent(true);
        setInvulnerable(true);
    }

    static void raise(LivingEntity boss, Vec3 at) {
        SpiritBombEntity bomb = PortEntities.SPIRIT_BOMB.get().create(boss.level());
        if (bomb == null) return;
        bomb.owner = boss.getUUID();
        bomb.setPos(at);
        bomb.setYRot(boss.getRandom().nextFloat() * 360F);
        boss.level().addFreshEntity(bomb);
        boss.level().playSound(null, at.x, at.y, at.z, PortSounds.get("super_sniffer_spirit_bomb_start"), SoundSource.HOSTILE, 6F, 1F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (tickCount < 120) gather();
            return;
        }
        ServerLevel server = (ServerLevel) level();
        LivingEntity boss = owner == null ? null : server.getEntity(owner) instanceof LivingEntity l && l.isAlive() ? l : null;
        if (boss != null && tickCount == THROW) {
            Vec3 target = boss instanceof SnifferBoss s ? s.aim() : null;
            Vec3 aim = target == null ? boss.getViewVector(1F) : target.subtract(position()).normalize();
            setNoGravity(false);
            setDeltaMovement(aim.x * 2, aim.y * 0.8, aim.z * 2);
        }
        if (!isNoGravity() && !landed) fall();
        if (boss != null && tickCount >= THROW && tickCount % 4 == 0) burst(server, boss);
        if (tickCount >= END) {
            server.sendParticles(PortParticles.Kind.blue_energy_smoke.type(), getX(), getY(), getZ(), 500, 7, 7, 7, 0.5);
            discard();
        }
    }

    /** Light from all around flows in (client side, where particles are drawn). */
    private void gather() {
        for (int i = 0; i < 30; i++) {
            double dx = (random.nextDouble() * 2 - 1) * 48, dy = (random.nextDouble() * 2 - 1) * 48, dz = (random.nextDouble() * 2 - 1) * 48;
            level().addParticle(PortParticles.Kind.laser.type(), getX() + dx, getY() + dy, getZ() + dz, -dx / 16, -dy / 16, -dz / 16);
        }
    }

    /** A living thing's fall: gravity, drag, and it stays where it lands. */
    private void fall() {
        Vec3 v = getDeltaMovement();
        move(MoverType.SELF, v);
        if (onGround() || horizontalCollision) {
            landed = true;
            setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
        } else {
            setDeltaMovement(v.x * 0.91, (v.y - 0.08) * 0.98, v.z * 0.91);
        }
    }

    private void burst(ServerLevel server, LivingEntity boss) {
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 3F, 1F);
        Vec3 centre = position();
        DamageSource energy = PortDamage.of(server, PortDamage.ENERGY, this, boss);
        for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(BLAST),
                e -> e != boss && e.isAlive() && e.getBoundingBox().distanceToSqr(centre) <= BLAST * BLAST)) {
            e.invulnerableTime = 0;
            e.hurt(energy, 30F);
        }
        if (server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) carve(server, blockPosition());
    }

    /** Clears every soft-enough block (destroy speed 0 to 8, no block entity) in a ball around the bomb. */
    private static void carve(ServerLevel server, BlockPos centre) {
        int r2 = CRATER * CRATER;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-CRATER, -CRATER, -CRATER), centre.offset(CRATER, CRATER, CRATER))) {
            if (p.distSqr(centre) > r2 || !server.isLoaded(p)) continue;
            BlockState state = server.getBlockState(p);
            if (state.isAir() || state.hasBlockEntity()) continue;
            float hardness = state.getDestroySpeed(server, p);
            if (hardness >= 0 && hardness <= 8) server.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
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
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256 * 256;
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

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = RawAnimation.begin().thenLoop("idle");
        controllers.add(new AnimationController<>(this, "idle", 0, state -> state.setAndContinue(idle)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
