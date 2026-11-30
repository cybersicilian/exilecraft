package rearth.oritech.api.laser;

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
 * dependency on this fork can register by reflection (Exile Core's {@code compat/ae2/BeamCharge}).
 */
public final class BeamSinks {
    private static final Map<Block, ToLongBiFunction<BlockEntity, Long>> SINKS = new ConcurrentHashMap<>();
    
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
}
