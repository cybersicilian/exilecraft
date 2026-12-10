package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.HitLocator;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A gobbet of the Ooze Regent's gel (its own projectile, #2065; model {@code gel_glob}), thrown by Spit and Spray
 * (docs/bosses/02-ooze-regent.md § Attacks). It is lobbed in an arc that comes down on its mark after
 * {@code 20}-{@code 30} ticks, and <b>its shadow follows it</b> on the floor the whole way, so a player sees where it
 * will land and steps aside. Where it splats it hurts whoever stands in its 3 x 3 (or whoever it strikes on the way)
 * and leaves a 3 x 3 puddle of film ({@link GelFilm}). Globs thrown together share one {@link #volley}: <b>no player
 * is hit by more than one glob of a volley</b> (Spray's rule). It passes through the Regent, its parts and its corks.
 */
public class GelGlobProjectile extends BossShot {
    /** Half the 3 x 3 it hurts and films where it lands. */
    static final double SPLAT = 1.5;
    /** Its shadow on the floor. */
    static final double SHADOW = 1.5;
    private static final int LIFE = 100;

    private float weight;
    private Set<UUID> volley = new HashSet<>();

    public GelGlobProjectile(EntityType<? extends GelGlobProjectile> type, Level level) {
        super(type, level);
    }

    private GelGlobProjectile(Level level, OozeRegentEntity regent) {
        super(OozeRegistry.GEL_GLOB.get(), regent, level);
    }

    /**
     * Throws a glob from {@code from} to come down on {@code at} after {@code ticks}, its arc worked out exactly for
     * a throwable's drag ({@link #DRAG} a tick) and gravity, so it lands where its shadow says. It hurts by
     * {@code weight} of the Regent's attack damage, once per player in {@code volley}.
     */
    static GelGlobProjectile lob(ServerLevel level, OozeRegentEntity regent, Vec3 from, Vec3 at, int ticks, float weight,
            Set<UUID> volley) {
        GelGlobProjectile glob = new GelGlobProjectile(level, regent);
        glob.weight = weight;
        glob.volley = volley;
        glob.setPos(from.x, from.y, from.z);
        glob.setDeltaMovement(launch(at.subtract(from), ticks, glob.getDefaultGravity()));
        level.addFreshEntity(glob);
        return glob;
    }

    /** Air drag a tick on a throwable out of water. */
    static final double DRAG = 0.99;

    /**
     * The launch speed that carries a throwable along {@code to} in {@code n} ticks: each tick it moves by its speed,
     * then its speed is scaled by {@link #DRAG} and loses {@code g} downward. Summed over n ticks, the way across is
     * {@code v0 * S} with {@code S = (1 - DRAG^n) / (1 - DRAG)}, and the way down loses {@code g / (1 - DRAG) * (n - S)}.
     */
    static Vec3 launch(Vec3 to, int n, double g) {
        double s = (1.0 - Math.pow(DRAG, n)) / (1.0 - DRAG);
        double drop = g / (1.0 - DRAG) * (n - s);
        return new Vec3(to.x / s, (to.y + drop) / s, to.z / s);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (tickCount % 2 == 0) level().addParticle(OozeRig.fx(OozeRig.P_DRIP), getX(), getY(), getZ(), 0.0, -0.05, 0.0);
            return;
        }
        if (level() instanceof ServerLevel server && tickCount % 2 == 0) {
            Vec3 floor = floorUnder(server, position());
            if (floor != null) new GroundMark(floor, SHADOW, OozeRig.SHADOW).draw(server, 0.5);
        }
        if (tickCount > LIFE) discard();
    }

    /** Passes the Regent (its parts too) and its corks. */
    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && (owner == null || !target.is(owner)) && !(target instanceof GelCorkEntity)
                && !(target instanceof GelGlobProjectile);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (hit.getEntity() instanceof Player p) hurt(p);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 at = hit.getLocation();
        if (hit instanceof BlockHitResult block) at = at.add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(0.1));
        Vec3 floor = floorUnder(server, at);
        Vec3 splat = floor != null ? floor : at;
        for (Player p : server.getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(splat, splat)
                .inflate(SPLAT, 2.0, SPLAT), p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            hurt(p);
        }
        if (getOwner() instanceof OozeRegentEntity regent && floor != null) regent.film().puddle(server, floor, 3);
        server.sendParticles(OozeRig.fx(OozeRig.P_GLOB), splat.x, splat.y + 0.3, splat.z, 10, 0.5, 0.2, 0.5, 0.15);
        OozeRig.sound(server, splat, "splat", 1.4F, 0.9F);
        discard();
    }

    /**
     * Its share of the Regent's blow on {@code p}, once a volley, and never on a player inside the Regent. A glob
     * lands on the legs (#2655): with Exile Core's body in play the blow is split between the two legs, so a Spit
     * slows rather than kills; without it, it is a plain thrown hit.
     */
    private void hurt(Player p) {
        if (!(getOwner() instanceof OozeRegentEntity regent) || regent.inside().holds(p)) return;
        if (!volley.add(p.getUUID())) return;
        float blow = regent.blow(weight);
        if (p instanceof ServerPlayer sp && ExileBody.present()) {
            ExileBody.hurt(sp, BodyPart.LEFT_LEG, blow / 2, HitLocator.Kind.DIRECTIONAL);
            ExileBody.hurt(sp, BodyPart.RIGHT_LEG, blow / 2, HitLocator.Kind.DIRECTIONAL);
            sp.setLastHurtByMob(regent);
            return;
        }
        p.hurt(BossDamage.shot(this, regent, "ooze_regent_glob"), blow);
    }

    /** The floor under {@code at}, up to 12 blocks down, or null over a drop. */
    private @Nullable Vec3 floorUnder(ServerLevel level, Vec3 at) {
        BlockHitResult down = level.clip(new ClipContext(at, at.subtract(0.0, 12.0, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, this));
        return down.getType() == HitResult.Type.BLOCK ? down.getLocation() : null;
    }
}
