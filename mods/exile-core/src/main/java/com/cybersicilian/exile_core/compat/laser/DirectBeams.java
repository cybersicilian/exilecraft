package com.cybersicilian.exile_core.compat.laser;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.power.beam.BeamWork;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FrameOptics;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToLongBiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Direct delivery for the upstream Enderic Laser. Only an arm with both billing hooks
 * installed may dispatch a shot. Fork installations register with their own API.
 * A rejected shot has no charge and cannot fall through to mining the destination.
 */
public final class DirectBeams {
    /** Implemented by the version-gated mixin on the actual arm. */
    public interface Emitter {
        BlockPos getCurrentTarget();
        int energyRequiredToFire();
        Vec3 exile$beamOrigin();
        int exile$beamRange();
        boolean canPassThrough(BlockState state, BlockPos pos);
    }
    /** Only the provider that passes its actual resolved path implements this interface. */
    public interface ReflectedEmitter extends Emitter {}

    private static final String ARM = "rearth.oritech.block.entity.interaction.LaserArmBlockEntity";
    private static final TagKey<Block> POWERED = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("oritech", "laser_powered"));
    private static final Map<Block, ToLongBiFunction<BlockEntity, Long>> SINKS = new ConcurrentHashMap<>();
    private static final ThreadLocal<BlockPos> SOURCE = new ThreadLocal<>();

    private DirectBeams() {}

    private static final class Supply {
        static final @Nullable MethodHandle AVAILABLE = amount();
        static final boolean PATHS = AVAILABLE != null
                && ReflectedEmitter.class.isAssignableFrom(AVAILABLE.type().parameterType(0));

        /** Read the arm's actual store, including its upgrades. The arm alone performs the debit. */
        private static @Nullable MethodHandle amount() {
            try {
                var arm = Class.forName(ARM, false, DirectBeams.class.getClassLoader());
                if (!Emitter.class.isAssignableFrom(arm)) return null;
                var store = arm.getMethod("getEnergyStorage", Direction.class);
                var amount = store.getReturnType().getMethod("getAmount");
                var lookup = MethodHandles.publicLookup();
                var read = lookup.unreflect(amount).asType(MethodType.methodType(long.class, store.getReturnType()));
                return MethodHandles.filterReturnValue(lookup.unreflect(store), read)
                        .asType(MethodType.methodType(long.class, arm, Direction.class));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                ExileCore.LOGGER.warn("Direct beam supply unavailable", e);
                return null;
            }
        }
    }

    public static boolean stockProcessing() {
        return Supply.AVAILABLE != null && !Supply.PATHS;
    }

    public static boolean register(Block block, ToLongBiFunction<BlockEntity, Long> sink) {
        if (Supply.AVAILABLE == null || Supply.PATHS) return false;
        SINKS.put(block, sink);
        return true;
    }

    /** A new lens must never disable a working controller on an unsupported installation. */
    public static boolean lensesAvailable() {
        return Supply.AVAILABLE != null && (Supply.PATHS || SINKS.containsKey(FormRegistry.MASTER.get()));
    }

    public static boolean intercepts(Block block, @Nullable BlockEntity target) {
        return SINKS.containsKey(block) || FrameOptics.protects(target);
    }

    public static boolean powered(BlockState state) { return state.is(POWERED); }

    public static @Nullable BlockPos source() { return SOURCE.get(); }

    /** Return the price accepted by the arm for one pulse, or zero to leave both stores unchanged. */
    public static int deliver(ServerLevel level, BlockEntity emitter,
                              BlockPos at, BlockState state, @Nullable BlockEntity target) {
        var sink = SINKS.get(state.getBlock());
        boolean fitted = FrameOptics.mounted(target);
        // Bare protected frames are inert. Only the originating stock arm can spend here.
        if (!stockProcessing() || (fitted ? !SINKS.containsKey(FormRegistry.MASTER.get())
                : sink != null ? !powered(state) : FrameOptics.protects(target))) return 0;
        if (!valid(level, emitter, at, state, target) || !(emitter instanceof Emitter arm)
                || arm instanceof ReflectedEmitter || !at.equals(arm.getCurrentTarget())) return 0;
        int pulse = arm.energyRequiredToFire();
        int price = LaserPower.pulseCost(pulse);
        if (price == 0 || !funded(emitter, price) || !clear(level, arm, at)) return 0;
        // The fork calls its worker before its destination. Preserve that priority on the stock arm.
        // Spending on an unfinished item takes the complete pulse and never also charges the sink.
        var from = arm.exile$beamOrigin();
        SOURCE.set(emitter.getBlockPos().immutable());
        try {
            if (BeamWork.work(level, List.of(from, at.getCenter()), pulse) > 0) return price;
        } finally {
            SOURCE.remove();
        }
        if (target == null || (!fitted && sink == null)) return 0;
        return credit(emitter, target, from, pulse, fitted ? null : sink) ? price : 0;
    }

    /** Called only on the fork's normal block path after BeamWork declined the pulse.
     * Use its actual price and last segment. A native success performs the only debit. */
    public static boolean reflected(ServerLevel level, BlockEntity emitter, BlockPos at, BlockState state,
                                    BlockEntity target, @Nullable List<Vec3> path, long price) {
        if (!Supply.PATHS || !(emitter instanceof ReflectedEmitter arm) || !FrameOptics.mounted(target)
                || !valid(level, emitter, at, state, target) || price <= 0 || !funded(emitter, price)
                || path == null || path.size() < 2 || !path.getLast().equals(at.getCenter())
                || !path.getFirst().equals(arm.exile$beamOrigin())) return false;
        var first = arm.getCurrentTarget();
        if (first == null || !path.get(1).equals(first.getCenter()) || !clear(level, arm, first)) return false;
        int pulse = arm.energyRequiredToFire();
        return pulse > 0 && credit(emitter, target, path.get(path.size()-2), pulse, null);
    }

    private static boolean valid(ServerLevel level, BlockEntity emitter, BlockPos at, BlockState state,
                                 @Nullable BlockEntity target) {
        return SOURCE.get() == null && level.getServer().isSameThread()
                && emitter.getLevel() == level && !emitter.isRemoved()
                && (target == null || target.getLevel() == level && !target.isRemoved()
                    && emitter != target && at.equals(target.getBlockPos()))
                && level.hasChunkAt(at) && level.hasChunkAt(emitter.getBlockPos())
                && level.getBlockEntity(at) == target && level.getBlockState(at) == state
                && level.getBlockEntity(emitter.getBlockPos()) == emitter;
    }

    private static boolean credit(BlockEntity emitter, BlockEntity target, Vec3 from, int pulse,
                                  @Nullable ToLongBiFunction<BlockEntity, Long> sink) {
        SOURCE.set(emitter.getBlockPos().immutable());
        try {
            // A partial fill spends the full pulse. The excess is lost at the receiving surface.
            return sink == null ? FrameOptics.receive(target, from, pulse) > 0
                                : sink.applyAsLong(target, (long) pulse) > 0;
        } finally {
            SOURCE.remove();
        }
    }

    private static boolean funded(BlockEntity emitter, long cost) {
        var available = Supply.AVAILABLE;
        if (available == null) return false;
        try {
            return (long) available.invoke(emitter, (Direction) null) >= cost;
        } catch (RuntimeException | LinkageError e) {
            return false;
        } catch (Error error) {
            throw error;
        } catch (Throwable failure) {
            return false;
        }
    }

    /** The arm selects its target. Recheck the straight path on every paid tick, including a cached target. */
    private static boolean clear(ServerLevel level, Emitter arm, BlockPos target) {
        var head = arm.exile$beamOrigin();
        int range = arm.exile$beamRange();
        if (head == null || range <= 0) return false;
        double distance = head.distanceToSqr(target.getCenter());
        if (!Double.isFinite(distance) || distance > (double) range * range) return false;
        BlockPos first = BlockPos.containing(head);
        if (first.equals(target) || !level.hasChunkAt(first)) return false;
        return BlockGetter.traverseBlocks(head, target.getCenter(), level, (world, pos) -> {
            if (pos.equals(target)) return Boolean.TRUE;
            if (!world.hasChunkAt(pos)) return Boolean.FALSE;
            if (pos.equals(first)) return null;
            return arm.canPassThrough(world.getBlockState(pos), pos) ? null : Boolean.FALSE;
        }, world -> Boolean.FALSE);
    }
}
