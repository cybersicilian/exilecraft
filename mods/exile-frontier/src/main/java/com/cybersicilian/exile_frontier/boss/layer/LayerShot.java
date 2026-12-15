package com.cybersicilian.exile_frontier.boss.layer;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A layered fight's own projectile (#2065: never a vanilla one): the Wither's soul skull, the Dragon's breath bolt and
 * the winches' harpoons, a falling star, the Keepers' gust bolt, bog arrow and sun ember. Each is its own entity type
 * ({@link LayerRegistry}) on this one body, so each takes its own model when its art lands; until then it is drawn as
 * its trail of particles, sent by the server so it shows whether or not it is on a player's screen
 * ({@code NoopRenderer}, the stand-in the Archon's frost pattern uses). The fight that fires one flies it: a velocity,
 * a pull of gravity, an optional quarry it turns toward, how many hits knock it out of the air, and what happens where
 * it lands. Never saved: a fight fires again.
 */
public class LayerShot extends Entity {
    private Vec3 velocity = Vec3.ZERO;
    private int life = 200;
    private double gravity;
    private double reach = 0.5;
    private int hitsLeft;
    private @Nullable UUID quarry;
    private double turn;
    private @Nullable ParticleOptions trail;
    private Predicate<Entity> strikes = e -> false;
    private BiConsumer<LayerShot, Entity> onStrike = (shot, hit) -> {};
    private BiConsumer<LayerShot, Vec3> onLand = (shot, at) -> {};
    private boolean landed;

    public LayerShot(EntityType<? extends LayerShot> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Fires one of {@code type} from {@code from} at {@code velocity} blocks a tick, to live {@code life} ticks. */
    public static LayerShot fire(ServerLevel level, EntityType<LayerShot> type, Vec3 from, Vec3 velocity, int life) {
        LayerShot shot = new LayerShot(type, level);
        shot.setPos(from);
        shot.velocity = velocity;
        shot.life = life;
        level.addFreshEntity(shot);
        return shot;
    }

    public LayerShot gravity(double perTick) {
        this.gravity = perTick;
        return this;
    }

    /** How near a struck body's box it passes to strike it, in blocks. */
    public LayerShot reach(double blocks) {
        this.reach = blocks;
        return this;
    }

    /** Turns toward {@code quarry} by up to {@code degrees} a tick. */
    public LayerShot homing(UUID quarry, double degrees) {
        this.quarry = quarry;
        this.turn = Math.toRadians(degrees);
        return this;
    }

    /** It can be knocked out of the air: {@code hits} blows or shots end it where it is. */
    public LayerShot shootable(int hits) {
        this.hitsLeft = hits;
        return this;
    }

    public LayerShot trail(ParticleOptions particle) {
        this.trail = particle;
        return this;
    }

    /** What it strikes in flight, and what the strike does; it ends on its first strike. */
    public LayerShot strikes(Predicate<Entity> who, BiConsumer<LayerShot, Entity> then) {
        this.strikes = who;
        this.onStrike = then;
        return this;
    }

    /** What happens where it ends: on a block, on a strike, shot down or at the end of its life. */
    public LayerShot lands(BiConsumer<LayerShot, Vec3> then) {
        this.onLand = then;
        return this;
    }

    /** Sets its course anew: a body the fight flies itself (the Wither's severed heads). */
    public void steer(Vec3 velocity) {
        this.velocity = velocity;
    }

    public Vec3 velocity() {
        return velocity;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (landed) return;
        Entity q = quarry == null ? null : level.getEntity(quarry);
        if (q != null && q.isAlive()) {
            Vec3 want = q.getBoundingBox().getCenter().subtract(position());
            double speed = velocity.length();
            if (want.lengthSqr() > 1.0E-4 && speed > 1.0E-4) {
                Vec3 to = want.normalize(), now = velocity.normalize();
                double angle = Math.acos(Math.max(-1.0, Math.min(1.0, now.dot(to))));
                double t = angle <= turn ? 1.0 : turn / angle;
                velocity = now.add(to.subtract(now).scale(t)).normalize().scale(speed);
            }
        }
        velocity = velocity.add(0.0, -gravity, 0.0);
        Vec3 from = position(), to = from.add(velocity);
        BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
        AABB swept = new AABB(from, to).inflate(reach);
        for (Entity e : level.getEntities(this, swept, strikes)) {
            if (e.getBoundingBox().inflate(reach).clip(from, to).isPresent() || e.getBoundingBox().inflate(reach).contains(to)) {
                setPos(to);
                onStrike.accept(this, e);
                end(to);
                return;
            }
        }
        setPos(to);
        if (trail != null) level.sendParticles(trail, to.x, to.y, to.z, 3, 0.1, 0.1, 0.1, 0.0);
        if (wall.getType() != HitResult.Type.MISS || --life <= 0) end(to);
    }

    private void end(Vec3 at) {
        if (landed) return;
        landed = true;
        onLand.accept(this, at);
        discard();
    }

    @Override
    public boolean isPickable() {
        return hitsLeft > 0 && !landed;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || hitsLeft <= 0 || landed) return false;
        if (--hitsLeft <= 0) end(position());
        return true;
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
}
