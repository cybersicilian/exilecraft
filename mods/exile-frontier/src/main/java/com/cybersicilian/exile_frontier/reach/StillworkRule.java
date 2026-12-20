package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Stillwork's rule (#3302; docs/progression/acts/act-10-reaches.md § The four):
 * <ul>
 *   <li><b>Rule (soft):</b> rotation only — nothing burns well and no current flows cleanly; every machine runs off
 *       shafts, with power carried and stored as motion. Off-rule (fuel/FE) machines run at {@link #OFF_RULE_RATE}
 *       (1/4) in this dimension, never refused.</li>
 *   <li><b>Hazard:</b> none.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class StillworkRule {
    /** Soft gate: non-kinetic (fuel/FE) machines in the Stillwork run at a quarter rate, never refused. */
    public static final double OFF_RULE_RATE = 0.25;
    private static final int FURNACE_SCAN = 16;

    private StillworkRule() {}

    /** True when {@code level} is the Stillwork Reach. */
    public static boolean isStillwork(Level level) {
        return level != null && Reach.of(level).orElse(null) == Reach.STILLWORK;
    }

    /** Soft rate multiplier for machines in {@code level}: kinetic machines keep 1.0, off-rule run at 0.25. */
    public static double machineRate(Level level, boolean isKinetic) {
        if (!isStillwork(level) || isKinetic) return 1.0;
        return OFF_RULE_RATE;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (!isStillwork(level) || level.players().isEmpty()) return;
        // Every 4 ticks, pull back CookTime by 3 ticks on lit furnaces near players so fuel smelting runs at 1/4 rate.
        if ((level.getGameTime() & 3L) != 0L) return;

        Set<BlockPos> visited = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            BlockPos center = player.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(
                    center.offset(-FURNACE_SCAN, -4, -FURNACE_SCAN),
                    center.offset(FURNACE_SCAN, 4, FURNACE_SCAN))) {
                // Player scan volumes overlap; each furnace must be slowed only once per pass.
                if (visited.add(p.immutable()) && level.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity furnace) {
                    slowFurnace(level, furnace);
                }
            }
        }
    }

    /** Softly slows a fuel furnace to quarter-speed in the Stillwork without refusing it. */
    public static void slowFurnace(ServerLevel level, AbstractFurnaceBlockEntity furnace) {
        CompoundTag nbt = furnace.saveWithoutMetadata(level.registryAccess());
        short cook = nbt.getShort("CookTime");
        if (cook > 3 && nbt.getShort("BurnTime") > 0) {
            nbt.putShort("CookTime", (short) (cook - 3));
            furnace.loadWithComponents(nbt, level.registryAccess());
            furnace.setChanged();
        }
    }
}
