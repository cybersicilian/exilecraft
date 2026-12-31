package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.work.DayHire;
import com.cybersicilian.exile_commons.finance.CheckPaidShift;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Scratch JVM on the Commons classpath. The registered world hook is
 * separately exercised by the coordinated game check. */
public final class DayHireCheck {
    private static final UUID HAND=new UUID(27,191), EMPLOYER=new UUID(103,34);
    private static HiredHands reload(HiredHands value) {
        return HiredHands.load(value.save(new CompoundTag(),null),null);
    }
    private static void work(DayHire.Contract hired,long tick) {
        UUID stranger=new UUID(100,90);
        for(int mask=0;mask<8;mask++) {
            boolean station=(mask&1)!=0, paid=(mask&2)!=0, finance=(mask&4)!=0;
            var rule=new Payroll.Availability(station,paid,finance,hired,tick);
            if(hired!=null && tick<=hired.until()) {
                assert !rule.stationOpen() && !rule.dayOpen(stranger);
                assert rule.dayOpen(EMPLOYER)==!station;
            } else {
                if(station || paid) assert rule.stationOpen() && !rule.dayOpen(EMPLOYER);
                else assert rule.stationOpen()==!finance && rule.dayOpen(EMPLOYER)==!finance;
                assert rule.dayOpen(EMPLOYER)==rule.dayOpen(stranger);
            }
        }
    }
    public static void main(String[] args) {
        if(!DayHireCheck.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        long start=24_312, until=start+DayHire.DAY;
        var roster=new HiredHands();
        assert !roster.serving(HAND,start);
        work(null,start);
        roster.contracts.put(HAND,DayHire.hire(EMPLOYER,start));
        var reopened=reload(roster);
        assert !reopened.serving(EMPLOYER,start);
        for(long now:new long[]{start,until-1,until,until+1}) {
            boolean active=reopened.serving(HAND,now);
            assert active==(now<=until) && active==roster.serving(HAND,now);
            CheckPaidShift.pools(active);
            work(reopened.contracts.get(HAND),now);
        }
        reopened.contracts.computeIfPresent(HAND,(key,c)->c.extended());
        assert reload(reopened).serving(HAND,until+1);
        work(reload(reopened).contracts.get(HAND),until+1);
        reopened.contracts.remove(HAND);
        assert !reload(reopened).serving(HAND,start);
        work(reload(reopened).contracts.get(HAND),start);
        System.out.println("PASS 56 station and companion decisions covering finance pay, transfer, rehire, extension and other employers");
        System.out.println("PASS real day-hire NBT and expiry boundary, saved extension, release and two finance wage pools");
    }
}
