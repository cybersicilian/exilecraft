package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile_command.net.TownView.Room;
import com.cybersicilian.exile_command.net.TownView.Station;
import com.cybersicilian.exile_command.net.TownView.State;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class StationTraceTest {
    private final BlockPos at=new BlockPos(92,64,570);
    private final Room smithy=new Room("smithy",at,at.offset(3,2,3),false);
    private final Station live=new Station(at,42,State.WORKED);

    @Test void oneActiveHandAndOneSurveyedRoom() {
        for (int i=-1;i<=4;i++) for (int j=-1;j<=3;j++) for (int k=-1;k<=4;k++) {
            var station=new Station(at.offset(i,j,k),42,State.SHORT);
            var result=StationTrace.at(List.of(station),List.of(smithy),42);
            if (i>=0 && i<=3 && k>=0 && k<=3 && j>=0 && j<=2) {
                assertEquals(smithy,result.room());
                assertTrue(result.shortOnInputs());
            } else assertNull(result);
        }
        assertFalse(StationTrace.at(List.of(live),List.of(smithy),42).shortOnInputs());
    }

    @Test void scansNeverLocateAnIdleUnseenOrAmbiguousHand() {
        var rooms=List.of(smithy);
        assertNull(StationTrace.at(List.of(live),rooms,41));
        assertNull(StationTrace.at(List.of(new Station(at,42,State.IDLE)),rooms,42));
        assertNull(StationTrace.at(List.of(new Station(at,-1,State.WORKED)),rooms,-1));
        assertNull(StationTrace.at(List.of(live,new Station(at.east(),42,State.WORKED)),rooms,42));
        assertNull(StationTrace.at(List.of(live,new Station(at,43,State.WORKED)),rooms,42));
        assertNull(StationTrace.at(List.of(live),List.of(),42));
        assertNull(StationTrace.at(List.of(live),List.of(smithy,new Room("workshop",at,at.east(),false)),42));
        assertNull(StationTrace.at(List.of(live),List.of(new Room("unknown",at,at.east(),false)),42));
        assertNull(StationTrace.at(List.of(live),List.of(new Room("bedroom",at,at.east(),true)),42));
    }
}
