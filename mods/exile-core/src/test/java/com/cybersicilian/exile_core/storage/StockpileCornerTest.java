package com.cybersicilian.exile_core.storage;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class StockpileCornerTest {
    @Test void everyCornerReadsTheSameLiveInteriorInEitherRopeOrder() {
        BlockPos nw = new BlockPos(-17, 63, -3);
        BlockPos ne = nw.offset(5, 0, 0), sw = nw.offset(0, 0, 4), se = ne.offset(0, 0, 4);
        BlockPos[] posts = {nw, ne, se, sw};
        for (int height : new int[]{2, 1, 2}) {
            AABB ground = new AABB(-16, 63, -2, -12, 63 + height, 1);
            var owners = Map.of(nw, ground);
            for (int i = 0; i < 4; i++) {
                BlockPos p = posts[i], a = posts[(i + 1) % 4], b = posts[(i + 3) % 4];
                assertSame(ground, StockpileMirror.cornerGround(p, a, b, owners::get));
                assertSame(ground, StockpileMirror.cornerGround(p, b, a, owners::get));
                assertNull(StockpileMirror.cornerGround(p, a, b, ignored -> null));
            }
        }
    }

    @Test void unrelatedOrIncompleteRopesDoNotBorrowAnotherStockpilesDimensions() {
        BlockPos nw = BlockPos.ZERO, ne = nw.offset(5, 0, 0), sw = nw.offset(0, 0, 4);
        var owners = Map.of(nw, new AABB(1, 0, 1, 5, 2, 4));
        assertNull(StockpileMirror.cornerGround(nw, ne.above(), sw, owners::get));
        assertNull(StockpileMirror.cornerGround(nw, ne, sw.south(), owners::get));
        assertNull(StockpileMirror.cornerGround(nw, ne, sw.east(), owners::get));
        assertNull(StockpileMirror.cornerGround(nw, ne, ne.east(), owners::get));
    }
}
