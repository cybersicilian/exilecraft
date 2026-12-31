package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.ShiftIssue;
import com.cybersicilian.exile_command.net.JobNetwork.Book;
import com.cybersicilian.exile_command.net.JobNetwork.Row;
import com.cybersicilian.exile_command.net.PostingNetwork.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShiftWatchTest {
    private static final UUID HOME = new UUID(0,1), ELIN = new UUID(1,123);
    private static final Follow ORDER = new Follow(HOME, ELIN, "toolsmith", 7);
    private static final Optional<Yield> GOOD = Optional.of(new Yield("tools", .2));
    @Test void receiptRequiresTheSameOpeningANewerDayAndPositiveOutput() {
        var watch = new ShiftWatch();
        watch.expect(ORDER,"Elin");
        assertFalse(watch.accept(new Reading(ORDER,34,false,true,true,GOOD)));
        assertTrue(watch.accept(new Reading(ORDER,34,true,true,true,GOOD)));
        assertTrue(watch.made().isEmpty());
        for (var old : List.of(new Follow(HOME, ELIN,"toolsmith",6),new Follow(HOME,ELIN,"smith",7),
                new Follow(HOME,HOME,"toolsmith",7),new Follow(ELIN,ELIN,"toolsmith",7)))
            assertFalse(watch.accept(new Reading(old,35,false,true,true,GOOD)));
        assertTrue(watch.accept(new Reading(ORDER,35,false,true,false,GOOD)));
        assertTrue(watch.made().isEmpty());
        for (double n : new double[]{Double.NaN, -1, 0, Double.POSITIVE_INFINITY}) {
            assertTrue(watch.accept(new Reading(ORDER,35,false,true,true,Optional.of(new Yield("tools",n)))));
            assertTrue(watch.made().isEmpty());
        }
        assertTrue(watch.accept(new Reading(ORDER,35,false,true,true,GOOD)));
        assertFalse(watch.accept(new Reading(ORDER,34,false,true,false,Optional.empty())));
        assertEquals(GOOD,watch.made());
        assertTrue(watch.accept(new Reading(ORDER,36,false,false,false,Optional.empty())));
        assertNull(watch.next(HOME));
        assertFalse(watch.accept(new Reading(ORDER,37,false,true,true,GOOD)));
        assertTrue(watch.made().isEmpty());
    }
    @Test void doNotShowAnOldCauseForAnotherHandOrAfterASuccessfulShift() {
        var watch=new ShiftWatch();
        var issue=Optional.of(new ShiftIssue(ShiftIssue.Kind.NO_INPUT,"ingots"));
        var crew=new Crew(6,6,issue);
        watch.expect(ORDER,"Elin");
        var signed=new Reading(ORDER,34,true,true,true,Optional.empty(),crew);
        assertTrue(watch.accept(signed));
        assertTrue(watch.issue().isEmpty());
        var missed=new Reading(ORDER,35,false,true,true,Optional.empty(),crew);
        assertTrue(watch.accept(missed));
        assertTrue(watch.current(HOME,missed));
        assertFalse(watch.current(ELIN,missed));
        assertFalse(watch.current(HOME,signed));
        assertEquals(issue,watch.issue());
        assertTrue(watch.accept(new Reading(ORDER,36,false,true,true,GOOD,crew)));
        assertFalse(watch.current(HOME,missed));
        assertTrue(watch.issue().isEmpty());
        assertEquals(GOOD,watch.made());
        assertTrue(watch.accept(new Reading(ORDER,37,false,true,false,Optional.empty(),crew)));
        assertTrue(watch.issue().isEmpty());
        watch.clear();
        assertFalse(watch.current(HOME,missed));
    }

    @Test void aNamedWorkerCanGoFirstButNeverInheritAStaleApproval() {
        var initial = new Row("toolsmith","",0,0,0,false,false,"",List.of());
        var staffed = new Row("toolsmith","",1,1,0,false,false,"",List.of());
        var vacant = new Row("toolsmith","",1,2,0,false,false,"",List.of());
        var direct = new Opening(0,0,0,7,"smithing");
        assertTrue(direct.fits(new Book(HOME,2,List.of(initial),true,false,7),initial,"toolsmith","smithing"));
        var current = new Book(HOME,1,List.of(staffed),true,false,7);
        assertTrue(new Opening(1,1,0,7,"smithing").fits(current,staffed,"toolsmith","smithing"));
        assertFalse(direct.fits(current,staffed,"toolsmith","smithing"));
        var before = new Opening(1,2,0,7,"smithing");
        assertTrue(before.fits(new Book(HOME,1,List.of(vacant),true,false,7),vacant,"toolsmith","smithing"));
        assertFalse(before.fits(current,staffed,"toolsmith","smithing"));
        assertFalse(before.fits(new Book(HOME,1,List.of(vacant),true,false,8),vacant,"toolsmith","smithing"));
        assertEquals("1",HallSheet.staffing(1,0));
        assertEquals("2",HallSheet.staffing(2,1));
        assertEquals("1 / 2",HallSheet.staffing(1,2));
        for (var row : List.of(
                new Row("toolsmith","",0,0,0,true,false,"",List.of()),
                new Row("toolsmith","",0,0,0,false,true,"",List.of()),
                new Row("toolsmith","",0,0,1,false,false,"",List.of()),
                new Row("toolsmith","",0,1,1,false,false,"",List.of()),
                new Row("toolsmith","",0,0,0,false,false,"no_room:workshop",List.of()),
                new Row("miner","",0,0,0,false,false,"no_district:mine",List.of()))) {
            assertFalse(Opening.canChoose(row));
        }
    }

    @Test void rejectChangedStaffingOrWorkshop() {
        var offer = new Opening(5,6,1,3,"smithing");
        for (int i=0;i<8;i++) {
            var target = new Row("toolsmith","",i==1?6:5,i==2?7:6,i==3?2:1,i==4,false,i==5?"no_room:workshop":"",List.of());
            var page = new Book(HOME,8,List.of(target),true,false,i==6?4:3);
            assertEquals(i==0,offer.fits(page,target,"toolsmith", i==7?"logging":"smithing"));
        }
    }
}
