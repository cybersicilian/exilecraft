package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.food.campfire.CampfireFuel;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * When the Keeper falls, "the Foundry's heart is cold" (#1893): its hall, lit as a working forge by
 * {@code FoundryBuilder.dressForge}, cools over a minute, in steps anyone in the hall sees. The fires under the quench
 * basins go out; the channel and the casting pits crust to magma, so the ladles have nothing to pour into; the metal in
 * the ladles and the bell moulds sets ({@link FoundryWorks#COLD}); and the crust goes black. Done by block states alone,
 * no particles and no text; each step is heard once from the hall's middle.
 *
 * <p>The steps run on the overworld's clock from the fall. A server stopped part way finishes them on its next start;
 * the hall's {@link #FLAG} records that it is done, so it is cooled once.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class KeepersHallCools {
    /** Set once the Keeper's Hall has gone cold. */
    public static final String FLAG = "foundry/keepers_hall_cold";
    /** The hall's half-width inside its walls (FoundryBuilder's hall, r 13), how far under its floor the channel's bed
     * lies, and how high over it the ladles hang. */
    private static final int R = 13, BELOW = 2, ABOVE = 12;

    /** The steps, in order, each at its tick after the fall. */
    enum Step {
        /** The death clip (3 s) is over, and a beat later the fires under the basins die. */
        FIRES_OUT(80, SoundEvents.FIRE_EXTINGUISH),
        /** The molten metal in the channel and the casting pits skins over. */
        CRUSTS(300, SoundEvents.LAVA_EXTINGUISH),
        /** The metal left in the ladles and the moulds sets. */
        SETS(600, SoundEvents.ANVIL_LAND),
        /** The crust goes black: the heart is cold. */
        BLACKENS(1200, SoundEvents.BASALT_BREAK);

        final int at;
        final SoundEvent heard;

        Step(int at, SoundEvent heard) {
            this.at = at;
            this.heard = heard;
        }

        /** What a block becomes at this step, or null where it is left as it is. */
        @Nullable
        BlockState cool(BlockState s) {
            return switch (this) {
                case FIRES_OUT -> s.is(BlockTags.CAMPFIRES) && s.getValue(BlockStateProperties.LIT)
                        ? s.setValue(BlockStateProperties.LIT, false) : null;
                case CRUSTS -> molten(s.getFluidState()) ? Blocks.MAGMA_BLOCK.defaultBlockState() : null;
                case SETS -> s.hasProperty(FoundryWorks.COLD) && !s.getValue(FoundryWorks.COLD)
                        ? s.setValue(FoundryWorks.COLD, true) : null;
                case BLACKENS -> s.is(Blocks.MAGMA_BLOCK) ? Blocks.BLACKSTONE.defaultBlockState() : null;
            };
        }
    }

    /** Overworld game time of the fall, or -1 while nothing is cooling; and the next step to take. */
    private static long fell = -1;
    private static int next;

    private KeepersHallCools() {
    }

    /** The Keeper has fallen: the hall starts to cool (its death, and the demo state that stands in for it). */
    public static void begin(MinecraftServer server) {
        if (!FoundryData.get(server).hasFlag(FLAG)) {
            fell = server.overworld().getGameTime();
            next = 0;
        }
    }

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        FoundryData town = FoundryData.get(server);
        fell = -1;
        if (town.foundryBuilt() && town.hasFlag(FoundryKeeperEntity.FLAG) && !town.hasFlag(FLAG)) {
            fell = server.overworld().getGameTime() - Step.BLACKENS.at; // stopped part way: finish it now
            next = 0;
        }
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        if (fell < 0) {
            MinecraftServer idle = event.getServer();
            if (idle.getTickCount() % TEND_EVERY == 0) {
                tend(idle.overworld(), FoundryData.get(idle));
            }
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        FoundryData town = FoundryData.get(server);
        long since = level.getGameTime() - fell;
        Step[] steps = Step.values();
        while (next < steps.length && since >= steps[next].at) {
            take(level, town, steps[next++]);
        }
        if (next == steps.length) {
            town.setFlag(FLAG);
            fell = -1;
        }
    }

    /** Ticks between the hall's looks at its own fires, while the Keeper lives. */
    private static final int TEND_EVERY = 600;

    /**
     * While the Keeper lives the Foundry keeps the fires under its quench basins, as a town keeps its gate fire
     * (Exile Commons' {@code GateFires}): Exile Core's campfires burn down ({@link CampfireFuel}, two minutes from a
     * fresh light), so the hall's stood dark long before anyone reached it, and there was nothing left to go out when
     * the Keeper fell. Each pass, where the hall is loaded, a fire that has burnt down is fed and lit again and a
     * burning one is fed. A fire somebody took away is not set again.
     */
    private static void tend(ServerLevel level, FoundryData town) {
        if (!town.foundryBuilt() || town.hasFlag(FoundryKeeperEntity.FLAG) || town.hasFlag(FLAG)) {
            return;
        }
        for (int cx = -1; cx <= 0; cx++) {
            for (int cz = -1; cz <= 0; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    return; // the hall stands on these four chunks: nothing is loaded for a look
                }
            }
        }
        for (BlockPos p : hall(town)) {
            BlockState s = level.getBlockState(p);
            if (!s.is(BlockTags.CAMPFIRES) || !(level.getBlockEntity(p) instanceof CampfireBlockEntity fire)) {
                continue;
            }
            CampfireFuel fuel = CampfireFuel.of(fire);
            fuel.exile$setFuel(FuelTable.campfireMaxEnergy());
            fire.setChanged();
            if (!s.getValue(BlockStateProperties.LIT) && !s.getValue(BlockStateProperties.WATERLOGGED)) {
                fuel.exile$setBurning(true); // fed already: the light adds no store of its own
                level.setBlock(p, s.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL);
            }
        }
    }

    /** The hall's floor: the Keeper's mark stands one over it. */
    private static int floor(FoundryData town) {
        return town.keeperPos().getY() - 1;
    }

    private static Iterable<BlockPos> hall(FoundryData town) {
        int f = floor(town);
        return BlockPos.betweenClosed(-R, f - BELOW, -R, R, f + ABOVE, R);
    }

    private static void take(ServerLevel level, FoundryData town, Step step) {
        boolean changed = false;
        for (BlockPos p : hall(town)) {
            BlockState cooled = step.cool(level.getBlockState(p));
            if (cooled != null) {
                level.setBlock(p, cooled, Block.UPDATE_ALL);
                changed = true;
            }
        }
        if (changed) {
            level.playSound(null, 0.5, floor(town) + 2.0, 0.5, step.heard, SoundSource.BLOCKS, 3.0F, 0.6F);
        }
    }

    private static boolean molten(FluidState fluid) {
        return fluid.isSource() && fluid.getFluidType().getTemperature() >= 1000;
    }

    /** What is still warm in the hall, for the GameTest: works (ladles, moulds) and lit fires, of each how many, and
     * molten metal left. */
    record Census(int works, int warmWorks, int fires, int litFires, int molten) {
    }

    static Census census(ServerLevel level, FoundryData town) {
        int works = 0, warm = 0, fires = 0, lit = 0, molten = 0;
        for (BlockPos p : hall(town)) {
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(FoundryWorks.COLD)) {
                works++;
                warm += s.getValue(FoundryWorks.COLD) ? 0 : 1;
            } else if (s.is(BlockTags.CAMPFIRES)) {
                fires++;
                lit += s.getValue(BlockStateProperties.LIT) ? 1 : 0;
            } else if (molten(s.getFluidState())) {
                molten++;
            }
        }
        return new Census(works, warm, fires, lit, molten);
    }
}
