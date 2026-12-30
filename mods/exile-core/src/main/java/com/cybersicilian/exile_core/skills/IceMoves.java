package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.*;

import com.cybersicilian.exile.rules.ClosedTrail;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Server-side skating moves. Only track points for players actually on the ice. */
final class IceMoves {
    private IceMoves() {}
    private static final String SHARD = "exile_blade_shard";
    private record Run(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, int y, ClosedTrail trail) {}
    private static final Map<ServerPlayer, Run> runs = new WeakHashMap<>();

    private record Slide(ServerLevel level, BlockPos cell, net.minecraft.world.level.block.state.BlockState state,
                         Direction direction, int remaining, long due) {}
    private static final Map<ServerPlayer,Slide> slides = new WeakHashMap<>();

    static void tick(ServerPlayer p) {
        if (!slides.isEmpty()) {
            Slide slide = slides.get(p);
            if (slide != null && slide.due() <= slide.level().getGameTime()) {
                slides.remove(p);
                advance(p,slide);
            }
        }
        if (!p.isSpectator() && p.swinging && p.swingTime == 1 && ExileSkills.has(p, SLAPSHOT)) strikeItem(p);
        if (!p.onGround() || p.isPassenger() || p.isSpectator() || !p.isAlive()
                || !p.level().getBlockState(p.getOnPos()).is(BlockTags.ICE) || !ExileSkills.has(p, FIGURE_EIGHT)) {
            if (!runs.isEmpty()) runs.remove(p);
            return;
        }
        var level = p.serverLevel();
        int y = p.getOnPos().getY();
        Run run = runs.get(p);
        if (run == null || run.y != y || run.dimension != level.dimension()) {
            run = new Run(level.dimension(), y, new ClosedTrail(256, .4, .9, 2.5, 3));
            runs.put(p, run);
        }
        var loop = run.trail.visit(p.getX(), p.getZ());
        if (loop == null) return;
        AABB area = new AABB(p.position(), p.position()).inflate(0, 1, 0);
        for (var point : loop.boundary()) {
            var pos = new Vec3(point.x(), p.getY(), point.z());
            area = area.minmax(new AABB(pos, pos));
            level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y + .1, pos.z, 1, .03, .03, .03, 0);
        }
        for (var foe : level.getEntitiesOfClass(Mob.class, area, m -> m.isAlive() && !p.isAlliedTo(m)
                && (m instanceof Enemy || m.getTarget() == p) && loop.contains(m.getX(), m.getZ()))) {
            freeze(foe, p, 60, 9);
            foe.setDeltaMovement(Vec3.ZERO);
            foe.getNavigation().stop();
        }
        ExileXp.awardFirst(p, Skill.named("skating"), 7, "figure_eight");
    }

    private static void freeze(Mob target, ServerPlayer p, int duration, int strength) {
        target.setTicksFrozen(Math.max(target.getTicksFrozen(), duration * 2));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, strength), p);
    }

    /** Crouch-jump out of a glide. Use the server's measured horizontal displacement. */
    static void kick(ServerPlayer p) {
        if (!p.isShiftKeyDown() || !NicheActs.real(p) || p.isPassenger() || !ExileSkills.has(p, BLADE_KICK)
                || !p.level().getBlockState(p.getOnPos()).is(BlockTags.ICE)) return;
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
        if (dx * dx + dz * dz < .04 && p.getKnownMovement().horizontalDistanceSqr() < .04) return;
        for (int i = -1; i <= 1; i++) {
            Snowball shard = new Snowball(p.level(), p);
            shard.setItem(new ItemStack(Items.ICE));
            shard.addTag(SHARD);
            shard.setPos(p.getX(), p.getY() + .55, p.getZ());
            Vec3 dir = Vec3.directionFromRotation(-3, p.getYRot() + i * 12);
            shard.shoot(dir.x, dir.y, dir.z, 1.25f, 0);
            p.serverLevel().addFreshEntity(shard);
        }
        ExileXp.awardFirst(p, Skill.named("skating"), 5, "blade_kick");
    }

    static void impact(ProjectileImpactEvent event, Snowball ball) {
        if (!ball.getTags().contains(SHARD)) return;
        if (ball.getOwner() instanceof ServerPlayer p && event.getRayTraceResult() instanceof EntityHitResult hit
                && hit.getEntity() instanceof Mob mob && !p.isAlliedTo(mob)) {
            mob.hurt(p.damageSources().thrown(ball, p), 2);
            freeze(mob, p, 60, 1);
        }
        ball.level().broadcastEntityEvent(ball, (byte) 3);
        ball.discard();
        event.setCanceled(true);
    }

    private static void strikeItem(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        double reach = p.entityInteractionRange();
        Vec3 end = p.pick(reach, 1, false).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(p, eye, end, new AABB(eye, end).inflate(.4),
                e -> e instanceof ItemEntity && e.onGround() && e.level().getBlockState(e.getOnPos()).is(BlockTags.ICE),
                eye.distanceToSqr(end));
        if (hit == null) return;
        var item = hit.getEntity();
        item.setDeltaMovement(Vec3.directionFromRotation(0, p.getYRot()).scale(1.4));
        item.hurtMarked = true;
        ExileXp.awardFirst(p, Skill.named("skating"), 4, "slapshot");
    }

    /** Only movable solid blocks. Check both endpoints together, restoring both if denied. */
    static void strikeBlock(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !p.mayBuild()
                || !ExileSkills.has(p, SLAPSHOT)) return;
        var level = p.serverLevel();
        var start = e.getPos();
        var state = level.getBlockState(start);
        Direction dir = p.getDirection();
        if (!level.getBlockState(start.below()).is(BlockTags.ICE) || !level.mayInteract(p, start)
                || state.hasBlockEntity() || !state.getFluidState().isEmpty() || !state.isCollisionShapeFullBlock(level, start)
                || !PistonBaseBlock.isPushable(state, level, start, dir, false, dir)) return;
        if (slides.containsKey(p) || !advance(p,new Slide(level,start.immutable(),state,dir,12,level.getGameTime()))) return;
        e.setCanceled(true);
        ExileXp.awardFirst(p, Skill.named("skating"), 4, "slapshot");
    }

    private static boolean advance(ServerPlayer p,Slide slide) {
        var level = slide.level();
        var start = slide.cell();
        var dir = slide.direction();
        var state = slide.state();
        var end = start.relative(dir);
        if (level != p.level() || !p.isAlive() || p.isSpectator() || !ExileSkills.has(p,SLAPSHOT)
                || !PerkAction.allowed(p,start) || !PerkAction.allowed(p,end)
                || !level.getBlockState(start).equals(state) || !level.isEmptyBlock(end)
                || !level.getBlockState(start.below()).is(BlockTags.ICE) || !level.getBlockState(end.below()).is(BlockTags.ICE)
                || !state.canSurvive(level,end) || !level.isUnobstructed(state,end,net.minecraft.world.phys.shapes.CollisionContext.empty())
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,start,p)
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,end,p)
                || FieldMarks.get(level).sites.containsKey(start.asLong())
                || FieldMarks.get(level).sites.containsKey(end.asLong())) return false;
        var from = BlockSnapshot.create(level.dimension(), level, start);
        var to = BlockSnapshot.create(level.dimension(), level, end);
        if (!level.setBlock(start, Blocks.AIR.defaultBlockState(), 2)) return false;
        if (!level.setBlock(end, state, 2) || EventHooks.onMultiBlockPlace(p, List.of(from, to), dir)) {
            to.restore(2);
            from.restore(2);
            return false;
        }
        level.updateNeighborsAt(start, state.getBlock());
        level.updateNeighborsAt(end, state.getBlock());
        level.sendParticles(ParticleTypes.SNOWFLAKE,start.getX()+.5,start.getY()+.05,start.getZ()+.5,3,.15,0,.15,.02);
        if (slide.remaining()>1) slides.put(p,new Slide(level,end,state,dir,slide.remaining()-1,
                level.getGameTime()+(slide.remaining()<=4?2:1)));
        return true;
    }
}
