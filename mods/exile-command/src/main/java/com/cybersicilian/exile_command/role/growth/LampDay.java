package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreSky;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The lamp-day of a cavern town (#2662, docs/cavern-towns.md § Living below): there is no sun underground, so the
 * town's day is the surface sun at its place on the globe (docs/sky.md, {@link CoreSky}), and its lamps are turned up
 * at local sunrise and down at sunset, so the cavern visibly brightens and dims. An Undergarden town reads the sun over
 * the surface block it stands under ({@link TownBuilds.Town#sunScale}: 4 there). Each lamp is a light block
 * ({@link CavernPiece#lamps}); one a player has taken or built over is left alone. Every {@link #EVERY} ticks, in
 * loaded chunks only.
 *
 * <p>The same time of day is the town's clock in Commons (#2758, {@code TownClock}, installed by {@code CavernClock}),
 * so its folk sleep, keep shop and are raided by it. A town with a lamplighter on its books and in the world has its
 * lamps walked by them ({@code role/work/LampRound}), each turned to {@link #target} as they pass; with none, or without
 * Commons, the lamps follow {@link #level} here on their own.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class LampDay {
    /** The lamps' level at night, and at full day. */
    public static final int NIGHT = 5, DAY = 15;
    /** Ticks between turns of the lamps. */
    static final int EVERY = 100;

    private LampDay() {
    }

    /**
     * A lamp's level at a vanilla time of day (0 noon, 0.5 midnight): vanilla's own daylight curve on the sun's height
     * ({@code 0.5 + 2 sin}, held to 0..1), from {@link #NIGHT} to {@link #DAY}.
     */
    public static int level(double timeOfDay) {
        double sun = Math.cos(timeOfDay * 2 * Math.PI);
        double day = Math.max(0, Math.min(1, 0.5 + 2 * sun));
        return NIGHT + (int) Math.round((DAY - NIGHT) * day);
    }

    /**
     * What a lamplighter turns a lamp to (#2758): up to {@link #DAY} once the curve is past its middle (local sunrise),
     * down to {@link #NIGHT} below it (sunset). A hand turns a lamp at once, not by degrees.
     */
    public static int target(double timeOfDay) {
        return level(timeOfDay) >= (NIGHT + DAY + 1) / 2 ? DAY : NIGHT;
    }

    /** The town's time of day: the surface sun over its first lamp (at {@link TownBuilds.Town#sunScale}); NaN with no lamps. */
    public static double timeOfDay(ServerLevel level, TownBuilds.Town town) {
        if (town.lamps.isEmpty()) return Double.NaN;
        BlockPos first = town.lamps.get(0);
        return CoreSky.timeOfDay(level.getServer().overworld(), first.getX() * town.sunScale, first.getZ() * town.sunScale);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % EVERY != 0) return;
        boolean commons = ModList.get().isLoaded("exile_commons");
        for (Map.Entry<UUID, TownBuilds.Town> en : TownBuilds.get(level).towns().entrySet()) {
            TownBuilds.Town town = en.getValue();
            if (town.lamps.isEmpty()) continue;
            if (commons) CommonsTowns.lamps(level, en.getKey(), town.lamps.size()); // the books keep its lamplighters
            if (!level.isLoaded(town.lamps.get(0))) continue;
            if (commons && CommonsTowns.lamplighterIn(level, en.getKey())) continue; // walked by hand (LampRound)
            int lit = level(timeOfDay(level, town));
            for (BlockPos lamp : town.lamps) turn(level, lamp, lit);
        }
    }

    /** Whether a lamp is loaded, still a lamp, and not at {@code lit}: one a lamplighter's round should turn. */
    public static boolean due(ServerLevel level, BlockPos lamp, int lit) {
        if (!level.isLoaded(lamp)) return false;
        BlockState s = level.getBlockState(lamp);
        return s.is(Blocks.LIGHT) && s.getValue(LightBlock.LEVEL) != lit;
    }

    /** Sets one lamp's light to {@code lit}, if it is loaded and still a lamp. */
    public static void turn(ServerLevel level, BlockPos lamp, int lit) {
        if (due(level, lamp, lit)) level.setBlock(lamp, level.getBlockState(lamp).setValue(LightBlock.LEVEL, lit), 2);
    }
}
