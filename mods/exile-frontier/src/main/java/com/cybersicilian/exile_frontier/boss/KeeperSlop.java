package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Foundry Keeper's Crucible Slop, its answer to whoever hugs it (docs/bosses/06 § Attacks): the Tong Clap spares
 * anyone inside its arc, so a player pressed against its body is safe from it, but not from this. It rocks back and
 * jerks the crucible forward, and the iron slops over the rim onto the floor round its own feet, everyone within
 * {@link #RADIUS} burned. The quick blow of its set: a {@link #IMPACT}-tick tell marked round its feet, a short
 * recovery, so it strings into a clap ({@code KeeperCombos}). A cold crucible (brittle) has nothing to slop.
 */
final class KeeperSlop {
    static final String CLIP = "slop";
    /** Ticks from the cue to the iron leaving the rim: the slop clip's 0.8 s. */
    static final int IMPACT = 16;
    /** Everyone this near its feet, seen from above, is burned. */
    static final double RADIUS = 2.3;
    private static final float DAMAGE = 7.0F;
    private static final float BURN = 2.0F;

    private final FoundryKeeperEntity keeper;

    KeeperSlop(FoundryKeeperEntity keeper) {
        this.keeper = keeper;
    }

    /** Whether it can slop now: the crucible is hot enough to pour. */
    boolean can() {
        return keeper.heat().canPour();
    }

    /**
     * Turns to {@code target} and slops, unless it is busy, staggered, cold, or the director has no room for the tell.
     */
    boolean start(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (keeper.windingUp() || keeper.heat().stands() || !can()
                || !keeper.director().admit(target.getUUID(), now, IMPACT)) {
            return false;
        }
        keeper.faceToward(target);
        Vec3 at = keeper.position();
        keeper.cue(FoundryKeeperEntity.SLOP_CUE);
        keeper.windup(IMPACT, new GroundMark(at, RADIUS, FoundryKeeperEntity.FX.get("mark")), () -> land(level, at));
        return true;
    }

    private void land(ServerLevel level, Vec3 at) {
        if (keeper.heat().stands() || !can()) return; // quenched mid-tell: the iron sets in the pot
        int points = 18;
        for (int i = 0; i < points; i++) {
            double a = i * Mth.TWO_PI / points;
            double r = RADIUS * (0.5 + 0.5 * level.random.nextDouble());
            level.sendParticles(FoundryKeeperEntity.FX.get("spatter"), at.x + Math.cos(a) * r, at.y + 0.2,
                    at.z + Math.sin(a) * r, 2, 0.1, 0.05, 0.1, 0.06);
        }
        keeper.playSound(SoundEvents.LAVA_POP, 2.5F, 0.7F);
        BossImpact.shake(level, at, 12.0, 0.25F, 6);
        AABB blow = new AABB(at, at).inflate(RADIUS, 2.0, RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, blow, e -> e != keeper && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= RADIUS * RADIUS)) {
            if (e.hurt(BossDamage.blow(keeper, "foundry_keeper_slop"), DAMAGE)) {
                e.igniteForSeconds(BURN);
                keeper.struck(e);
            }
        }
    }
}
