package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Cog Toss's cog ({@code mossback_cog}; docs/bosses/05-mossback-engine.md § Attacks): a 1-block brass cogwheel
 * the Engine flicks off its plough. It hops along the floor toward its mark, bounces {@link #BOUNCES} times, then rolls
 * on until the arena's wall or a block stops it, and falls flat. Its hops are low enough to jump and its line is
 * fixed at the flick, so range is not safe but it reads. It hits each player once ({@link MossbackAttacks} weights)
 * and rolls on through. Its own model ({@link BossShot}; the cog's rig is the art follow-up).
 */
public class MossbackCog extends BossShot {
    /** Hops along the floor: its speed over the ground, its gravity, and the lift of each hop. */
    static final double SPEED = 0.7, GRAVITY = 0.06, HOP = 0.27;
    static final int BOUNCES = 2, LIFE = 120, SETTLE = 10;
    /** Its blow if the Engine is gone (unloaded): about the toss's share of an on-band player. */
    private static final float ORPHAN_DAMAGE = 3.5F;

    private int bounces, settle = -1;
    private Vec3 heading = Vec3.ZERO;
    private final Set<UUID> hit = new HashSet<>();

    public MossbackCog(EntityType<? extends MossbackCog> type, Level level) {
        super(type, level);
    }

    private MossbackCog(Level level, MossbackEngineEntity owner) {
        super(MossbackRegistry.MOSSBACK_COG.get(), owner, level);
    }

    /** Flicks a cog from {@code from} along {@code dir} (flattened): its first hop starts at once. */
    static MossbackCog flick(ServerLevel level, MossbackEngineEntity owner, Vec3 from, Vec3 dir) {
        MossbackCog cog = new MossbackCog(level, owner);
        Vec3 flat = new Vec3(dir.x, 0.0, dir.z);
        cog.heading = flat.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        cog.setPos(from.x, from.y, from.z);
        cog.setDeltaMovement(cog.heading.x * SPEED, HOP, cog.heading.z * SPEED);
        level.addFreshEntity(cog);
        return cog;
    }

    /** How many times it has bounced (GameTests). */
    int bounces() {
        return bounces;
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    public void tick() {
        if (settle >= 0) {
            setDeltaMovement(Vec3.ZERO);
            if (!level().isClientSide && --settle <= 0) discard();
            return;
        }
        super.tick();
        if (level() instanceof ServerLevel level) {
            // Drag would slow it; a cog keeps its pace along the floor.
            Vec3 v = getDeltaMovement();
            setDeltaMovement(heading.x * SPEED, v.y, heading.z * SPEED);
            if (tickCount % 3 == 0) {
                level.sendParticles(MossbackRig.fx(MossbackRig.P_SWARF), getX(), getY() + 0.2, getZ(), 1, 0.2, 0.05, 0.2, 0.02);
            }
            if (tickCount > LIFE || getOwner() instanceof MossbackEngineEntity engine
                    && !engine.nearCentre(position(), MossbackEngineEntity.WALL)) {
                stop(level);
            }
        }
    }

    /** Only players, each once; it passes the Engine and its parts. */
    @Override
    protected boolean canHitEntity(Entity target) {
        return target instanceof Player p && !p.isSpectator() && !p.isCreative() && !hit.contains(p.getUUID())
                && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!(level() instanceof ServerLevel level) || !(result.getEntity() instanceof Player p)) return;
        hit.add(p.getUUID());
        if (getOwner() instanceof MossbackEngineEntity engine) {
            engine.strike(p, "mossback_engine_cog", MossbackCogToss.COG, heading, 0.4);
        } else {
            p.hurt(BossDamage.shot(this, getOwner(), "mossback_engine_cog"), ORPHAN_DAMAGE);
        }
        level.sendParticles(MossbackRig.fx(MossbackRig.P_SPARK), p.getX(), p.getY() + 0.5, p.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
        MossbackRig.sound(level, p.position(), "cog_hit", 1.0F, 1.0F);
    }

    /** The floor: a bounce, then a roll. A wall, a pier or a placed block: it stops there. */
    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(level() instanceof ServerLevel level)) return;
        Vec3 at = result.getLocation();
        if (result.getDirection() != Direction.UP) {
            setPos(at.x - heading.x * 0.5, getY(), at.z - heading.z * 0.5);
            stop(level);
            return;
        }
        setPos(at.x, at.y + 0.01, at.z);
        if (bounces < BOUNCES) {
            bounces++;
            setDeltaMovement(heading.x * SPEED, HOP, heading.z * SPEED);
            level.sendParticles(MossbackRig.fx(MossbackRig.P_DUST), at.x, at.y + 0.1, at.z, 6, 0.3, 0.05, 0.3, 0.02);
            MossbackRig.sound(level, at, "cog_bounce", 1.2F, 0.9F + 0.1F * bounces);
        } else {
            setDeltaMovement(heading.x * SPEED, 0.0, heading.z * SPEED); // rolling
        }
    }

    /** It falls flat where it stopped and is gone a moment later. */
    private void stop(ServerLevel level) {
        if (settle >= 0) return;
        settle = SETTLE;
        setDeltaMovement(Vec3.ZERO);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_CHIPS), getX(), getY() + 0.3, getZ(), 10, 0.3, 0.2, 0.3, 0.08);
        MossbackRig.sound(level, position(), "cog_stop", 1.2F, 0.8F);
    }
}
