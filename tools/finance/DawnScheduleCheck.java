package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.*;
import java.util.*;

public class DawnScheduleCheck {
    private static final class Town {
        Exchange book=new Exchange();
        long treasury=90, purse=100, last=1;
        Map<String,Long> stocks=Map.of("ore",10L,"ingots",0L);
        boolean busy;
        List<Long> reported=new ArrayList<>();
        Town() {
            book.day=1;
            long ledger=book.act("p-owner",100,book.revision,"deposit 60");
            ledger=book.act("p-owner",ledger,book.revision,"found factory 4");
            ledger=book.act("p-owner",ledger,book.revision,"offer calamity beads 1 12 2 7");
            assert ledger==40;
        }
        void tick(long today,boolean pause) {
            DawnSchedule.advance(last,today,7,()->busy,day->{
                long total=book.census()+treasury+purse;
                var m=new MarketDay(book);
                m.local=true;
                m.treasury=treasury;
                m.stock.putAll(stocks);
                m.prices.putAll(Map.of("ore",3L,"ingots",12L,"grain",2L));
                m.harvest=Map.of("grain",day==4?3.0:12.0);
                if(day==3) m.freight("ore",10,8.5);
                m.people.add(new MarketDay.Resident("n-worker",purse,2,70,true,"smith",0));
                m.run(new MarketDay.Conditions(day,90,false,false,1,5));
                stocks=Map.copyOf(m.stock);
                purse=m.purses.get("n-worker"); treasury=m.treasury;
                assert total==book.census()+treasury+purse;
                reported.add(day);
                last=day;
                busy=pause;
            });
        }
    }
    public static void main(String[] args) {
        var reference=new Town();
        reference.tick(8,false);
        var t=new Town();
        t.busy=true;
        String initial=t.book.save();
        t.tick(8,true);
        assert t.last==1 && t.reported.isEmpty() && initial.equals(t.book.save());
        for(int d=2;d<=8;d++) {
            t.busy=false;
            t.tick(8,true);
            assert t.last==d && t.reported.size()==d-1;
            t.tick(8,true);
            assert t.reported.size()==d-1;
            t.book=t.book.draft();
        }
        assert t.reported.equals(reference.reported) && t.purse==reference.purse && t.treasury==reference.treasury;
        assert t.book.save().equals(reference.book.draft().save()) && t.book.bulletin().contains("FREIGHT")
            && t.book.bulletin().contains("GRAIN") && t.stocks.equals(reference.stocks) && t.stocks.get("ore")<10;
        System.out.println("PASS seven interrupted and reloaded closes equal contiguous shifts, insurance, purses, crops and freight");
        var gap=new Town();
        gap.tick(90,false);
        assert gap.reported.equals(List.of(84L,85L,86L,87L,88L,89L,90L));
        gap.tick(90,false); gap.tick(80,false);
        assert gap.reported.size()==7 && gap.last==90;
        System.out.println("PASS long absence ends on the current day in seven closes, no eighth close, rewind or duplicate");
        long time=12*24_000L+722;
        assert DawnSchedule.reportDay(12,-1)==12 && DawnSchedule.reportDay(12,7)==7;
        assert DawnSchedule.checkpointTime(time,7)==7*24_000L;
        assert DawnSchedule.checkpointTime(time,12)==time && DawnSchedule.checkpointTime(time,13)==time;
        System.out.println("PASS pre-dawn periodic checkpoint stays behind the pending day, current round keeps sub-day clock");
    }
}
