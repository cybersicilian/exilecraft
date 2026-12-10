package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.SplitPool;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A splinter (docs/bosses/03-splinter-matriarch.md § Adds): one of the two dozen pieces the Splinter Matriarch bursts
 * into at half health, or of the dozen of her converge. It is a splinterling's body and head without legs, round a
 * tall shard of her glass, and it goes where she sends it: down a {@link Leg route} of straight stretches through the
 * air, each at its own pace (down her strands, up a silk line, home along a wall), and with no route left, skittering
 * over the floor of her hollow at 0.25 block/tick.
 *
 * <p>One hit breaks it. A shatter splinter {@link #counts counts}: broken, or left away when she reforms, it takes its
 * share of her health through her {@link SplitPool}. A converge splinter is {@link #shield shielded} and
 * {@link #cuts cuts} whoever stands on its line as it flies. It lives only while she does, and is never saved.
 */
public class SplinterEntity extends Mob implements GeoEntity {
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** A stretch of a route: where it ends, and how fast it goes, in blocks a tick. */
    record Leg(Vec3 to, double speed) {}

    /** Its skitter over the floor, blocks a tick. */
    static final double SKITTER = 0.25;
    /** How near a player's body its line passes to cut them, in blocks. */
    static final double LINE_REACH = 0.8;
    /** It wanders no farther than this from the spot it was told to wander round. */
    private static final double WANDER = 9.0;
    /** Ticks it outlives her (her death, her chunk lost) before it falls apart itself. */
    private static final int ORPHAN = 40;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Deque<Leg> route = new ArrayDeque<>();
    private final Set<UUID> cutAlready = new HashSet<>();
    private @Nullable UUID owner;
    private @Nullable Vec3 wanderRound, wanderTo;
    private boolean counts, shielded;
    private float cut;
    private int alone;

    public SplinterEntity(EntityType<? extends SplinterEntity> type, Level level) {
        super(type, level);
    }

    /** One hit: a single point of health and no armour. */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1.0)
                .add(Attributes.MOVEMENT_SPEED, SKITTER)
                .add(Attributes.FOLLOW_RANGE, 1.0);
    }

    /** A splinter of {@code her} at {@code at}, sent nowhere yet. */
    static SplinterEntity spawn(ServerLevel level, SplinterMatriarchEntity her, Vec3 at, boolean counts) {
        SplinterEntity it = new SplinterEntity(FrontierRegistries.SPLINTER.get(), level);
        it.owner = her.getUUID();
        it.counts = counts;
        it.moveTo(at.x, at.y, at.z, her.getRandom().nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(it);
        return it;
    }

    // ---- where she sends it ----

    /** Sets it off down {@code legs} at once, from where it is; any route it had is dropped. */
    void route(List<Leg> legs) {
        route.clear();
        route.addAll(legs);
    }

    /** With no route left it skitters about within reach of {@code round}, on the floor. */
    void wander(Vec3 round) {
        wanderRound = round;
        wanderTo = null;
    }

    /** True while it is on a route. */
    boolean travelling() {
        return !route.isEmpty();
    }

    /** Can't be hit (a converge splinter: only a ridge on its line stops it). */
    void shield() {
        shielded = true;
    }

    /** Hurts whoever stands within {@link #LINE_REACH} of its route as it flies it, {@code damage} each, once. */
    void cuts(float damage) {
        cut = damage;
    }

    @Nullable SplinterMatriarchEntity owner() {
        return owner != null && level() instanceof ServerLevel level
                && level.getEntity(owner) instanceof SplinterMatriarchEntity her && her.isAlive() ? her : null;
    }

    // ---- its life ----

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level) steer(level);
        if (!isRemoved()) super.tick(); // broken on a ridge in its flight
    }

    private void steer(ServerLevel level) {
        if (owner() == null) {
            if (++alone > ORPHAN) discard();
        } else {
            alone = 0;
        }
        Leg leg = route.peek();
        if (leg != null) {
            glide(level, leg);
        } else {
            skitter();
        }
    }

    /** Straight down its leg through the air, its shard trailing glints. */
    private void glide(ServerLevel level, Leg leg) {
        noPhysics = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        Vec3 at = position(), to = leg.to();
        Vec3 next;
        if (at.distanceTo(to) <= leg.speed()) {
            next = to;
            route.poll();
        } else {
            next = at.add(to.subtract(at).normalize().scale(leg.speed()));
        }
        if (shielded && cut > 0.0F && ShardRidgeBlock.across(level, at, next) != null) { // a ridge on its line stops it
            level.sendParticles(FX.get("shard"), at.x, at.y + 0.3, at.z, 8, 0.15, 0.15, 0.15, 0.08);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 2.0F, 1.6F);
            discard();
            return;
        }
        if (cut > 0.0F) cutAlong(level, at, next);
        face(to);
        setPos(next.x, next.y, next.z);
        if (tickCount % 2 == 0) level.sendParticles(FX.get("glint"), next.x, next.y + 0.3, next.z, 1, 0.05, 0.05, 0.05, 0.0);
    }

    /** About the floor round its spot, a new heading now and then; it climbs what it runs into as a spider does. */
    private void skitter() {
        noPhysics = false;
        setNoGravity(false);
        if (wanderRound == null) return;
        boolean there = wanderTo == null || Mth.square(wanderTo.x - getX()) + Mth.square(wanderTo.z - getZ()) < 0.5;
        if (there || random.nextInt(50) == 0) {
            double a = random.nextDouble() * Math.PI * 2.0, r = random.nextDouble() * WANDER;
            wanderTo = wanderRound.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
        }
        Vec3 flat = new Vec3(wanderTo.x - getX(), 0.0, wanderTo.z - getZ());
        Vec3 step = flat.lengthSqr() < 1.0E-4 ? Vec3.ZERO : flat.normalize().scale(SKITTER);
        setDeltaMovement(step.x, horizontalCollision ? 0.2 : getDeltaMovement().y, step.z);
        face(wanderTo);
    }

    private void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Everyone whose body the stretch {@code from} to {@code to} passes within reach of is cut, once a splinter. */
    private void cutAlong(ServerLevel level, Vec3 from, Vec3 to) {
        SplinterMatriarchEntity her = owner();
        AABB box = new AABB(from, to).inflate(LINE_REACH + 1.0);
        for (Player p : level.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            if (cutAlready.contains(p.getUUID())) continue;
            Vec3 body = p.getBoundingBox().getCenter();
            if (distance(body, from, to) > LINE_REACH + p.getBbWidth() / 2) continue;
            cutAlready.add(p.getUUID());
            DamageSource source = her != null ? BossDamage.shot(this, her, "splinter_matriarch_splinter") : damageSources().magic();
            p.hurt(source, cut);
        }
    }

    /** How far {@code p} lies from the segment {@code a} to {@code b}. */
    static double distance(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        double len = d.lengthSqr();
        double t = len <= 0 ? 0 : Mth.clamp(p.subtract(a).dot(d) / len, 0, 1);
        return a.add(d.scale(t)).distanceTo(p);
    }

    // ---- one hit, and what it costs her ----

    /**
     * Only a blow breaks it (a player's, a pet's, an arrow's), or her calling it in: never a wall it ends a route
     * against, water or a fall, which would take her health with no one's doing.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (shielded || source.getEntity() == null) return false;
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(FX.get("shard"), getX(), getY() + 0.3, getZ(), 8, 0.15, 0.15, 0.15, 0.08);
        SplinterMatriarchEntity her = owner();
        if (counts && her != null) her.splinterLost();
    }

    /** It breaks at once: no tumbling over for a second as a mob does. */
    @Override
    protected void tickDeath() {
        if (++deathTime >= 2 && !level().isClientSide) remove(RemovalReason.KILLED);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.HOSTILE, 0.15F, 1.8F);
    }

    @Override
    public float getVoicePitch() {
        return 1.6F + (random.nextFloat() - 0.5F) * 0.3F;
    }

    /** No clips of its own: the model turns its shard (client/model/SplinterGeoModel). */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
