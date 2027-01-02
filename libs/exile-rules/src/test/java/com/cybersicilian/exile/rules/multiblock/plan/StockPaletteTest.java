package com.cybersicilian.exile.rules.multiblock.plan;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class StockPaletteTest {
    private static final List<String> GRADES=List.of("low","medium","high");
    private static final BlockPlan BASE=new BlockPlan(5,1,2,IntStream.range(0,10)
            .mapToObj(i -> new BlockPlan.Cell(i%5,0,i/5,i==2 ? 'W' : '@',i==2 ? "wheel" : "low")).toList(),Set.of());

    @Test void mixedMaterialsAndShortfall() {
        var plan=StockPalette.allocate(BASE,'@',GRADES,id -> switch(id) {
            case "low" -> 1;
            case "medium" -> 2;
            default -> 4;
        });
        assertEquals(List.of("low","medium","wheel","medium","high","high","high","high","low","low"),
                plan.cells().stream().map(BlockPlan.Cell::block).toList());
        assertEquals("low",BASE.cells().get(8).block());
        var seen=new HashMap<Character,String>();
        var layers=List.of(List.of("@@W@@","@@@@@"));
        var drawing=StockPalette.draw(layers,Set.of('W','@','\ue000'),plan,seen);
        assertEquals(2,drawing.aliases().size());
        assertFalse(drawing.aliases().containsKey('\ue000'));
        for (var cell:plan.cells()) {
            char key=drawing.layers().get(cell.y()).get(cell.z()).charAt(cell.x());
            assertEquals(cell.block(),seen.get(key));
            assertEquals(cell.key(),drawing.aliases().getOrDefault(key,key).charValue());
        }
        assertEquals("@@W@@",layers.getFirst().getFirst());
    }

    @Test void missingStockAndUnresolvedKeys() {
        assertEquals(BASE, StockPalette.allocate(BASE,'@',GRADES,id -> -1));
        var unknown=new BlockPlan(5,1,2,BASE.cells(),Set.of('@'));
        assertSame(unknown,StockPalette.allocate(unknown,'@',GRADES,id -> 12));
        assertSame(BASE,StockPalette.allocate(BASE,'@',List.of(),id -> 12));
        assertEquals(1,StockPalette.allocate(BASE,'@',List.of("low","high","high"),id -> id.equals("high") ? 1 : 0)
                .cells().stream().filter(c -> c.block().equals("high")).count());
    }
}
