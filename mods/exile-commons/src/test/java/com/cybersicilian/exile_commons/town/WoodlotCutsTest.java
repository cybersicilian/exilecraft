package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.WoodlotPlan.Cut;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WoodlotCutsTest {
    private final Districts book = new Districts();
    private Districts.District paint(int x, int end, DistrictKind kind) {
        return book.paint(kind, x, 4, end, 5, (a, b) -> true, 0, 0).orElseThrow();
    }

    @Test void aTransferARepaintAndAReloadPreserveOnlyWhatHasNotBeenCut() {
        var one = paint(2, 3, DistrictKind.WOODLOT);
        var two = paint(6, 7, DistrictKind.WOODLOT);
        var oak = new Cut(42, "minecraft:oak_log", List.of(43L, 42L));
        var birch = new Cut(26, "minecraft:birch_log", List.of(26L));
        one.cut(new Cut(42, oak.species(), List.of(44L, 43L, 42L)));
        one.cut(oak);
        two.cut(birch);
        paint(2, 7, DistrictKind.WOODLOT);
        var copy = new Districts();
        TownDistricts.load(TownDistricts.save(book), copy);
        assertEquals(1, copy.all().size());
        var lot = copy.all().getFirst();
        assertEquals(List.of(oak, birch), lot.cuts());
        lot.cut(new Cut(42, oak.species(), List.of()));
        assertEquals(List.of(birch), lot.cuts());
        assertEquals(List.of(oak, birch), one.cuts());
    }

    @Test void noLogChainsInAPitAndNoUnboundedOrMalformedCuts() {
        var lot = paint(10, 11, DistrictKind.WOODLOT);
        lot.cut(new Cut(1, "", List.of(2L)));
        lot.cut(new Cut(2, "minecraft:oak_log", Collections.nCopies(257, 2L)));
        assertTrue(lot.cuts().isEmpty());
        var pit = paint(14, 17, DistrictKind.MINE);
        pit.cut(new Cut(1, "minecraft:oak_log", List.of(1L)));
        assertTrue(pit.cuts().isEmpty());
        for (long i = 0; i < 40; i++) lot.cut(new Cut(i, "minecraft:oak_log", List.of(i)));
        assertEquals(32, lot.cuts().size());
    }
}
