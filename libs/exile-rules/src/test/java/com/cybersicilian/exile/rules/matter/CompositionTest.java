package com.cybersicilian.exile.rules.matter;

import java.util.*;
import org.junit.jupiter.api.Test;
import static com.cybersicilian.exile.rules.matter.WorldWeights.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;
import static org.junit.jupiter.api.Assertions.*;

/** Experimental intervention in the three-channel hidden activation, isolated from world execution.
 * Integer hundredths of one pulse. Unit weights route the selected channel, conserving activation. */
class CompositionTest {
    record Contact(String source,String receiver,boolean aligned) {}
    record Hidden(Contact edge,int[] units) {
        Hidden { units=units.clone(); }
        Hidden steer(Contact match,int delta) {
            if (!edge.equals(match) || !edge.aligned()) return this;
            int[] next=units.clone();
            next[0]-=delta;
            next[2]+=delta;
            if (next[0]<0 || next[2]<0) throw new IllegalArgumentException();
            return new Hidden(edge,next);
        }
        Material.Pulse decode() {
            // Fixed linear readout: the residual hidden axis is heat, plus the irreversible contact loss.
            return new Material.Pulse(60+units[0],units[1],units[2]);
        }
    }
    @Test void intervention() {
        var edge=new Contact("copper","quartz",true);
        var other=new Contact("silver","quartz",true);
        var start=new Hidden(edge,new int[]{40,0,0});
        var changed=start.steer(edge,40);
        var direct=Material.pulse(new Discovery.Reading(COUPLE,UNRESOLVED,Discovery.Status.APPROVED));
        assertEquals(direct,changed.decode());
        assertEquals(new Material.Pulse(100,0,0),start.decode());
        assertEquals(start.decode(),changed.steer(edge,-40).decode());
        assertEquals(start.decode(),start.steer(edge,0).decode());
        assertSame(start,start.steer(other,40));
        assertSame(start,start.steer(new Contact("quartz","copper",true),40));
        assertThrows(IllegalArgumentException.class,()->start.steer(edge,41));
        assertSame(changed,changed.steer(new Contact("copper","quartz",false),40));
    }

    @Test void compareLookupAndWeightReplay() {
        Map<Input,Response> table=new LinkedHashMap<>();
        WorldWeights model=new WorldWeights();
        for (int i=0;i<128;i++) {
            var key=new Input("fixture/contact/"+i,18,1<<(i%2));
            var v=i%2==0?COUPLE:SCATTER;
            table.put(key,v);
            model=model.with(List.of(key),v);
        }
        int direct=0, weighted=0;
        var keys=List.copyOf(table.keySet());
        long a=System.nanoTime();
        for (int i=0;i<20000;i++) direct+=table.get(keys.get(i%128)).ordinal();
        long b=System.nanoTime();
        for (int i=0;i<20000;i++) weighted+=model.forward(keys.get(i%128)).ordinal();
        long c=System.nanoTime();
        assertEquals(direct,weighted);
        for (Input input:keys) assertEquals(table.get(input),model.forward(input));
        System.out.printf("Synthetic replay only, 128 detectors, 20000 calls. Direct %d ns, model %d ns, %d bytes%n",
                b-a,c-b,model.save().length);
        var heldOut=new Input("unseen family",18,1);
        var choices=Set.of(COUPLE,SCATTER);
        assertEquals(UNRESOLVED,new WorldWeights().suggest(heldOut,choices));
        assertEquals(COUPLE,model.suggest(heldOut,choices));
        assertEquals(UNRESOLVED,model.forward(heldOut));
        assertEquals(UNRESOLVED,model.suggest(new Input("unrelated",18,4),choices));
    }
}
