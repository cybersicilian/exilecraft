package com.cybersicilian.exile.rules.matter;

import java.io.IOException;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;
import com.cybersicilian.exile.rules.matter.WorldWeights.Input;

public class WorldWeightsTest {
    @Test public void causalReplay() throws Exception {
        Input pulse = new Input("copper/quartz/contact/100",20,7);
        Input other = new Input("silver/quartz/contact/100",20,7);
        Input old = new Input("glass/air/gap/10",20,8);
        WorldWeights prior = new WorldWeights().with(List.of(old),INERT);
        WorldWeights updated = prior.with(List.of(pulse),COUPLE);
        byte[] bytes = updated.save();
        WorldWeights model = WorldWeights.load(bytes);
        assertEquals(COUPLE,model.forward(pulse));
        assertEquals(UNRESOLVED,prior.forward(pulse));
        assertEquals(UNRESOLVED,model.forward(other));
        assertEquals(COUPLE,model.suggest(other,Set.of(COUPLE,SCATTER)));
        assertEquals(UNRESOLVED,model.forward(pulse.at(21)));
        assertEquals(INERT,model.forward(old));
        assertEquals(UNRESOLVED,new WorldWeights().forward(pulse));
        assertEquals(UNRESOLVED,model.without(1).forward(pulse));
        assertArrayEquals(prior.save(),model.without(1).save());
        assertArrayEquals(bytes,model.without(1).with(List.of(pulse),COUPLE).save());
        assertSame(model,model.with(List.of(pulse),COUPLE));
        assertThrows(IllegalArgumentException.class,()->model.with(List.of(pulse),SCATTER));
        assertThrows(IllegalArgumentException.class,()->model.with(List.of(pulse,pulse.at(22)),COUPLE));
        assertThrows(IllegalArgumentException.class,()->model.with(List.of(pulse,other.at(21)),COUPLE));
        var range = model.with(List.of(pulse,pulse.at(21),pulse.at(22)),COUPLE);
        assertEquals(COUPLE,range.forward(pulse.at(21)));
        assertEquals(UNRESOLVED,range.forward(pulse.at(23)));
        bytes[10] ^= 1;
        assertThrows(IOException.class,()->WorldWeights.load(bytes));
    }
}
