package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceView;
import com.cybersicilian.exile_wilderness.block.PeriodGlass;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * No plain glass in what people built (Ian, 2026-12-17: glass panes feel "anachronistic"). The structure rewrites
 * first turn every plain pane and block of glass into crude glass ({@code exile/structure_rewrites/glazing.json}, which
 * also covers pieces built block by block); here each window, judged whole, takes the glass its walls call for
 * ({@link Glaze}). A window stays crude when its walls say nothing or the glass it wants isn't installed.
 */
final class Glazing implements Motif {
    /** The most cells judged as one window; a bigger glass wall is judged in parts. */
    private static final int MOST = 1024;
    private static final Map<Block, Optional<Glaze>> WALLS = new ConcurrentHashMap<>();

    @Override
    public String id() {
        return "glazing";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.is(PeriodGlass.CRUDE_GLASS_PANE.get()) || template.is(PeriodGlass.CRUDE_GLASS.get());
    }

    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        if (view.judged(pos)) {
            return;
        }
        List<BlockPos> window = window(view, pos, state.getBlock());
        BlockPos low = window.getFirst();
        BlockPos high = low;
        int[] votes = new int[Glaze.values().length];
        for (BlockPos cell : window) {
            low = BlockPos.min(low, cell);
            high = BlockPos.max(high, cell);
            vote(view, cell, votes);
        }
        Glaze glaze = Glaze.CRUDE;
        for (Glaze g : Glaze.values()) {
            if (votes[g.ordinal()] > votes[glaze.ordinal()]) {
                glaze = g;
            }
        }
        int width = Math.max(high.getX() - low.getX(), high.getZ() - low.getZ()) + 1;
        // One colour to a 16-block square, so a building's stained windows mostly match.
        int where = (low.getX() >> 4) * 31 + (low.getZ() >> 4);
        String id = glaze.block(width, high.getY() - low.getY() + 1, window.size(), where);
        boolean pane = state.is(PeriodGlass.CRUDE_GLASS_PANE.get());
        BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(pane ? id + "_pane" : id))
                .filter(to -> to != state.getBlock())
                .ifPresent(to -> window.forEach(cell -> view.put(cell, Weathering.carry(view.at(cell), to))));
    }

    /** The cells of one kind of glass joined to {@code start}, each noted as judged. */
    private static List<BlockPos> window(PieceView view, BlockPos start, Block glass) {
        List<BlockPos> cells = new ArrayList<>();
        cells.add(start);
        view.judge(start);
        for (int i = 0; i < cells.size() && cells.size() < MOST; i++) {
            for (Direction side : Direction.values()) {
                BlockPos next = cells.get(i).relative(side);
                BlockState there = view.at(next);
                if (there != null && there.is(glass) && !view.judged(next)) {
                    view.judge(next);
                    cells.add(next);
                }
            }
        }
        return cells;
    }

    private static void vote(PieceView view, BlockPos cell, int[] votes) {
        for (BlockPos p : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 1, 1))) {
            BlockState there = view.at(p);
            if (there != null && !there.isAir()) {
                WALLS.computeIfAbsent(there.getBlock(), b -> Optional.ofNullable(Glaze.of(BuiltInRegistries.BLOCK.getKey(b).getPath())))
                        .ifPresent(g -> votes[g.ordinal()]++);
            }
        }
    }
}
