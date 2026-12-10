package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Foundry Keeper's tong clap (#2164, split out of {@link FoundryKeeperEntity}): both arms swing out wide and clap
 * shut across its front {@link FoundryKeeperEntity#CLAP_IMPACT} ticks later, through the arc marked on the floor
 * ({@link FoundryKeeperEntity#CLAP_INNER} to {@link FoundryKeeperEntity#CLAP_OUTER} out).
 */
final class KeeperClap {
    private KeeperClap() {
    }

    /**
     * The clap at {@code target}: the Keeper turns to them at the swing. Whoever reads the wind-up steps in against it,
     * behind it or back out of reach. False when it can't swing (staggered, planted, mid-blow, burning, armless) or the
     * director has no room for the tell.
     */
    static boolean swing(FoundryKeeperEntity keeper, LivingEntity target, boolean burning) {
        if (!(keeper.level() instanceof ServerLevel level) || keeper.heat().stands() || keeper.windingUp() || burning
                || !FoundryKeeperEntity.LIMBS.can(keeper.parts(), "tong_clap")
                || !keeper.director().admit(target.getUUID(), level.getGameTime(), FoundryKeeperEntity.CLAP_IMPACT)) {
            return false;
        }
        keeper.faceToward(target);
        GroundArc arc = new GroundArc(keeper.position(), keeper.yBodyRot, FoundryKeeperEntity.CLAP_INNER,
                FoundryKeeperEntity.CLAP_OUTER, FoundryKeeperEntity.CLAP_HALF_ANGLE, FoundryKeeperEntity.FX.get("mark"));
        keeper.cue(FoundryKeeperEntity.CLAP_CUE);
        keeper.windup(FoundryKeeperEntity.CLAP_IMPACT, arc, () -> lands(keeper, arc));
        return true;
    }

    /** The jaws clap shut: everyone in the marked arc is hit and thrown back. Quenched mid-swing, it fizzles. */
    private static void lands(FoundryKeeperEntity keeper, GroundArc arc) {
        if (!(keeper.level() instanceof ServerLevel level) || keeper.heat().stands()
                || !FoundryKeeperEntity.LIMBS.can(keeper.parts(), "tong_clap")) {
            return;
        }
        double outer = FoundryKeeperEntity.CLAP_OUTER;
        float damage = (float) keeper.getAttributeValue(Attributes.ATTACK_DAMAGE);
        AABB blow = new AABB(arc.centre(), arc.centre()).inflate(outer, 3.0, outer);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, blow, e -> e != keeper && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && arc.contains(e.position()))) {
            if (e.hurt(BossDamage.blow(keeper, "foundry_keeper_clap"), damage)) {
                Vec3 push = new Vec3(e.getX() - keeper.getX(), 0.0, e.getZ() - keeper.getZ()).normalize().scale(1.2);
                e.push(push.x, 0.4, push.z);
                e.hurtMarked = true;
                keeper.struck(e);
                BossImpact.hitStop(keeper, e, 3);
            }
        }
        Vec3 meet = arc.centre().add(Vec3.directionFromRotation(0.0F, arc.yaw())
                .scale((FoundryKeeperEntity.CLAP_INNER + outer) / 2.0));
        level.sendParticles(FoundryKeeperEntity.FX.get("spark"), meet.x, meet.y + 1.2, meet.z, 20, 0.4, 0.3, 0.4, 0.3);
        keeper.playSound(SoundEvents.ANVIL_LAND, 2.5F, 1.6F); // the jaws meet with a ringing clang
        BossImpact.shake(level, meet, 16.0, 0.35F, 8);
    }
}
