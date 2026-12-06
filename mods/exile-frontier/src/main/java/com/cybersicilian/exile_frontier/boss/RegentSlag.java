package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Lays the Slag Regent's slag ({@link RegentSlagBlock}, #2086) where its globs and jets burst, and registers the block
 * (no item: it is only ever laid by the fight). Its look is {@code blockstates/regent_slag.json}, drawn by
 * {@code tools/textures/regent_slag.py}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class RegentSlag {
    public static final ResourceLocation ID = ExileFrontier.id("regent_slag");
    public static final DeferredHolder<Block, RegentSlagBlock> BLOCK = DeferredHolder.create(Registries.BLOCK, ID);
    /** A glob's splash: a plus round where it struck. */
    public static final int[][] PLUS = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** A jet's spill: where it struck and a cell either side along the way it came, east-west or north-south. */
    public static final int[][] ALONG_X = {{0, 0}, {1, 0}, {-1, 0}};
    public static final int[][] ALONG_Z = {{0, 0}, {0, 1}, {0, -1}};

    private RegentSlag() {
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> helper.register(ID, new RegentSlagBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE).noCollission().replaceable().instabreak().noLootTable()
                .sound(SoundType.BASALT).pushReaction(PushReaction.DESTROY).isValidSpawn((s, l, p, t) -> false)
                .lightLevel(s -> RegentSlagBlock.LIGHT[s.getValue(RegentSlagBlock.AGE)]))));
    }

    /**
     * Lays molten slag in each of {@code cells} (x, z offsets) round {@code at}, on the floor there or a step above or
     * below; slag already lying there runs molten again. Returns where it lay.
     */
    public static List<BlockPos> splash(ServerLevel level, BlockPos at, int[][] cells) {
        List<BlockPos> laid = new ArrayList<>();
        BlockState molten = BLOCK.get().defaultBlockState();
        for (int[] c : cells) {
            BlockPos column = at.offset(c[0], 0, c[1]);
            for (BlockPos p : new BlockPos[] {column, column.above(), column.below()}) {
                BlockState there = level.getBlockState(p);
                if (!(there.isAir() || there.is(BLOCK)) || !molten.canSurvive(level, p)) continue;
                level.setBlockAndUpdate(p, molten);
                laid.add(p.immutable());
                break;
            }
        }
        return laid;
    }

    /** Slag at {@code pos} crusts over at once (its Regent died); it crumbles away in its own time. */
    public static void quench(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(BLOCK) && state.getValue(RegentSlagBlock.AGE) < RegentSlagBlock.CRUST) {
            level.setBlock(pos, state.setValue(RegentSlagBlock.AGE, RegentSlagBlock.CRUST), Block.UPDATE_CLIENTS);
        }
    }
}
