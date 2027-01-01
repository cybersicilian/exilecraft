package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateGroup.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class PlateGroupTest {
    @Test void furnaceKeepsItsPagesInMachineOrder() throws Exception {
        var fixture=new InstrumentBookTest();
        fixture.read();
        var tabs=fixture.load().windows().forRig("exile_core:sintering_furnace").tabs().stream()
                .filter(p->p==WORK || p.deck()).toList();
        assertEquals(List.of(WORK),WORKING.members(tabs));
        assertEquals(List.of("INPUT","POWER","GAS","OUTPUT"),RESOURCES.members(tabs).stream()
                .map(MachinePage::name).toList());
        assertEquals(List.of("AUTO","TUNE","DEMAND"),AUTOMATION.members(tabs).stream()
                .map(MachinePage::name).toList());
        assertEquals(List.of(METERS,CHECKS),DIAGNOSTICS.members(tabs));
        assertTrue(RESOURCES.members(List.of(WORK,CHECKS)).isEmpty());
    }

    @Test void switchingGroupsPreservesOnlyAvailableChoices() throws Exception {
        var fixture=new InstrumentBookTest();
        fixture.read();
        var tabs=fixture.load().windows().forRig("exile_core:sintering_furnace").tabs().stream()
                .filter(p->p==WORK || p.deck()).toList();
        var gas=RESOURCES.members(tabs).get(2);
        var saved=Map.of(RESOURCES,gas);
        var keys=PlateKeys.cut(c->20,tabs,WORK,saved);
        assertEquals(4,keys.size());
        assertEquals(gas,keys.get(1).tab());
        var open=PlateKeys.cut(c->20,tabs,gas,saved);
        assertEquals(keys.get(1).hit(),open.get(1).hit());
        assertTrue(open.get(1).active());
        assertEquals(RESOURCES.members(tabs),open.subList(4,8).stream().map(PlateKeys::tab).toList());
        assertTrue(open.get(6).active());
        var fewer=tabs.stream().filter(p->p!=gas).toList();
        assertEquals("INPUT",PlateKeys.cut(c->20,fewer,WORK,saved).get(1).tab().name());
        assertEquals(1,PlateKeys.cut(c->20,List.of(WORK),WORK,saved).size());
    }

    @Test void railAndDrawerHitsStaySeparateAtMaximumDensity() {
        for (boolean sub:List.of(false,true)) for (int n=1;n<=(sub?10:4);n++) {
            int end=14;
            for (int i=0;i<n;i++) {
                var a=PlateKeys.key(i,n,sub);
                assertEquals(end,a.x());
                assertTrue(a.w()>=49);
                assertTrue(a.bottom()<=(sub?57+PlateKeys.SUB_HEIGHT:55));
                end=a.end();
            }
            assertEquals(sub?512:429,end);
        }
        assertEquals(301,57+PlateKeys.SUB_HEIGHT+RackLayout.Bay.PLATE.height());
    }
}
