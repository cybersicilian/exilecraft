package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.food.FoodPoisoningEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The reagent wave's draughts that act on the drinker or a pen (#2190, {@code tools/alchemy_reagents.py}):
 * <ul>
 *   <li>phosphor (phosphorus): while it lasts, the drinker's footsteps glow, a trail anyone near can follow back.</li>
 *   <li>charcoal: turned food doesn't sicken the drinker ({@link FoodPoisoningEvent}; the purging draught cures what
 *       this prevents), and as activated charcoal it binds metals: what is eaten passes through, the body's load clears
 *       and metal poisoning lifts ({@code body/MetalLoad}, #981).</li>
 *   <li>slide (penguin feather): crouched on snow or ice, the drinker belly-slides the way they face.</li>
 *   <li>cool (mint and agave): the sun in hot lands doesn't sap the drinker ({@link #cool}, read by the character
 *       verbs' overheating).</li>
 *   <li>sink (sinking draught, Act 5): the drinker sinks through the ground beneath into the first open space below,
 *       up to {@link #SINK_DEPTH} blocks, never into a fluid; nothing breaks. A third road down to the Deep (#1170).</li>
 *   <li>crocus (milk tonic, autumn crocus): a splashed breeding pair's young carry one more mutation roll
 *       ({@link #EXTRA_MUTATIONS}, for the genome's mutations, #1012).</li>
 * </ul>
 */
public final class ReagentDraughts {
    static final String PHOSPHOR = "phosphor_draught", CHARCOAL = "charcoal_draught", SLIDE = "slide_draught",
            COOL = "cool_draught", SINK = "sink", CROCUS = "crocus";
    /** On a newborn: how many more mutation rolls its genome takes (crocus tonic on a parent). */
    public static final String EXTRA_MUTATIONS = "exile_core.extra_mutations";
    /** On a parent: the game tick its crocus tonic wears off. */
    static final String CROCUS_UNTIL = "exile_core.crocus_until";
    static final int TRAIL_MAX = 240, TRAIL_SHOW = 48, SINK_DEPTH = 48, SLIDE_EVERY = 4, SETTLE_TICKS = 100;
    static final double TRAIL_STEP = 2, SLIDE_SPEED = 0.6;
    static final long CROCUS_TICKS = 24000;

    /** Each phosphor drinker's glowing footsteps, oldest first. */
    private static final Map<UUID, Deque<BlockPos>> TRAILS = new ConcurrentHashMap<>();

    /** Whether activated charcoal binds what {@code p} eats (the charcoal draught): metals pass through (#981). */
    static boolean charcoal(ServerPlayer p) { return AlchemyEffects.level(p, CHARCOAL) > 0; }

    /** Whether the sun in hot lands spares {@code p} (the cool draught). */
    public static boolean cool(Player p) {
        return p instanceof ServerPlayer sp && AlchemyEffects.level(sp, COOL) > 0;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPoisoning(FoodPoisoningEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && charcoal(p)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        if (p.tickCount % SLIDE_EVERY == 0 && AlchemyEffects.level(p, SLIDE) > 0) slide(p);
        if (p.tickCount % 20 == 0) trail(p);
    }

    /** Crouched on snow or ice, a push the way the drinker faces. */
    private static void slide(ServerPlayer p) {
        if (!p.isCrouching() || !p.onGround()) return;
        BlockState at = p.level().getBlockState(p.blockPosition()), under = p.level().getBlockState(p.blockPosition().below());
        if (!at.is(BlockTags.SNOW) && !under.is(BlockTags.SNOW) && !under.is(BlockTags.ICE)) return;
        Vec3 look = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z);
        if (look.lengthSqr() < 1.0E-4) return;
        look = look.normalize();
        Vec3 v = p.getDeltaMovement();
        double speed = Math.max(SLIDE_SPEED, Math.hypot(v.x, v.z));
        p.setDeltaMovement(look.x * speed, v.y, look.z * speed);
        p.hurtMarked = true;   // the server's push reaches the client
    }

    /** Once a second: a phosphor drinker leaves a step every two blocks, and each step glows. */
    private static void trail(ServerPlayer p) {
        if (AlchemyEffects.level(p, PHOSPHOR) <= 0) {
            TRAILS.remove(p.getUUID());
            return;
        }
        Deque<BlockPos> steps = TRAILS.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        BlockPos at = p.blockPosition();
        if (steps.isEmpty() || steps.peekLast().distSqr(at) >= TRAIL_STEP * TRAIL_STEP) {
            steps.addLast(at);
            if (steps.size() > TRAIL_MAX) steps.removeFirst();
        }
        ServerLevel level = p.serverLevel();
        for (BlockPos s : steps) {
            if (s.distSqr(at) > TRAIL_SHOW * TRAIL_SHOW) continue;
            level.sendParticles(ParticleTypes.GLOW, s.getX() + 0.5, s.getY() + 0.1, s.getZ() + 0.5, 1, 0.15, 0.02, 0.15, 0);
        }
    }

    /** The instants here, drunk (or splashed on a player); null when the action isn't one of them. */
    static Boolean run(ServerPlayer p, String action, int grade) {
        switch (action) {
            case SINK -> {
                return sink(p);
            }
            case CROCUS -> {
                boolean any = false;
                for (Animal a : p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(4 + 2 * grade))) {
                    any |= creature(a, action);
                }
                return any;
            }
            default -> {
                return null;
            }
        }
    }

    /** A thrown instant here on a creature other than a player; false when it has nothing to do to it. */
    static boolean creature(LivingEntity target, String action) {
        if (!CROCUS.equals(action) || !(target instanceof Animal a) || a.isBaby()) return false;
        a.getPersistentData().putLong(CROCUS_UNTIL, a.level().getGameTime() + CROCUS_TICKS);
        return true;
    }

    @SubscribeEvent
    public void onBaby(BabyEntitySpawnEvent e) {
        if (e.getChild() == null || !(crocused(e.getParentA()) || crocused(e.getParentB()))) return;
        var tag = e.getChild().getPersistentData();
        tag.putInt(EXTRA_MUTATIONS, tag.getInt(EXTRA_MUTATIONS) + 1);
    }

    private static boolean crocused(Mob parent) {
        return parent != null && parent.getPersistentData().getLong(CROCUS_UNTIL) > parent.level().getGameTime();
    }

    /**
     * Down through the ground under the drinker to the first open space at least two blocks tall, no fluid on the way,
     * within {@link #SINK_DEPTH}; the drinker settles there under slow falling. Anchored drinkers don't move.
     */
    private static boolean sink(ServerPlayer p) {
        if (AlchemyEffects.level(p, DraughtVerbs.ANCHOR) > 0) {
            Cue.no(p, Why.TURNED);
            return true;
        }
        ServerLevel level = p.serverLevel();
        BlockPos feet = p.blockPosition();
        boolean through = false;
        for (int d = 1; d <= SINK_DEPTH; d++) {
            BlockPos at = feet.below(d);
            if (at.getY() <= level.getMinBuildHeight()) return false;
            BlockState s = level.getBlockState(at);
            if (!s.getFluidState().isEmpty()) return false;   // it stops above any fluid
            if (!s.getCollisionShape(level, at).isEmpty()) {
                through = true;
                continue;
            }
            if (!through) continue;
            BlockPos below = at.below();
            BlockState b = level.getBlockState(below);
            if (!b.getFluidState().isEmpty() || !b.getCollisionShape(level, below).isEmpty()) continue;
            Vec3 to = new Vec3(p.getX(), below.getY(), p.getZ());
            if (!level.noCollision(p, p.getBoundingBox().move(to.subtract(p.position())))) continue;
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 0.2, p.getZ(), 10, 0.3, 0.1, 0.3, 0.01);
            level.playSound(null, p.blockPosition(), SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
            p.stopRiding();
            p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
            p.resetFallDistance();
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SETTLE_TICKS));
            return true;
        }
        return false;
    }
}
