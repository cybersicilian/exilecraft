package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Lying low and pinning down (#2421):
 * <ul>
 *   <li><b>Sneaking's Cling</b>: sneaking with a wall at your side, a creature that hasn't marked you yet walks past.</li>
 *   <li><b>Shivering's Snow Angel</b>: lie still in snow for ten seconds and whatever hunts you loses you.</li>
 *   <li><b>Throwing's Impale</b>: a thrown weapon that lands pins the foe in place for two seconds.</li>
 *   <li><b>Storm Chasing's Rain Dance</b>: crouch-jump in the rain under the sky and the rain holds a minute longer
 *       (once a minute).</li>
 * </ul>
 */
public final class LieLowPerks {
    public static final String CLING = "sneaking.cling", SNOW_ANGEL = "shivering.snow_angel", IMPALE = "throwing.impale",
            RAIN_DANCE = "storm_chasing.rain_dance";
    static final int ANGEL_STILL = 200, PIN = 40, RAIN_MORE = 1200;

    private LieLowPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LieLowPerks::onTarget);
        ServerPerkTicks.add(LieLowPerks::onTick);
        NeoForge.EVENT_BUS.addListener(LieLowPerks::onHit);
        NeoForge.EVENT_BUS.addListener(LieLowPerks::onJump);
    }

    /** Cling: a fresh mark on a sneaking player against a wall doesn't take. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m) || m.getTarget() == p
                || m.getLastHurtByMob() == p || !(m instanceof net.minecraft.world.entity.monster.PatrollingMonster patrol)
                || !((com.cybersicilian.exile_core.mixin.PatrolAccess)patrol).exile$isPatrolling() || !clinging(p)) return;
        e.setCanceled(true);
    }

    public static boolean clinging(ServerPlayer p) {
        return p.isShiftKeyDown() && NicheActs.real(p) && ExileSkills.has(p,CLING) && againstWall(p);
    }

    private static boolean againstWall(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = at.relative(d);
            if (level.hasChunkAt(side) && level.getBlockState(side).isCollisionShapeFullBlock(level, side)
                    && level.getBlockState(side.above()).isCollisionShapeFullBlock(level, side.above())) return true;
        }
        return false;
    }

    /** Snow Angel. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !NicheActs.real(p)
                || StillnessPerks.stillTicks(p) < ANGEL_STILL || !inSnow(p) || !ExileSkills.has(p, SNOW_ANGEL)) return;
        for (Mob m : MovePerks.chasers(p)) {
            if (!m.getType().is(Tags.EntityTypes.BOSSES)) m.setTarget(null);
        }
    }

    private static boolean inSnow(ServerPlayer p) {
        var level = p.level();
        BlockPos at = p.blockPosition();
        return level.getBlockState(at).is(Blocks.SNOW) || level.getBlockState(at).is(Blocks.POWDER_SNOW)
                || level.getBlockState(at.below()).is(BlockTags.SNOW);
    }

    /** Impale: a thrown weapon's hit. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getDirectEntity() instanceof Projectile shot) || !(shot.getOwner() instanceof ServerPlayer p)
                || CombatEvents.shotSkill(shot, p) != com.cybersicilian.exile.rules.Skill.THROWING
                || !ExileSkills.has(p, IMPALE)) return;
        LivingEntity foe = e.getEntity();
        if (foe.getType().is(Tags.EntityTypes.BOSSES)) return;
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PIN, 9), p);
        foe.setDeltaMovement(0, Math.min(0, foe.getDeltaMovement().y), 0);
        foe.hurtMarked = true;
    }

    /** Rain Dance: a crouch-jump in the rain. */
    private static void onJump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !Sky.rainingNear(p.level(), p.blockPosition())
                || !p.level().canSeeSky(p.blockPosition()) || !NicheActs.real(p) || !ExileSkills.has(p, RAIN_DANCE)
                || !NicheActs.rationed(p, "rain_dance", RAIN_MORE)) return;
        Sky.summonRain(p.serverLevel(), p.blockPosition(), RAIN_MORE);
    }
}
