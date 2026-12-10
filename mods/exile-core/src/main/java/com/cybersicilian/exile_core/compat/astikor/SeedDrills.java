package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.soil.SoilFertility;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Astikor's seed drill reads the soil (#912): it sows no seed into ground too spent to carry the crop
 * ({@link SoilFertility#cropOdds}), so a worn field goes unsown and the seed stays in the hopper; whoever drives it
 * sees the spent soil's mark ({@link Why#EMPTY}). Farming for each seed sown: mixin/compat/astikor/SeedDrillPlaceCriterionMixin.
 */
public final class SeedDrills {
    /** Below these growth odds the drill holds its seed: the crop would grow at under a fifth of its pace. */
    static final double SPENT = 0.2;

    private SeedDrills() {}

    /** Whether the drill sows {@code crop} at {@code pos}: the soil under it would carry it. */
    public static boolean sows(ServerLevel level, BlockPos pos, BlockState crop) {
        return SoilFertility.cropOdds(level, pos.below(), crop) >= SPENT;
    }

    /** Shows whoever drives the drill (on foot or on the horse drawing it) why the row at {@code soil} went unsown. */
    public static void tell(AbstractDrawnEntity drill, BlockPos soil) {
        Entity puller = drill.getPulling();
        Entity driver = puller instanceof ServerPlayer ? puller : puller == null ? null : puller.getControllingPassenger();
        if (driver instanceof ServerPlayer player) Cue.no(player, soil, Why.EMPTY);
    }
}
