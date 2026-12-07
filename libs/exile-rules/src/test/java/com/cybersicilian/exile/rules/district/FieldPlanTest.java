package com.cybersicilian.exile.rules.district;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cybersicilian.exile.rules.district.FieldPlan.Act;
import com.cybersicilian.exile.rules.district.FieldPlan.Cell;
import com.cybersicilian.exile.rules.district.FieldPlan.Ground;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FieldPlanTest {
    @Test
    void inSeasonEveryCellHasItsAct() {
        assertEquals(Optional.of(Act.TILL), FieldPlan.act(Ground.BARE, true));
        assertEquals(Optional.of(Act.SOW), FieldPlan.act(Ground.TILLED, true));
        assertEquals(Optional.of(Act.HARVEST), FieldPlan.act(Ground.RIPE, true));
        assertEquals(Optional.empty(), FieldPlan.act(Ground.GROWING, true));
        assertEquals(Optional.empty(), FieldPlan.act(Ground.OTHER, true));
    }

    @Test
    void outOfSeasonTheFieldLiesFallowButTheRipeComeIn() {
        assertEquals(Optional.empty(), FieldPlan.act(Ground.BARE, false));
        assertEquals(Optional.empty(), FieldPlan.act(Ground.TILLED, false));
        assertEquals(Optional.of(Act.HARVEST), FieldPlan.act(Ground.RIPE, false));
        List<Cell> cells = List.of(new Cell(0, 0, Ground.BARE), new Cell(1, 0, Ground.RIPE), new Cell(2, 0, Ground.TILLED));
        assertEquals(List.of(new Cell(1, 0, Ground.RIPE)), FieldPlan.round(cells, false, 0, 0));
    }

    @Test
    void aRoundWalksNearestNextAndStopsAtItsSize() {
        List<Cell> cells = List.of(new Cell(5, 0, Ground.BARE), new Cell(1, 0, Ground.BARE), new Cell(3, 0, Ground.BARE));
        assertEquals(List.of(cells.get(1), cells.get(2), cells.get(0)), FieldPlan.round(cells, true, 0, 0));
        List<Cell> many = new ArrayList<>();
        for (int i = 0; i < 50; i++) many.add(new Cell(i, 0, Ground.TILLED));
        assertEquals(FieldPlan.ROUND, FieldPlan.round(many, true, 0, 0).size());
    }
}
