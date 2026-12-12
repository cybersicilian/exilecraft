package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks of moving about (#2421):
 * <ul>
 *   <li><b>Jumping's Pounce</b>: drop onto a creature from above and it's knocked down (slowed to a crawl, weakened).</li>
 *   <li><b>Jumping's Bounce</b>: land on a creature and you spring back up off it.</li>
 *   <li><b>Sprinting's Barge</b>: sprint into a foe and it's shoved aside (each foe once a second).</li>
 *   <li><b>Sprinting's Kick Up Dust</b>: starting a sprint, the foes behind you lose you for a moment.</li>
 *   <li><b>Running Away's Distraction</b>: toss anything and the creatures chasing you stop to sniff at it.</li>
 *   <li><b>Getting Lost's Trail Gone Cold</b>: wading into a river, whatever hunts you loses your trail.</li>
 * </ul>
 */
public final class MovePerks {
    public static final String POUNCE = "jumping.pounce", BOUNCE = "jumping.bounce",
            LEDGE_VAULT = "jumping.ledge_vault", WALL_KICK = "jumping.wall_kick",
            BARGE = "sprinting.barge", DUST = "sprinting.kick_up_dust", CORNER = "sprinting.corner",
            LEDGE_CATCH = "agility.ledge_catch", WINDRUNNER = "agility.windrunner",
            DISTRACTION = "running_away.distraction", TRAIL_COLD = "getting_lost.trail_gone_cold";
    /** A drop this long or more onto a creature counts as landing on it. */
    static final float DROP = 1.5F;
    /** How far the perks reach for the creatures that chase you. */
    static final double CHASERS = 24;
    static final String BARGED = "exile_barged", KICK_AT = "exile_wall_kick_at";

    private record Gait(boolean sprinting, boolean wet, float yaw) {}

    private static final Map<UUID, Gait> GAIT = new ConcurrentHashMap<>();

    private MovePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, MovePerks::onFall);   // before Soft Target takes the fall
        NeoForge.EVENT_BUS.addListener(MovePerks::onTick);
        NeoForge.EVENT_BUS.addListener(MovePerks::onToss);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> GAIT.remove(e.getEntity().getUUID()));
    }

    /** The creatures within reach that have this player as their mark. */
    static List<Mob> chasers(ServerPlayer p) {
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(CHASERS), m -> m.getTarget() == p);
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getDistance() < DROP || !NicheActs.real(p)) return;
        List<LivingEntity> under = p.level().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().expandTowards(0, -0.6, 0), le -> le != p && le.isAlive());
        if (under.isEmpty()) return;
        LivingEntity foe = under.get(0);
        if (ExileSkills.has(p, POUNCE) && !foe.getType().is(Tags.EntityTypes.BOSSES)) {
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 4));
            foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 1));
            p.serverLevel().sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY(1), foe.getZ(), 10, 0.3, 0.2, 0.3, 0.1);
        }
        if (ExileSkills.has(p, BOUNCE)) {
            p.setDeltaMovement(p.getDeltaMovement().x, 0.7, p.getDeltaMovement().z);
            p.hurtMarked = true;
            p.level().playSound(null, p.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.7F, 1.3F);
            e.setCanceled(true);
        }
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Gait was = GAIT.getOrDefault(p.getUUID(), new Gait(false, false, p.getYRot()));
        Gait now = new Gait(p.isSprinting(), p.isInWater(), p.getYRot());
        GAIT.put(p.getUUID(), now);
        if (now.sprinting() && !was.sprinting() && ExileSkills.has(p, DUST)) {
            Vec3 facing = p.getLookAngle().multiply(1, 0, 1);
            for (Mob m : chasers(p)) {
                if (m.position().subtract(p.position()).dot(facing) < 0 && !m.getType().is(Tags.EntityTypes.BOSSES)) m.setTarget(null);
            }
            p.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 0.2, p.getZ(), 6, 0.4, 0.1, 0.4, 0.01);
        }
        if (now.wet() && !was.wet() && p.level().getBiome(p.blockPosition()).is(BiomeTags.IS_RIVER) && ExileSkills.has(p, TRAIL_COLD)) {
            chasers(p).stream().filter(m -> !m.getType().is(Tags.EntityTypes.BOSSES)).forEach(m -> m.setTarget(null));
        }
        if (now.sprinting() && ExileSkills.has(p, BARGE)) barge(p);
        if (now.sprinting() && p.onGround() && ExileSkills.has(p, CORNER)) corner(p, was.yaw(), now.yaw());
        if (!p.onGround() && !p.isInWater()) {
            if (ExileSkills.has(p, LEDGE_VAULT) && tryLedgeVault(p)) return;
            if (ExileSkills.has(p, LEDGE_CATCH) && tryLedgeCatch(p)) return;
            if (ExileSkills.has(p, WALL_KICK)) tryWallKick(p);
        }
    }

    /** Corner: sharp turns while sprinting redirect horizontal momentum along the new heading without losing speed. */
    static boolean corner(ServerPlayer p, float prevYaw, float curYaw) {
        float diff = Math.abs(net.minecraft.util.Mth.wrapDegrees(curYaw - prevYaw));
        if (diff < 25F) return false;
        Vec3 vel = p.getDeltaMovement();
        double speed = Math.hypot(vel.x, vel.z);
        if (speed < 0.12) return false;
        Vec3 dir = p.getLookAngle().multiply(1, 0, 1);
        if (dir.lengthSqr() < 1e-4) return false;
        Vec3 norm = dir.normalize();
        p.setDeltaMovement(norm.x * speed, vel.y, norm.z * speed);
        p.hurtMarked = true;
        return true;
    }

    /** Ledge Vault: jump into a 1-block ledge with open headroom and pull cleanly onto it. */
    static boolean tryLedgeVault(ServerPlayer p) {
        Vec3 vel = p.getDeltaMovement();
        if (!p.horizontalCollision || vel.y < -0.15) return false;
        net.minecraft.core.Direction facing = p.getDirection();
        net.minecraft.core.BlockPos ledge = p.blockPosition().relative(facing);
        if (!p.level().getBlockState(ledge).blocksMotion()) return false;
        if (p.level().getBlockState(ledge.above()).blocksMotion() || p.level().getBlockState(ledge.above(2)).blocksMotion()) return false;
        p.setDeltaMovement(facing.getStepX() * 0.28, 0.48, facing.getStepZ() * 0.28);
        p.resetFallDistance();
        p.hurtMarked = true;
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 0.6F, 1.2F);
        return true;
    }

    /** Ledge Catch: falling past an open ledge grabs it and arrests the fall. */
    static boolean tryLedgeCatch(ServerPlayer p) {
        Vec3 vel = p.getDeltaMovement();
        if (vel.y >= -0.25 || p.fallDistance < 2.0F) return false;
        net.minecraft.core.Direction facing = p.getDirection();
        net.minecraft.core.BlockPos ledge = p.blockPosition().relative(facing);
        if (!p.level().getBlockState(ledge).blocksMotion()) return false;
        if (p.level().getBlockState(ledge.above()).blocksMotion() || p.level().getBlockState(ledge.above(2)).blocksMotion()) return false;
        p.setDeltaMovement(facing.getStepX() * 0.15, 0.36, facing.getStepZ() * 0.15);
        p.resetFallDistance();
        p.hurtMarked = true;
        p.level().playSound(null, p.blockPosition(), SoundEvents.LADDER_STEP, SoundSource.PLAYERS, 0.7F, 0.9F);
        return true;
    }

    /** Wall Kick: while airborne against a tall wall, crouch-kick cleanly away and upward (10-tick cooldown). */
    static boolean tryWallKick(ServerPlayer p) {
        if (!p.horizontalCollision || !p.isCrouching()) return false;
        long now = p.level().getGameTime();
        if (now - p.getPersistentData().getLong(KICK_AT) < 10) return false;
        net.minecraft.core.Direction facing = p.getDirection();
        net.minecraft.core.BlockPos wall = p.blockPosition().relative(facing);
        if (!p.level().getBlockState(wall).blocksMotion() || !p.level().getBlockState(wall.above()).blocksMotion()) return false;
        p.getPersistentData().putLong(KICK_AT, now);
        p.setDeltaMovement(-facing.getStepX() * 0.42, 0.52, -facing.getStepZ() * 0.42);
        p.resetFallDistance();
        p.hurtMarked = true;
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.3, p.getZ(), 4, 0.15, 0.15, 0.15, 0.02);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.5F, 1.3F);
        return true;
    }

    private static void barge(ServerPlayer p) {
        long tick = p.level().getGameTime();
        for (LivingEntity le : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.4),
                le -> le != p && le instanceof Enemy && le.isAlive() && !le.getType().is(Tags.EntityTypes.BOSSES))) {
            if (tick - le.getPersistentData().getLong(BARGED) < 20) continue;
            le.getPersistentData().putLong(BARGED, tick);
            Vec3 side = p.getLookAngle().multiply(1, 0, 1).normalize();
            le.knockback(0.8, -side.x, -side.z);
            le.hurtMarked = true;
            p.level().playSound(null, le.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.7F, 0.9F);
        }
    }

    private static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, DISTRACTION)) return;
        ItemEntity bait = e.getEntity();
        for (Mob m : chasers(p)) {
            if (m.getType().is(Tags.EntityTypes.BOSSES)) continue;
            m.setTarget(null);
            m.getNavigation().moveTo(bait, 1.0);
        }
    }
}
