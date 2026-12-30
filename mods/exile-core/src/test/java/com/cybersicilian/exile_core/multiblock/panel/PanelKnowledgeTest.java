package com.cybersicilian.exile_core.multiblock.panel;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.LookAtRules.Need;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class PanelKnowledgeTest {
    private static PanelKnowledge reader(String key,int level,double ease) {
        var skills=new ArrayList<>(PanelKnowledge.NOVICE.levels());
        skills.set(PanelKnowledge.SUBJECTS.indexOf(key),level);
        return new PanelKnowledge(skills,ease,false);
    }

    @Test void observationAndInspectionUseTheSameEasedThreshold() {
        var need=Need.parse("engineering 24");
        assertFalse(PanelKnowledge.NOVICE.reads(need));
        assertFalse(reader("engineering",17,.25).reads(need));
        assertTrue(reader("engineering",18,.25).reads(need));
        assertFalse(reader("smithing",99,0).reads(need));
        assertFalse(reader("observation",74,.25).reads(need));
        assertTrue(reader("observation",75,.25).reads(need));
        assertFalse(reader("engineering",0,1).reads(need));
        assertTrue(new PanelKnowledge(PanelKnowledge.NOVICE.levels(),0,true).reads(need));
    }

    @Test void twoReadersHaveIndependentBoundedPayloadsAndNoMachineFields() {
        var first=new PanelKnowledge.Sheet(UUID.randomUUID(),reader("logistics",255,.2));
        var second=new PanelKnowledge.Sheet(UUID.randomUUID(),reader("mining",42,.36));
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try {
            var codec=PanelKnowledge.Sheet.CODEC;
            codec.encode(wire,first);
            codec.encode(wire,second);
            assertEquals(2*(16+1+PanelKnowledge.SUBJECTS.size()+8+1),wire.readableBytes());
            var a=codec.decode(wire);
            var b=codec.decode(wire);
            assertEquals(first,a);
            assertEquals(second,b);
            assertFalse(wire.isReadable());
            assertEquals(0,a.profile().level("mining"));
            assertEquals(0,b.profile().level("logistics"));
            assertThrows(UnsupportedOperationException.class,()->a.profile().levels().set(0,0));
            wire.writeUUID(first.reader()).writeByte(255);
            assertThrows(IllegalArgumentException.class,()->codec.decode(wire));
        } finally { wire.release(); }
    }

    @Test void noUnknownRanksOrUnboundedInspection() {
        assertThrows(IllegalArgumentException.class,()->reader("observation",256,0));
        assertThrows(IllegalArgumentException.class,()->reader("precision",-1,0));
        assertThrows(IllegalArgumentException.class,()->reader("engineering",25,Double.NaN));
        assertThrows(IllegalArgumentException.class,()->reader("logistics",0,1.1));
        assertThrows(IllegalArgumentException.class,()->new PanelKnowledge(List.of(),.5,false));
        assertEquals(0,PanelKnowledge.NOVICE.level("missing"));
    }
}
