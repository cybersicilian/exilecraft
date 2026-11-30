package com.cybersicilian.exile_core.compat.ae2;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import java.util.function.ToLongBiFunction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * A beam charge (laser power, #1104): FE an Enderic Laser put into a block that keeps no energy store of its own, held
 * on its block entity until the block's work draws it. Names no other mod's classes, so any laser-powered block (AE2's
 * quantum link and spatial IO port here, the Stellar Cannon next) can use it. The beam reaches it through Oritech's
 * {@code rearth.oritech.api.laser.BeamSinks}, called by reflection because Core has no compile dependency on the fork.
 */
public final class BeamCharge {
    private static final String SINKS = "rearth.oritech.api.laser.BeamSinks";

    /** The charge in FE; 0 until a beam lands. */
    public static final Supplier<AttachmentType<Long>> CHARGE = CompatAttachments.TYPES.register("beam_charge",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());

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
        if (!ModList.get().isLoaded("oritech")) return false;
        ToLongBiFunction<BlockEntity, Long> sink = (be, fe) -> fill(be, fe, capacity);
        try {
            Class.forName(SINKS).getMethod("register", Block.class, ToLongBiFunction.class).invoke(null, block, sink);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.warn("Beam charge: no Oritech laser sink for {} ({})", block, e.toString());
            return false;
        }
    }

    private static void set(BlockEntity be, long charge) {
        be.setData(CHARGE, charge);
        be.setChanged();
    }
}
