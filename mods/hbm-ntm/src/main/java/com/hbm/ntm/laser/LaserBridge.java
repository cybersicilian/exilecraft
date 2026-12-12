package com.hbm.ntm.laser;

import com.mojang.logging.LogUtils;
import java.util.function.ToLongBiFunction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Registers HBM's laser-powered blocks ({@link Silex}, {@link Icf}) onto Oritech's {@code BeamSinks} by reflection
 * (#2530, plan § 2 rows 4 and 12). {@code BeamSinks.register(Block, ToLongBiFunction)} crosses only JDK and Minecraft
 * types, so the port keeps zero compile dependency on Oritech and fails open when Oritech is absent.
 */
public final class LaserBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SINKS = "rearth.oritech.api.laser.BeamSinks";

    private LaserBridge() {}

    /** Hands Enderic Laser beams landing on {@code block} to {@code sink}; returns false when Oritech is absent. */
    public static boolean register(Block block, ToLongBiFunction<BlockEntity, Long> sink) {
        if (!ModList.get().isLoaded("oritech")) return false;
        try {
            Class.forName(SINKS).getMethod("register", Block.class, ToLongBiFunction.class).invoke(null, block, sink);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.warn("Laser bridge: could not register {} with Oritech BeamSinks ({})", block, e.toString());
            return false;
        }
    }
}
