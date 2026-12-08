package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreSky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The lamp-day of a cavern town (#2662, docs/cavern-towns.md § Living below): there is no sun underground, so the
 * town's day is the surface sun at its place on the globe (docs/sky.md, {@link CoreSky}), and its lamps are turned up
 * at local sunrise and down at sunset, so the cavern visibly brightens and dims. An Undergarden town reads the sun over
 * the surface block it stands under ({@link TownBuilds.Town#sunScale}: 4 there). Each lamp is a light block
 * ({@link CavernPiece#lamps}); one a player has taken or built over is left alone. Every {@link #EVERY} ticks, in
 * loaded chunks only.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class LampDay {
    /** The lamps' level at night, and at full day. */
    static final int NIGHT = 5, DAY = 15;
    /** Ticks between turns of the lamps. */
    static final int EVERY = 100;

    private LampDay() {
    }

    /**
     * A lamp's level at a vanilla time of day (0 noon, 0.5 midnight): vanilla's own daylight curve on the sun's height
     * ({@code 0.5 + 2 sin}, held to 0..1), from {@link #NIGHT} to {@link #DAY}.
     */
    static int level(double timeOfDay) {
        double sun = Math.cos(timeOfDay * 2 * Math.PI);
        double day = Math.max(0, Math.min(1, 0.5 + 2 * sun));
        return NIGHT + (int) Math.round((DAY - NIGHT) * day);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % EVERY != 0) return;
        ServerLevel overworld = level.getServer().overworld();
        for (TownBuilds.Town town : TownBuilds.get(level).towns().values()) {
            if (town.lamps.isEmpty()) continue;
            BlockPos first = town.lamps.get(0);
            if (!level.isLoaded(first)) continue;
            int lit = level(CoreSky.timeOfDay(overworld, first.getX() * town.sunScale, first.getZ() * town.sunScale));
            for (BlockPos lamp : town.lamps) turn(level, lamp, lit);
        }
    }

    /** Sets one lamp's light to {@code lit}, if it is loaded and still a lamp. */
    static void turn(ServerLevel level, BlockPos lamp, int lit) {
        if (!level.isLoaded(lamp)) return;
        BlockState s = level.getBlockState(lamp);
        if (s.is(Blocks.LIGHT) && s.getValue(LightBlock.LEVEL) != lit) level.setBlock(lamp, s.setValue(LightBlock.LEVEL, lit), 2);
    }
}
