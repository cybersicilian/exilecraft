package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Technique;
import com.cybersicilian.exile_core.agility.Agility;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile_core.stamina.Stamina;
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
 *   <li><b>Jumping's Ledge Vault and Wall Kick</b> (#3334, Ian: verbs of their own, not Agility's): a jump that meets
 *       a ledge goes straight over its lip with no hang, and a jump that meets a wall kicks once more straight up it.
 *       Agility keeps ParCool's vault (over low walls at a sprint) and wall jump (away from the wall).</li>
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
            ROPE_CLIMB = "agility.rope_climb", CHIMNEY = "agility.chimney", SHIMMY = "agility.shimmy",
            MOUNTAINEER = "agility.mountaineer", AGILITY_WALL_KICK = "agility.wall_kick",
            AIR_TURN = "agility.air_turn", GHOST_STEP = "agility.ghost_step",
            DISTRACTION = "running_away.distraction", TRAIL_COLD = "getting_lost.trail_gone_cold";
    /** A drop this long or more onto a creature counts as landing on it. */
    static final float DROP = 1.5F;
    /** How far the perks reach for the creatures that chase you. */
    static final double CHASERS = 24;
    static final String BARGED = "exile_barged", KICK_AT = "exile_wall_kick_at", GHOST_AT = "exile_ghost_step_at",
            KICKED_UP = "exile_wall_kick_up";

    private record Gait(boolean sprinting, boolean wet, float yaw) {}

    private static final Map<UUID, Gait> GAIT = new ConcurrentHashMap<>();

    private MovePerks() {}

    private static final java.util.Map<Mob,Dust> DUSTED = new java.util.WeakHashMap<>();
    private record Dust(java.util.UUID player,long until) {}

    static void lose(Mob mob) {
        mob.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
        mob.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        mob.setTarget(null);
        mob.getNavigation().stop();
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) -> {
            if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m)) return;
            var dust = DUSTED.get(m);
            if (dust == null) return;
            if (p.level().getGameTime()>=dust.until()) DUSTED.remove(m);
            else if (dust.player().equals(p.getUUID())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, MovePerks::onFall);   // before Soft Target takes the fall
        ServerPerkTicks.add(MovePerks::onTick);
        NeoForge.EVENT_BUS.addListener(MovePerks::onToss);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> GAIT.remove(e.getEntity().getUUID()));
    }

    /** The creatures within reach that have this player as their mark. */
    static List<Mob> chasers(ServerPlayer p) {
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(CHASERS), m -> m.getTarget() == p);
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getDistance() < .5F || !NicheActs.real(p)) return;
        List<LivingEntity> under = p.level().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().expandTowards(0, -0.6, 0), le -> le != p && le.isAlive());
        if (under.isEmpty()) return;
        if (Stance.crouchedWithin(p, beat(p)) || ExileSkills.has(p, POUNCE)) {
            for (LivingEntity foe:under) {
                if (!(foe instanceof Mob mob) || !MishapPerks.foe(p,mob) || mob.getY()>p.getY()+.2) continue;
                Knockdown.topple(mob,50);
                p.serverLevel().sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY(1), foe.getZ(), 10, 0.3, 0.2, 0.3, 0.1);
                break;
            }
        }
        if (e.getDistance()>=DROP && (Stance.stoodWithin(p, beat(p)) || ExileSkills.has(p, BOUNCE))) {
            p.setDeltaMovement(p.getDeltaMovement().x, 0.7, p.getDeltaMovement().z);
            p.hurtMarked = true;
            p.level().playSound(null, p.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.7F, 1.3F);
            e.setCanceled(true);
        }
    }

    static boolean fit(ServerPlayer p) {
        return !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.getAbilities().flying
                && Agility.parkour(p) == AgilityRules.Verdict.ALLOWED;
    }

    /** Learn to keep purchase at a shallower angle. The same steep look works for everyone. */
    private static boolean eyesUp(ServerPlayer p) {
        return p.getLookAngle().y >= Technique.facing(ExileSkills.level(p, Skill.AGILITY), 45, 75);
    }

    private static boolean square(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        var face = p.getDirection();
        return look.x * face.getStepX() + look.z * face.getStepZ()
                >= Technique.facing(ExileSkills.level(p, Skill.AGILITY), 20, 44);
    }

    static int beat(ServerPlayer p) {
        return Technique.ticks(ExileSkills.level(p, Skill.AGILITY), 5, 10);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Gait was = GAIT.getOrDefault(p.getUUID(), new Gait(false, false, p.getYRot()));
        Gait now = new Gait(p.isSprinting(), p.isInWater(), p.getYRot());
        GAIT.put(p.getUUID(), now);
        if (now.sprinting() && !was.sprinting() && (p.getXRot() >= 60 || ExileSkills.has(p, DUST))) {
            Vec3 facing = p.getLookAngle().multiply(1, 0, 1);
            for (Mob m : chasers(p)) {
                if (m.position().subtract(p.position()).dot(facing)<0 && !m.getType().is(Tags.EntityTypes.BOSSES)) {
                    DUSTED.put(m,new Dust(p.getUUID(),p.level().getGameTime()+20));
                    lose(m);
                }
            }
            p.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 0.2, p.getZ(), 6, 0.4, 0.1, 0.4, 0.01);
        }
        if (now.wet() && !was.wet() && (Stance.crouchedWithin(p, beat(p)) || ExileSkills.has(p, TRAIL_COLD))
                && p.level().getBiome(p.blockPosition()).is(BiomeTags.IS_RIVER)) {
            chasers(p).stream().filter(m -> !m.getType().is(Tags.EntityTypes.BOSSES)).forEach(m -> m.setTarget(null));
        }
        if (p.onGround() || p.isInWater()) p.getPersistentData().remove(KICKED_UP);
        if (!fit(p)) {
            PerkAction.state(p).remove("caught");
            PerkAction.state(p).remove("wallImpact");
            return;
        }
        if (PerkAction.active(p, "wallImpact")) impact(p);
        if (PerkAction.active(p, "caught") && holdLedge(p)) return;
        if (now.sprinting() && (Stance.sprintStartedNow(p) || ExileSkills.has(p, BARGE))) barge(p);
        if (now.sprinting() && (Stance.stoodWithin(p, beat(p)) || ExileSkills.has(p, GHOST_STEP))) ghostStep(p);
        if (now.sprinting() && p.onGround() && ExileSkills.has(p, CORNER)) corner(p, was.yaw(), now.yaw());
        if ((p.horizontalCollision || p.getDeltaMovement().y >= .05) && (eyesUp(p) || ExileSkills.has(p, ROPE_CLIMB)) && tryRopeClimb(p)) return;
        if (!p.isInWater() && p.horizontalCollision && p.isCrouching() && (eyesUp(p) || ExileSkills.has(p, MOUNTAINEER)) && tryMountaineer(p)) return;
        if (!p.onGround() && !p.isInWater()) {
            if (ExileSkills.has(p, AIR_TURN)) corner(p, was.yaw(), now.yaw());
            if (!p.horizontalCollision && !p.isCrouching()) return;
            if ((eyesUp(p) || ExileSkills.has(p, CHIMNEY)) && tryChimney(p)) return;
            if ((square(p) || ExileSkills.has(p, SHIMMY)) && tryShimmy(p)) return;
            if ((p.isSprinting() && square(p) || ExileSkills.has(p, LEDGE_VAULT)) && tryLedgeVault(p)) return;
            if ((Stance.stoodWithin(p, beat(p)) || ExileSkills.has(p, LEDGE_CATCH)) && tryLedgeCatch(p)) return;
            if (eyesUp(p) || ExileSkills.has(p, WALL_KICK)) tryWallKickUp(p);
        }
    }

    /** Rope Climb: pressing into chains or ropes climbs them smoothly. */
    static boolean tryRopeClimb(ServerPlayer p) {
        net.minecraft.core.BlockPos at = p.blockPosition();
        if (!isRopeOrChain(p.level().getBlockState(at)) && !isRopeOrChain(p.level().getBlockState(at.above()))) return false;
        if (!p.horizontalCollision && p.getDeltaMovement().y < 0.05) return false;
        p.setDeltaMovement(p.getDeltaMovement().x, 0.24, p.getDeltaMovement().z);
        p.resetFallDistance();
        p.hurtMarked = true;
        return true;
    }

    static boolean isRopeOrChain(net.minecraft.world.level.block.state.BlockState s) {
        if (s.is(net.minecraft.world.level.block.Blocks.CHAIN)) return true;
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("rope");
    }

    /** Chimney: pressing between two opposing solid walls (N+S or E+W) climbs upward cleanly. */
    static boolean tryChimney(ServerPlayer p) {
        if (!p.horizontalCollision) return false;
        net.minecraft.core.BlockPos at = p.blockPosition();
        boolean ns = p.level().getBlockState(at.north()).blocksMotion() && p.level().getBlockState(at.south()).blocksMotion();
        boolean ew = p.level().getBlockState(at.east()).blocksMotion() && p.level().getBlockState(at.west()).blocksMotion();
        if (!ns && !ew) return false;
        p.setDeltaMovement(p.getDeltaMovement().x * 0.6, 0.24, p.getDeltaMovement().z * 0.6);
        p.resetFallDistance();
        p.hurtMarked = true;
        return true;
    }

    /** Shimmy: crouching while hanging beside a solid ledge edge suspends fall for lateral traversal. */
    static boolean tryShimmy(ServerPlayer p) {
        if (!p.isCrouching()) return false;
        net.minecraft.core.BlockPos at = p.blockPosition();
        net.minecraft.core.BlockPos edge = at.relative(p.getDirection()).above();
        if (!p.level().getBlockState(edge).blocksMotion() || p.level().getBlockState(edge.above()).blocksMotion()) return false;
        Vec3 vel = p.getDeltaMovement();
        p.setDeltaMovement(vel.x, Math.max(vel.y, 0.02), vel.z);
        p.resetFallDistance();
        p.hurtMarked = true;
        return true;
    }

    /** Mountaineer: moving into natural stone while sneaking climbs natural cliff faces. */
    static boolean tryMountaineer(ServerPlayer p) {
        if (!p.horizontalCollision || !p.isCrouching()) return false;
        var contact = p.getBoundingBox().inflate(.025, -.02, .025);
        boolean rock = false;
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(
                net.minecraft.core.BlockPos.containing(contact.minX, contact.minY, contact.minZ),
                net.minecraft.core.BlockPos.containing(contact.maxX, contact.maxY, contact.maxZ))) {
            if (!p.level().isLoaded(pos)) continue;
            var state = p.level().getBlockState(pos);
            if (!(state.is(Tags.Blocks.STONES) || state.is(Tags.Blocks.ORES)
                    || state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                    || state.is(net.minecraft.tags.BlockTags.BASE_STONE_NETHER)
                    || state.is(net.minecraft.tags.BlockTags.TERRACOTTA)
                    || state.is(net.minecraft.world.level.block.Blocks.RED_SANDSTONE)
                    || state.is(net.minecraft.world.level.block.Blocks.END_STONE)
                    || state.is(net.minecraft.world.level.block.Blocks.DRIPSTONE_BLOCK)
                    || state.is(net.minecraft.world.level.block.Blocks.CALCITE)
                    || state.is(net.minecraft.world.level.block.Blocks.OBSIDIAN)
                    || state.is(net.minecraft.world.level.block.Blocks.BASALT)
                    || state.is(net.minecraft.world.level.block.Blocks.SMOOTH_BASALT)
                    || state.is(net.minecraft.world.level.block.Blocks.SANDSTONE))) continue;
            var shape = state.getCollisionShape(p.level(), pos);
            if (!shape.isEmpty() && net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(
                    shape.move(pos.getX(), pos.getY(), pos.getZ()), net.minecraft.world.phys.shapes.Shapes.create(contact),
                    net.minecraft.world.phys.shapes.BooleanOp.AND)) {
                rock = true;
                break;
            }
        }
        if (!rock) return false;
        p.setDeltaMovement(p.getDeltaMovement().x * 0.5, 0.22, p.getDeltaMovement().z * 0.5);
        p.resetFallDistance();
        p.hurtMarked = true;
        return true;
    }

    /** Agility Wall Kick: kicking off a wall toward a nearby foe lunges and staggers it. */
    static boolean tryAgilityWallKick(ServerPlayer p) {
        if (!tryWallKick(p)) return false;
        PerkAction.start(p, "wallImpact", 10);
        impact(p);
        return true;
    }

    private static void impact(ServerPlayer p) {
        if (p.onGround() || p.isInWater()) {
            PerkAction.state(p).remove("wallImpact");
            return;
        }
        for (var foe : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(.12),
                le -> le instanceof Enemy && le.isAlive() && p.hasLineOfSight(le))) {
            Vec3 away = foe.position().subtract(p.position()).normalize();
            CombatBalance.stagger(foe, 40, 2, 0);
            foe.knockback(.9, -away.x, -away.z);
            PerkAction.state(p).remove("wallImpact");
            break;
        }
    }

    /** Ghost Step: dashing into an enemy passes right through them on a brief spectral burst. */
    private static void ghostStep(ServerPlayer p) {
        long now = p.level().getGameTime();
        if (now - p.getPersistentData().getLong(GHOST_AT) < 60) return;
        Vec3 forward = p.getLookAngle().multiply(1, 0, 1).normalize();
        var box = p.getBoundingBox();
        boolean crossed = false;
        // Sweep the body in small increments. Only enemies can be crossed, never closed blocks.
        for (int i = 1; i <= 16; i++) {
            var offset = forward.scale(.2 * i);
            var next = box.move(offset);
            if (!p.level().getWorldBorder().isWithinBounds(next)
                    || p.level().getBlockCollisions(p, next).iterator().hasNext()) return;
            if (!p.level().getEntitiesOfClass(LivingEntity.class, next, m -> m instanceof Enemy && m.isAlive()).isEmpty()) {
                crossed = true;
                continue;
            }
            if (!crossed) {
                if (i >= 4) return;
                continue;
            }
            if (!FeatKit.step(p, p.position().add(offset))) return;
            break;
        }
        if (!crossed || box.equals(p.getBoundingBox())) return;
        p.getPersistentData().putLong(GHOST_AT, now);
        p.serverLevel().sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.8, p.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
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

    /**
     * Jumping's Ledge Vault (#3334): a jump that meets a ledge one block up, with room on top, carries straight over
     * its lip in one motion, with no hang and no climb (Agility's ledge climb hangs first; its Vault hops low walls
     * at a sprint).
     */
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

    private static boolean holdLedge(ServerPlayer p) {
        var b = FeatKit.pin(p, "caughtEdge");
        var face = p.getDirection();
        var next = p.blockPosition().relative(face);
        boolean shimmy = b != null && (square(p) || ExileSkills.has(p, SHIMMY));
        if (shimmy && !b.equals(next) && b.getY() == next.getY() && b.distManhattan(next) == 1
                && next.subtract(b).get(face.getAxis()) == 0 && !p.level().getBlockState(next.above()).blocksMotion()) {
            b = next;
            FeatKit.pin(p, "caughtEdge", next);
        }
        if (b == null || p.isShiftKeyDown() || p.onGround() || !p.horizontalCollision
                || !b.equals(next)
                || !p.level().getBlockState(b).blocksMotion()) {
            PerkAction.state(p).remove("caught");
            return false;
        }
        p.resetFallDistance();
        Vec3 v = p.getDeltaMovement();
        Vec3 lateral = face.getAxis() == net.minecraft.core.Direction.Axis.X ? new Vec3(0,0,v.z) : new Vec3(v.x,0,0);
        PerkAction.push(p, shimmy ? lateral : Vec3.ZERO);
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
        if (p.isShiftKeyDown() || !p.horizontalCollision) return false;
        FeatKit.pin(p, "caughtEdge", ledge);
        PerkAction.start(p, "caught", 60);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.hurtMarked = true;
        p.level().playSound(null, p.blockPosition(), SoundEvents.LADDER_STEP, SoundSource.PLAYERS, 0.7F, 0.9F);
        return true;
    }

    /**
     * Jumping's Wall Kick (#3334): at the top of a jump against a wall you face, one kick carries you a second jump's
     * height straight up it. Once an airtime; crouching declines it (a crouch against a wall is Agility's kick away).
     * It gains height and nothing else: turning away from the wall in the air is Agility's Kick Off.
     */
    static boolean tryWallKickUp(ServerPlayer p) {
        Vec3 vel = p.getDeltaMovement();
        if (!p.horizontalCollision || p.isCrouching() || vel.y > 0.08 || vel.y < -0.3
                || p.getPersistentData().getBoolean(KICKED_UP)) return false;
        net.minecraft.core.Direction facing = p.getDirection();
        net.minecraft.core.BlockPos wall = p.blockPosition().relative(facing);
        if (!p.level().getBlockState(wall).blocksMotion() || !p.level().getBlockState(wall.above()).blocksMotion()) return false;
        if (p.level().getBlockState(p.blockPosition().above(2)).blocksMotion()) return false;   // no room over your head
        p.getPersistentData().putBoolean(KICKED_UP, true);
        p.setDeltaMovement(vel.x * 0.2, 0.55, vel.z * 0.2);
        p.resetFallDistance();
        p.hurtMarked = true;
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 4, 0.15, 0.1, 0.15, 0.02);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.5F, 1.5F);
        return true;
    }

    /** The kick away: while airborne against a tall wall, crouch-kick cleanly away and upward (10-tick cooldown). */
    static boolean tryWallKick(ServerPlayer p) {
        if (!p.horizontalCollision || !p.isCrouching()) return false;
        long now = p.level().getGameTime();
        if (p.getPersistentData().contains(KICK_AT) && now - p.getPersistentData().getLong(KICK_AT) < 10) return false;
        net.minecraft.core.Direction facing = p.getDirection();
        net.minecraft.core.BlockPos wall = p.blockPosition().relative(facing);
        if (!p.level().getBlockState(wall).blocksMotion() || !p.level().getBlockState(wall.above()).blocksMotion()) return false;
        if (!ExileSkills.has(p, AGILITY_WALL_KICK) && !Stamina.trySpend(p, 6)) return false;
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
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !(p.isShiftKeyDown() || ExileSkills.has(p, DISTRACTION))) return;
        ItemEntity bait = e.getEntity();
        for (Mob m : chasers(p)) {
            if (m.getType().is(Tags.EntityTypes.BOSSES)) continue;
            m.setTarget(null);
            m.getNavigation().moveTo(bait, 1.0);
        }
    }
}
