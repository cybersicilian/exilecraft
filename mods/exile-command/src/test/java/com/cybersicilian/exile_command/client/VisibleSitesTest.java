package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.BuildQueue.Mode;
import com.cybersicilian.exile_command.net.BuildNetwork.*;
import com.cybersicilian.exile_command.net.StampNetwork.Pin;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VisibleSitesTest {
    private static final UUID HOME = new UUID(1,2);
    private static final Pin LODGE = new Pin("a","lodge",BlockPos.ZERO,7,7,Mode.FIRST);
    private static final Pin CROFT = new Pin("b","croft",new BlockPos(10,3,10),5,7,Mode.NORMAL);
    private static final List<Pin> PINS=List.of(LODGE,CROFT);

    private static Row bill(Pin pin,Mode priority) {
        var site=new Site(pin.site(),1,9L,pin.origin(),priority,Phase.STRUCTURE,0,0,2,0);
        return new Row(pin.blueprint(),"",66,site,List.of());
    }

    private static Works orders(int first,int total,Row... rows) {
        return new Works(true,"","","",0,1,0,1,true,true,HOME,first,total,0,Feedback.NONE,List.of(rows),List.of());
    }

    @Test void finishedSitesLeaveTheMapEvenWhenTheBuildTrayIsClosed() {
        var active=orders(0,1,bill(CROFT,Mode.NORMAL));
        assertEquals(List.of(CROFT),VisibleSites.reconcile(HOME,PINS,active));
        assertTrue(VisibleSites.reconcile(HOME,PINS,orders(0,0)).isEmpty());
        assertSame(PINS,VisibleSites.reconcile(new UUID(1,3),PINS,active));
        assertSame(PINS,VisibleSites.reconcile(HOME,PINS,Works.NONE));
    }

    @Test void aPageCanUpdatePriorityButCannotEraseUnseenSitesOrDiscoverOthers() {
        var changes=orders(1,2,bill(CROFT,Mode.PAUSED));
        var pins=VisibleSites.reconcile(HOME,PINS,changes);
        assertSame(LODGE,pins.getFirst());
        assertEquals(Mode.PAUSED,pins.getLast().mode());
        assertSame(pins,VisibleSites.reconcile(HOME,pins,changes));
        assertEquals(List.of(LODGE),VisibleSites.reconcile(HOME,List.of(LODGE),changes));
    }

    @Test void aReusedKeyCannotRetargetAnOldFootprint() {
        for (var other:List.of(new Pin("a","lodge",CROFT.origin(),7,7,Mode.FIRST),
                new Pin("a","mill",LODGE.origin(),5,7,Mode.FIRST))) {
            assertEquals(List.of(CROFT),VisibleSites.reconcile(HOME,PINS,orders(0,2,bill(other,Mode.NORMAL))));
        }
    }
}
