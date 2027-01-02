package com.cybersicilian.exile_core.compat.ae2;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.compat.laser.DirectBeams;
import com.mojang.serialization.Codec;
import java.lang.reflect.Method;
import java.util.function.Supplier;
import java.util.function.ToLongBiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.jetbrains.annotations.Nullable;

/**
 * A beam charge (laser power, #1104): FE an Enderic Laser put into a block that keeps no energy store of its own, held
 * on its block entity until the block's work draws it. Names no other mod's classes, so any laser-powered block (AE2's
 * quantum link and spatial IO port here, the Stellar Cannon next) can use it. The beam reaches it through Oritech's
 * {@code rearth.oritech.api.laser.BeamSinks}. The pinned upstream arm uses {@link DirectBeams} when this
 * optional API is absent. Both paths accept the same callback and keep payment on the emitter.
 */
public final class BeamCharge {
    private static final String SINKS = "rearth.oritech.api.laser.BeamSinks";

    /** The charge in FE; 0 until a beam lands. */
    public static final Supplier<AttachmentType<Long>> CHARGE = CompatAttachments.TYPES.register("beam_charge",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());

    /** The fork's {@code BeamSinks.source()}, looked up on first use; null when Oritech is absent or has none. */
    private static @Nullable Method source;
    private static boolean sourceLooked;

    private BeamCharge() {}

    /** Call during mod construction: loading this class adds {@link #CHARGE} to {@code CompatAttachments.TYPES}. */
    public static void register() {}

    public static long get(BlockEntity be) {
        return be.hasData(CHARGE) ? be.getData(CHARGE) : 0L;
    }

    /** Whether the charge holds at least {@code fe}. */
    public static boolean covers(BlockEntity be, long fe) {
        return get(be) >= fe;
    }

    /** Takes up to {@code fe} from the charge; returns what it took. */
    public static long drain(BlockEntity be, long fe) {
        long charge = get(be);
        long took = Math.max(0, Math.min(charge, fe));
        if (took > 0) set(be, charge - took);
        return took;
    }

    /** Fills the charge from a beam, up to {@code capacity}; returns what it took (0 when full). */
    public static long fill(BlockEntity be, long fe, long capacity) {
        long charge = get(be);
        long took = LaserPower.accept(charge, fe, capacity);
        if (took > 0) set(be, charge + took);
        return took;
    }

    /** Has the Enderic Laser fill {@code block}'s charge up to {@code capacity}. False when Oritech is absent. */
    public static boolean registerSink(Block block, long capacity) {
        return registerSink(block, (be, fe) -> fill(be, fe, capacity));
    }

    /**
     * Hands the Enderic Laser's beam on {@code block} to {@code sink}, which says per block entity how much FE it took
     * (0: none, the beam is held but nothing stored). For a block that serves many machines and must choose by the one
     * it is, as the formed master does by definition ({@code compat/FormedBeams}, #2609). The fork's
     * {@code BeamSinks} keeps one sink a block. False when Oritech is absent.
     */
    public static boolean registerSink(Block block, ToLongBiFunction<BlockEntity, Long> sink) {
        if (!ModList.get().isLoaded("oritech")) return false;
        try {
            Class.forName(SINKS).getMethod("register", Block.class, ToLongBiFunction.class).invoke(null, block, sink);
            return true;
        } catch (ClassNotFoundException noFork) {
            if (DirectBeams.register(block, sink)) return true;
            ExileCore.LOGGER.warn("Beam charge unavailable for {} on the installed Oritech arm", block);
            return false;
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.warn("Beam charge: no Oritech laser sink for {} ({})", block, e.toString());
            return false;
        }
    }

    private static synchronized boolean sources() {
        if (!sourceLooked) {
            sourceLooked = true;
            if (ModList.get().isLoaded("oritech")) {
                try {
                    source = Class.forName(SINKS).getMethod("source");
                } catch (ClassNotFoundException upstream) {
                    // Outside a direct hit there is no current source.
                    return false;
                } catch (ReflectiveOperationException | LinkageError e) {
                    ExileCore.LOGGER.warn("Beam charge: no beam source in Oritech's laser sinks ({})", e.toString());
                }
            }
        }
        return source != null;
    }

    /** A directional receiver needs the named-emitter hook as well as the registered sink. */
    public static boolean hasSource() { return DirectBeams.stockProcessing() || sources(); }

    /**
     * The emitter whose beam a sink is taking now (the fork's {@code BeamSinks.source()}, #2386), or null: called
     * outside a sink, or Oritech absent. Server thread only.
     */
    public static @Nullable BlockPos source() {
        var direct = DirectBeams.source();
        if (direct != null) return direct;
        if (DirectBeams.stockProcessing() || !sources()) return null;
        try {
            return source.invoke(null) instanceof BlockPos at ? at.immutable() : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static void set(BlockEntity be, long charge) {
        be.setData(CHARGE, charge);
        be.setChanged();
    }
}
