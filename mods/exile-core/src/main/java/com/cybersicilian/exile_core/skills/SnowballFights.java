package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

final class SnowballFights {
    private static final String DECOY = "exile_snow_decoy", PEACE = "exile_truce", SLIDE = "exile_snow_slide";
    private record Cap(BlockPos base, long tick) {}
    private static final Map<ServerPlayer, Cap> building = new WeakHashMap<>();
    private SnowballFights() {}

    static void init() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, SnowballFights::pumpkin);
        bus.addListener(SnowballFights::built);
        bus.addListener(SnowballFights::draw);
        bus.addListener(EventPriority.HIGHEST, SnowballFights::impact);
    }

    private static boolean ordinary(Snowball b) {
        return b.isAlive() && b.getItem().is(Items.SNOWBALL) && !b.getTags().contains(PEACE);
    }

    static void truce(ServerPlayer p, PlayerInteractEvent.RightClickItem e) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (p.getCooldowns().isOnCooldown(Items.SNOWBALL)) return;
        p.getCooldowns().addCooldown(Items.SNOWBALL, 10);
        ServerLevel level = p.serverLevel();
        var flying = level.getEntities(EntityType.SNOWBALL, SnowballFights::ordinary);
        for (var ball : flying) {
            ball.addTag(PEACE);
            ball.setDeltaMovement(0, -.15, 0);
            ball.hurtMarked = true;
        }
        if (!flying.isEmpty()) {
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("snowball_fights"), 6, "truce");
        }
    }

    // A placed cap and a newly built golem have to agree on the same column and tick.
    private static void pumpkin(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !(e.getItemStack().is(Items.CARVED_PUMPKIN) || e.getItemStack().is(Items.JACK_O_LANTERN))
                || !ExileSkills.has(p, SNOWMAN_DECOY)) return;
        var at = new BlockPlaceContext(p, e.getHand(), e.getItemStack(), e.getHitVec()).getClickedPos();
        if (p.level().getBlockState(at.below()).is(Blocks.SNOW_BLOCK)
                && p.level().getBlockState(at.below(2)).is(Blocks.SNOW_BLOCK))
            building.put(p, new Cap(at.below(2), p.level().getGameTime()));
    }

    private static void built(EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof SnowGolem g) || !(e.getLevel() instanceof ServerLevel level)
                || e.loadedFromDisk() || building.isEmpty()) return;
        for (var p : level.players()) {
            Cap cap = building.get(p);
            if (cap == null) continue;
            if (cap.tick != level.getGameTime()) { building.remove(p); continue; }
            if (!cap.base.equals(g.blockPosition())) continue;
            building.remove(p);
            g.getPersistentData().putBoolean(DECOY, true);
            ExileXp.awardFirst(p, Skill.named("snowball_fights"), 5, "snowman_decoy");
            return;
        }
    }

    private static void draw(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof SnowGolem g) || !(g.level() instanceof ServerLevel level)
                || !g.isAlive() || g.tickCount % 3 != 0 || !g.getPersistentData().getBoolean(DECOY)) return;
        Vec3 aim = g.getBoundingBox().getCenter();
        for (var b : level.getEntitiesOfClass(Snowball.class, g.getBoundingBox().inflate(10), SnowballFights::ordinary)) {
            if (b.getOwner() == g || !g.hasLineOfSight(b)) continue;
            Vec3 velocity = aim.subtract(b.position()).normalize().scale(b.getDeltaMovement().length());
            b.setDeltaMovement(velocity);
            b.hurtMarked = true;
        }
        if (g.tickCount % 30 != 0) return;
        for (var m : level.getEntitiesOfClass(Monster.class, g.getBoundingBox().inflate(12)))
            if (m.canAttack(g) && m.hasLineOfSight(g)) m.setTarget(g);
    }

    private static void impact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof Snowball ball) || !(ball.level() instanceof ServerLevel level)) return;
        if (ball.getTags().contains(PEACE) || ball.getTags().contains(SLIDE)) {
            event.setCanceled(true);
            Vec3 hit = event.getRayTraceResult().getLocation();
            if (ball.getTags().contains(SLIDE)) land(ball, level, hit);
            level.sendParticles(ParticleTypes.SNOWFLAKE, hit.x, hit.y, hit.z, 12, .3, .2, .3, .02);
            ball.discard();
            return;
        }
        IceMoves.impact(event, ball);
        if (!ordinary(ball) || !(event.getRayTraceResult() instanceof BlockHitResult hit)
                || !(ball.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, AVALANCHE)) return;
        BlockPos pos = hit.getBlockPos();
        if (!level.getBlockState(pos).is(BlockTags.SNOW)) return;
        if (level.getBlockState(pos).is(Blocks.SNOW)) pos = pos.below();
        boolean started = false;
        for (var dir : Direction.Plane.HORIZONTAL)
            started |= descend(level, pos, dir, 12);
        if (started) ExileXp.awardFirst(p, Skill.named("snowball_fights"), 5, "avalanche");
    }

    // Follow the downhill face in physical, colliding packets of snow. Never excavate a build.
    private static boolean descend(ServerLevel level, BlockPos top, Direction dir, int remaining) {
        var next = top.relative(dir);
        if (remaining <= 0 || !level.hasChunkAt(next) || !level.isEmptyBlock(next)) return false;
        var slide = new Snowball(level, next.getX() + .5, next.getY() + .7, next.getZ() + .5);
        slide.setItem(new ItemStack(Items.SNOW_BLOCK));
        slide.addTag(SLIDE);
        var data = slide.getPersistentData();
        data.putInt("dropFrom", top.getY());
        data.putInt("downhill", dir.get2DDataValue());
        data.putInt("steps", remaining - 1);
        slide.setDeltaMovement(0, -.22, 0);
        return level.addFreshEntity(slide);
    }

    private static void land(Snowball slide, ServerLevel level, Vec3 hit) {
        var data = slide.getPersistentData();
        int from = data.getInt("dropFrom");
        if (hit.y > from + .001 && !level.getBlockState(BlockPos.containing(hit)).is(Blocks.SNOW)) return;
        Direction dir = Direction.from2DDataValue(data.getInt("downhill"));
        for (var victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(hit, hit).inflate(1.25),
                v -> v.isAlive() && v.getY() < from)) {
            victim.push(dir.getStepX() * .45, -.15, dir.getStepZ() * .45);
            victim.hurtMarked = true;
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), 100));
        }
        BlockPos ground = BlockPos.containing(hit.x, hit.y - .001, hit.z);
        var state = level.getBlockState(ground);
        if (state.is(BlockTags.SNOW))
            descend(level, state.is(Blocks.SNOW) ? ground.below() : ground, dir, data.getInt("steps"));
    }
}
