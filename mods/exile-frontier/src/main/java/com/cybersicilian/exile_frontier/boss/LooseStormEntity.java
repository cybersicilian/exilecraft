package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Gale Orrery's storm, out of its glass (Ian, 2026-12-03: "The storm should run loose when the glass is broken").
 * A thundercloud wider than a cart ({@code geo/entity/loose_storm.geo.json}) drifts over the fight after one player and
 * then another, slower than a walk, raining to the ground as it goes, the rain splashing where it lands, and crawling
 * with lightning: bolts run along its belly and snap out of its flanks all the time (Ian, 2026-12-03: "the loose storm
 * needs more rain and lightning fluidity", #2043). Every few seconds it gathers a strike: it crackles twice as fast
 * with all its bolts, flickers and marks a
 * ring on the ground under itself, on a player if one stands beneath it, and {@link #STRIKE_TELEGRAPH_TICKS} later
 * lightning comes down in the ring. Its tells go through the Orrery's {@link AttackDirector}, so they never pile onto the
 * Orrery's own.
 *
 * <p>Nothing can hurt it. It blows itself out when its Orrery falls or leaves, or when the thunderstorm passes, and it
 * is never saved: an Orrery whose glass is broken lets it out again ({@link GaleOrreryEntity}).
 */
public class LooseStormEntity extends Entity implements GeoEntity {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** As long as the Orrery's own strike tells: the cloud flickers and the ring stands this long. */
    static final int STRIKE_TELEGRAPH_TICKS = GaleOrreryEntity.STRIKE_TELEGRAPH_TICKS;
    /** Ticks between strikes; quicker once the Orrery is Dissonant (its third phase). */
    private static final int STRIKE_EVERY = 70;
    private static final int STRIKE_EVERY_DISSONANT = 45;
    /** Blocks a tick at most: about half a walk, so a player who keeps moving is never caught. */
    private static final double SPEED = 0.12;
    /** How high over the player it follows it hangs. */
    private static final double HEIGHT = 7.0;
    /** How far out from under its middle a player still counts as beneath it, in blocks. */
    private static final double UNDER = 3.0;
    /** Ticks before it turns to follow someone else. */
    private static final int FOLLOW_TICKS = 160;
    public static final byte GATHER_CUE = 75;
    public static final byte STRIKE_CUE = 76;
    private static final RawAnimation CHURN = RawAnimation.begin().thenLoop("animation.loose_storm.idle");
    private static final RawAnimation RAIN = RawAnimation.begin().thenLoop("animation.loose_storm.rain");
    private static final RawAnimation CRACKLE = RawAnimation.begin().thenLoop("animation.loose_storm.crackle");
    /** How far the rain reaches under the cloud's middle, in blocks: past this the ground is too far to splash. */
    private static final int RAIN_REACH = 9;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** The Orrery it broke out of, by entity id; found again by distance if lost. */
    private int orreryId = -1;
    private int lostTicks;
    @Nullable
    private UUID following;
    private int followTicks;
    private int strikeTimer;
    /** The strike being gathered: where it lands and ticks until it does; null between strikes. */
    @Nullable
    private BlockPos strikeAt;
    private int strikeTicks;
    /** Client: the tick each cue last arrived. */
    private int gathered = -1000;
    private int struck = -1000;
    /** Client: where the server last put it, eased toward over {@link #lerpSteps} ticks. */
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private int lerpSteps;

    public LooseStormEntity(EntityType<? extends LooseStormEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Server: lets it out of {@code orrery}'s glass at {@code at}. */
    public void loose(GaleOrreryEntity orrery, Vec3 at) {
        orreryId = orrery.getId();
        moveTo(at.x, at.y - getBbHeight() / 2.0, at.z, 0.0F, 0.0F);
    }

    /** Whether it is the storm out of {@code orrery}'s glass. */
    public boolean from(GaleOrreryEntity orrery) {
        return orreryId == orrery.getId();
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
        controllers.add(new AnimationController<>(this, "churn", 0, state -> state.setAndContinue(CHURN)));
        controllers.add(new AnimationController<>(this, "rain", 0, state -> state.setAndContinue(RAIN)));
        controllers.add(new AnimationController<>(this, "crackle", 0, state -> {
            state.getController().setAnimationSpeed(gathering() ? 2.0 : 1.0);
            return state.setAndContinue(CRACKLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** The cloud and its rain reach past the hitbox, the rain down to the ground: draw it while any of it shows. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(0.5, 1.5, 0.5).expandTowards(0.0, -RAIN_REACH, 0.0);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == GATHER_CUE) {
            gathered = tickCount;
        } else if (id == STRIKE_CUE) {
            struck = tickCount;
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Client: the strike's forks show as it lands and flicker while it gathers. */
    public boolean flashing() {
        int since = tickCount - struck;
        int gathering = tickCount - gathered;
        boolean flicker = gathering < STRIKE_TELEGRAPH_TICKS && gathering % 6 < 2;
        return (since >= 0 && since <= 4) || flicker;
    }

    /** Client: a strike is gathering, so all its bolts crawl and flick, twice as fast. */
    public boolean gathering() {
        return tickCount - gathered < STRIKE_TELEGRAPH_TICKS;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpSteps = steps;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (lerpSteps > 0) {
                double f = 1.0 / lerpSteps--;
                setPos(getX() + (lerpX - getX()) * f, getY() + (lerpY - getY()) * f, getZ() + (lerpZ - getZ()) * f);
            }
            rain();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        GaleOrreryEntity orrery = orrery();
        boolean spent = orrery == null ? ++lostTicks > 100 : !orrery.isAlive() || !Sky.thunderingAt(level, blockPosition());
        if (spent) { // its Orrery fell or left, or the thunderstorm passed
            blowOut(level);
            return;
        }
        if (orrery == null) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
        } else {
            lostTicks = 0;
            drift(orrery);
            strike(level, orrery);
        }
        setPos(position().add(getDeltaMovement()));
    }

    /**
     * Client: the rain splashing where it lands under the cloud (the model draws it falling), and a drip or two out of
     * its belly. Only where the ground is in its reach.
     */
    private void rain() {
        double half = getBbWidth() / 2.0;
        for (int i = 0; i < 6; i++) {
            double x = getX() + (random.nextDouble() * 2.0 - 1.0) * half * 0.85;
            double z = getZ() + (random.nextDouble() * 2.0 - 1.0) * half * 0.6;
            int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            if (ground > getY() || ground < getY() - RAIN_REACH) continue;
            level().addParticle(i < 4 ? ParticleTypes.RAIN : ParticleTypes.SPLASH, x, ground + 0.05, z, 0.0, 0.0, 0.0);
        }
        if (random.nextInt(3) == 0) {
            level().addParticle(ParticleTypes.FALLING_WATER, getX() + (random.nextDouble() * 2.0 - 1.0) * half,
                    getY() + 0.8, getZ() + (random.nextDouble() * 2.0 - 1.0) * half * 0.7, 0.0, 0.0, 0.0);
        }
    }

    @Nullable
    private GaleOrreryEntity orrery() {
        Entity e = orreryId >= 0 ? level().getEntity(orreryId) : null;
        if (e instanceof GaleOrreryEntity o) {
            return o; // fallen or not: a fallen one takes its storm with it
        }
        if (tickCount % 20 == 0) {
            for (GaleOrreryEntity o : level().getEntitiesOfClass(GaleOrreryEntity.class, getBoundingBox().inflate(64.0))) {
                if (o.isAlive()) {
                    orreryId = o.getId();
                    return o;
                }
            }
        }
        return null;
    }

    /** Hangs over the player it follows, wandering a little, and turns to someone else now and then. */
    private void drift(GaleOrreryEntity orrery) {
        List<Player> players = orrery.playersInReach();
        Player followed = players.stream().filter(p -> p.getUUID().equals(following)).findFirst().orElse(null);
        if (followed == null || ++followTicks > FOLLOW_TICKS) {
            followed = players.isEmpty() ? null : players.get(random.nextInt(players.size()));
            following = followed == null ? null : followed.getUUID();
            followTicks = 0;
        }
        Vec3 over = followed != null ? followed.position() : orrery.position().subtract(0.0, HEIGHT - 2.0, 0.0);
        Vec3 goal = over.add(Math.sin(tickCount / 40.0) * 3.0, HEIGHT, Math.cos(tickCount / 53.0) * 3.0);
        Vec3 toGoal = goal.subtract(position().add(0.0, getBbHeight() / 2.0, 0.0));
        Vec3 push = toGoal.lengthSqr() < 1.0E-4 ? Vec3.ZERO : toGoal.normalize().scale(Math.min(SPEED, toGoal.length() * 0.05));
        setDeltaMovement(getDeltaMovement().scale(0.85).add(push.scale(0.15)));
    }

    /** Gathers a strike every few seconds, marks it, and brings the lightning down on the mark. */
    private void strike(ServerLevel level, GaleOrreryEntity orrery) {
        if (strikeAt != null) {
            if (--strikeTicks <= 0) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(Vec3.atBottomCenterOf(strikeAt));
                    level.addFreshEntity(bolt);
                }
                level.broadcastEntityEvent(this, STRIKE_CUE);
                strikeAt = null;
            } else if (strikeTicks % 3 == 0) {
                ring(level, strikeAt);
            }
            return;
        }
        int every = orrery.phase() >= 3 ? STRIKE_EVERY_DISSONANT : STRIKE_EVERY;
        if (++strikeTimer < every) {
            return;
        }
        Player under = null;
        for (Player p : orrery.playersInReach()) {
            double dx = p.getX() - getX();
            double dz = p.getZ() - getZ();
            if (dx * dx + dz * dz <= UNDER * UNDER && p.getY() < getY()) {
                under = p;
                break;
            }
        }
        BlockPos at = under != null ? under.blockPosition()
                : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, blockPosition());
        if (!orrery.director().admit(under == null ? null : under.getUUID(), level.getGameTime(), STRIKE_TELEGRAPH_TICKS)) {
            strikeTimer -= 10; // two tells already in the air: try again half a second later
            return;
        }
        strikeTimer = 0;
        strikeAt = at;
        strikeTicks = STRIKE_TELEGRAPH_TICKS;
        level.broadcastEntityEvent(this, GATHER_CUE);
        level.playSound(null, at, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.0F, 1.6F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.0F, 0.5F);
    }

    /** The warning ring, as the Orrery's own strikes draw it. */
    static void ring(ServerLevel level, BlockPos pos) {
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            level.sendParticles(FX.get("mark"), pos.getX() + 0.5 + Math.cos(a) * 1.5, pos.getY() + 0.1,
                    pos.getZ() + 0.5 + Math.sin(a) * 1.5, 1, 0, 0, 0, 0);
        }
    }

    /** The storm is spent: it tears apart into cloud. */
    private void blowOut(ServerLevel level) {
        level.sendParticles(FX.get("stormcloud"), getX(), getY() + getBbHeight() / 2.0, getZ(), 50, 1.5, 0.6, 1.5, 0.05);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 2.0F, 0.5F);
        discard();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }
}
