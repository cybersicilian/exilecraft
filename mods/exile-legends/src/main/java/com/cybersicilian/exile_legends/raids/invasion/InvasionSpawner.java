package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_legends.raids.Eruption;
import com.cybersicilian.exile_legends.raids.Eruptions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** Puts invaders in the world and moves them: musters a wave on one side, marches it on the centre, breaches. */
public final class InvasionSpawner {
    /** A wave musters this far from the town's centre. */
    static final int MUSTER = 48;
    /** Persistent-data key naming the invasion run an invader belongs to. */
    static final String TAG = "exile_legends_invasion";
    private static final Random RNG = new Random();
    /** Harbour booms (#1295): a line across the water stops landers coming ashore behind it. */
    static final TagKey<Block> HARBOUR_BOOMS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "harbour_booms"));

    private InvasionSpawner() {
    }

    /**
     * A ticking surface spot {@link #MUSTER} out at {@code angle}, else the nearest of seven others round the town. From
     * the water, the nearest side with open water out there comes first (#1240), else the land as usual.
     */
    static Optional<BlockPos> muster(ServerLevel level, BlockPos center, double angle, boolean fromWater) {
        double from = fromWater ? waterSide(level, center, angle).orElse(angle) : angle;
        for (int i = 0; i < 8; i++) {
            BlockPos p = ring(center, turn(from, i));
            if (level.isPositionEntityTicking(p)) return Optional.of(surface(level, p));
        }
        return Optional.empty();
    }

    /** The nearest of the eight sides to {@code angle} with open water {@link #MUSTER} out, among loaded ground. */
    static OptionalDouble waterSide(ServerLevel level, BlockPos center, double angle) {
        for (int i = 0; i < 8; i++) {
            if (wet(level, ring(center, turn(angle, i)))) return OptionalDouble.of(turn(angle, i));
        }
        return OptionalDouble.empty();
    }

    /**
     * Landing points all along the town's shore (#1172, the Wreckers' landers): on each of
     * {@link InvasionPlan#LANDING_BEARINGS} bearings with open water {@link #MUSTER} out, the first dry ground walking
     * in ({@link InvasionPlan#shore}), where it is ticking. Each lander takes one at random, so a wave comes ashore
     * along the whole waterfront, where the Drowned Muster's waves rise at one spot on the water.
     */
    public static List<BlockPos> landings(ServerLevel level, BlockPos center) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < InvasionPlan.LANDING_BEARINGS; i++) {
            double a = i * Math.PI * 2 / InvasionPlan.LANDING_BEARINGS;
            int r = InvasionPlan.shore(d -> wet(level, ring(center, a, d)), d -> boomed(level, ring(center, a, d)), MUSTER,
                    InvasionPlan.SHORE_INNER);
            BlockPos p = r < 0 ? null : ring(center, a, r);
            if (p != null && level.isPositionEntityTicking(p)) out.add(surface(level, p));
        }
        return out;
    }

    /**
     * A harbour boom at the top of this column (#1295): a block of {@code #exile_legends:harbour_booms} (a chain or
     * Dusty Decorations' buoys) in or on the water. A line of them across the water closes the landings behind it.
     */
    static boolean boomed(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockPos top = surface(level, p).below();
        return level.getBlockState(top).is(HARBOUR_BOOMS) || level.getBlockState(top.below()).is(HARBOUR_BOOMS);
    }

    /**
     * The Wreckers' herald (#1295): from the herald till they come, a light burns at night over every landing point,
     * seen from the town (long-distance particles to each watcher), so the town knows which shore they come to and
     * sees a boom close its stretch. A visible Lighthouse also shines toward those same points.
     */
    static void shoreLights(ServerLevel level, BlockPos center, List<ServerPlayer> watchers) {
        if (watchers.isEmpty()) return;
        List<BlockPos> points = landings(level, center);
        if (net.neoforged.fml.ModList.get().isLoaded("exile_wilderness")) {
            LighthouseSignal.find(level, center).ifPresent(lamp -> LighthouseSignal.shine(level, lamp, points, watchers));
        }
        for (BlockPos p : points) {
            for (ServerPlayer w : watchers) {
                level.sendParticles(w, ParticleTypes.END_ROD, true, p.getX() + 0.5, p.getY() + 3, p.getZ() + 0.5, 8, 0.1, 2, 0.1, 0.01);
                level.sendParticles(w, ParticleTypes.FLAME, true, p.getX() + 0.5, p.getY() + 5.5, p.getZ() + 0.5, 4, 0.15, 0.1, 0.15, 0.005);
            }
        }
    }

    /** Open water at the top of this column; unloaded ground counts as dry. */
    private static boolean wet(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && level.getFluidState(surface(level, p).below()).is(FluidTags.WATER);
    }

    /** The {@code i}th side tried from {@code angle}: itself, then an eighth either way, a quarter, and so on. */
    private static double turn(double angle, int i) {
        return angle + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 4;
    }

    private static BlockPos ring(BlockPos center, double a) {
        return ring(center, a, MUSTER);
    }

    private static BlockPos ring(BlockPos center, double a, int r) {
        return new BlockPos(center.getX() + (int) (Math.cos(a) * r), center.getY(), center.getZ() + (int) (Math.sin(a) * r));
    }

    static BlockPos surface(ServerLevel level, BlockPos p) {
        return new BlockPos(p.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    /** One invader of {@code group} near {@code at}, tagged with the run; null if the entity id isn't a mob. */
    static Mob spawn(ServerLevel level, BlockPos at, InvasionDefinition.Group group, java.util.UUID run) {
        ResourceLocation id = ResourceLocation.tryParse(group.entity());
        Optional<EntityType<?>> type = id == null ? Optional.empty() : EntityType.byString(id.toString());
        if (type.isEmpty() || !(type.get().create(level) instanceof Mob m)) return null;
        BlockPos p = surface(level, at.offset(RNG.nextInt(9) - 4, 0, RNG.nextInt(9) - 4));
        m.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, RNG.nextFloat() * 360F, 0F);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.EVENT, null);
        for (EquipmentSlot slot : EquipmentSlot.values()) m.setDropChance(slot, 0F);
        enlist(m, run);
        level.addFreshEntityWithPassengers(m);
        return m;
    }

    /**
     * Makes an invader the mob variant its invasion names (the Eclipse's Starborn, #2287): Exile Core's rule by name,
     * its traits rolled, a band up and a glow if the rule says. Invaders spawn as events, which the variant rules
     * never touch on their own. No variant, or one the data doesn't hold: left as it is.
     */
    static void variant(ServerLevel level, Mob m, String variant) {
        if (variant.isEmpty()) return;
        com.cybersicilian.exile_core.variant.VariantRules.INSTANCE.named(variant)
                .ifPresent(r -> com.cybersicilian.exile_core.variant.MobTraits.apply(m, r, level));
    }

    /** Makes a mob an invader of {@code run}: kept, tagged, after townsfolk too. */
    private static void enlist(Mob m, java.util.UUID run) {
        m.setPersistenceRequired();
        m.getPersistentData().putUUID(TAG, run);
        // The Cinder Host's brutes keep their nature out of the Nether (#1166): a zombified one would leave the fight.
        if (m instanceof AbstractPiglin piglin) piglin.setImmuneToZombification(true);
        targetTownsfolk(m);
    }

    /**
     * Queues one erupter of {@code group} in wave {@code wave} to burst up near {@code goal} inside the town
     * ({@link Eruptions}); when it comes up it joins the run with its points, unless the run has ended by then.
     */
    static void erupt(ServerLevel level, InvasionData.Active a, InvasionDefinition.Group group, int wave, BlockPos goal,
                      BlockPos center, BlockPos muster, Eruption e) {
        java.util.UUID run = a.runId;
        Eruptions.schedule(level, run, group.entity(), goal, center, muster, e, () -> {
            InvasionData d = InvasionData.get(level.getServer());
            return d.active != null && d.active.runId.equals(run);
        }, m -> {
            InvasionData d = InvasionData.get(level.getServer());
            enlist(m, run);
            d.active.alive.put(m.getUUID(), new InvasionData.Member(group.points(), wave, false, m.blockPosition().asLong()));
            if (d.active.wavesSent - 1 == wave) d.active.lastWavePoints += group.points();
            d.active.sentPoints += group.points();
            d.setDirty();
        });
    }

    /** Invaders go for townspeople too, not only players and golems: a town's people are what's defended. */
    static void targetTownsfolk(Mob m) {
        m.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(m, TownspersonEntity.class, true));
    }

    /** With nobody to fight, walk on the target till within {@code stop} blocks (the centre's square; a machine's foot). */
    static void march(Mob m, BlockPos center, double stop) {
        if (RaiderRoles.marching(m)) return; // its role's goals march it (#1906)
        if (m.getTarget() != null || !m.getNavigation().isDone()) return;
        if (m.distanceToSqr(Vec3.atBottomCenterOf(center)) <= stop * stop) return;
        m.getNavigation().moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 1.0);
    }

    /**
     * A breacher that has stopped short of the centre breaks the soft block in front of it, at the feet or the head
     * (doors, planks, glass; never stone). Obeys mob griefing.
     */
    static void breach(ServerLevel level, Mob m, BlockPos center) {
        if (RaiderRoles.marching(m)) return; // a breacher with its role breaks in its own goal (#1906)
        if (m.getTarget() != null || !m.getNavigation().isDone()) return;
        if (m.distanceToSqr(Vec3.atBottomCenterOf(center)) <= 8 * 8) return;
        if (!EventHooks.canEntityGrief(level, m)) return;
        Direction toward = Direction.getNearest(center.getX() - m.getX(), 0, center.getZ() - m.getZ());
        BlockPos front = m.blockPosition().relative(toward);
        for (BlockPos p : new BlockPos[]{front, front.above()}) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            if (!InvasionPlan.breakable(s.getDestroySpeed(level, p), s.getBlock().getExplosionResistance())) continue;
            level.playSound(null, p, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1F, 0.9F);
            level.destroyBlock(p, true, m);
            return;
        }
    }
}
