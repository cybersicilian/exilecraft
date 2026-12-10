package rearth.oritech.api.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToLongBiFunction;

/**
 * Laser-powered blocks of other mods that keep no energy store of their own (pack change 13, #1104): AE2's quantum
 * link chamber and spatial IO port, the Stellar Cannon. Another mod registers a sink for its block; when an Enderic
 * Laser fires at a block in {@code #oritech:laser_powered} that has no energy storage, the beam's FE goes to the sink,
 * which returns how much it took (0 when full). Only JDK and Minecraft types cross this line, so a mod with no compile
 * dependency on this fork can register by reflection (Exile Core's {@code compat/ae2/BeamCharge}). While a sink runs,
 * {@link #source()} names the emitter whose beam it is, so a sink can remember where its light comes from (Exile Core's
 * beam pulley hands that emitter's store to the factory engine, #2386).
 */
public final class BeamSinks {
    private static final Map<Block, ToLongBiFunction<BlockEntity, Long>> SINKS = new ConcurrentHashMap<>();
    private static final ThreadLocal<BlockPos> SOURCE = new ThreadLocal<>();
    
    private BeamSinks() {}
    
    public static void register(Block block, ToLongBiFunction<BlockEntity, Long> sink) {
        SINKS.put(block, sink);
    }
    
    public static boolean has(Block block) {
        return SINKS.containsKey(block);
    }
    
    /** FE the sink for {@code entity}'s block took of {@code fe}; 0 when there is no sink or no entity. */
    public static long deliver(BlockEntity entity, long fe) {
        if (entity == null) return 0;
        var sink = SINKS.get(entity.getBlockState().getBlock());
        return sink == null ? 0 : Math.max(0, sink.applyAsLong(entity, fe));
    }
    
    /** {@link #deliver(BlockEntity, long)} from the emitter at {@code from}, which {@link #source()} names meanwhile. */
    public static long deliver(BlockEntity entity, long fe, BlockPos from) {
        SOURCE.set(from);
        try {
            return deliver(entity, fe);
        } finally {
            SOURCE.remove();
        }
    }
    
    /** The emitter whose beam a sink is taking now, or null outside a delivery (or one that named none). */
    public static BlockPos source() {
        return SOURCE.get();
    }
}
