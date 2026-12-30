package com.cybersicilian.exile_legends.realm;

import java.util.*;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile_commons.finance.Perils.Cause;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.*;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;

public final class CrownSeatCheck {
    static Holding title(int id,Rank rank,int liege,int ruler) {
        return new Holding(new HoldingId(id),rank,rank==Rank.BARONY?List.of(new LandId(id)):List.of(),
            liege==0?Optional.empty():Optional.of(new HoldingId(liege)),
            ruler==0?Optional.empty():Optional.of(new PersonId(ruler)),new CultureId("local"),0,0,100,80,false,0);
    }
    static Index index(int king) {
        var holdings=List.of(title(1,Rank.BARONY,3,2),title(2,Rank.BARONY,3,1),title(3,Rank.DUCHY,4,2),
                title(4,Rank.KINGDOM,0,king),title(5,Rank.BARONY,0,3));
        var state=new RealmState(1,1,6,holdings,List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),
            List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),new DeJure(new TreeMap<>(),new TreeMap<>()));
        return new Index(state,new WorldView(List.of(),List.of(),List.of(),List.of(),List.of(),List.of()),null,null);
    }
    private static void reports(Index ix) {
        var here=new LandId(2);
        var other=new LandId(5);
        var head=new Head(47,22,List.of(),here,List.of(),35).at(Optional.of(7));
        var grant=new RealmEvent.HamletFounded(head,here,8,title(2,Rank.BARONY,3,1));
        var made=new Head(48,22,List.of(grant.cause()),here,List.of(),0);
        var mine=new Site(new SiteId(65),Site.Kind.MINE,here,Optional.empty(),Optional.empty(),head.feature(),
                new CultureId("local"),Optional.empty(),grant.cause(),Optional.empty(),List.of());
        var works=new RealmEvent.SiteMade(made,mine);
        var announcement=new Head(49,22,List.of(),other,List.of(),40);
        var death=new RealmEvent.PersonDied(announcement,new PersonId(41),RealmEvent.Death.PLAGUE);
        var filed=RealmCredit.notices(ix,22,List.of(works,death,grant,works,death));
        assert filed.equals(Map.of(here,EnumSet.of(Cause.GRANT,Cause.STRIKE),other,EnumSet.of(Cause.PLAGUE)));
        assert RealmCredit.notices(ix,23,List.of(grant,works,death)).isEmpty();
        assert RealmCredit.notices(ix,22,List.of(works,
            new RealmEvent.PersonDied(head.withSalience(10),new PersonId(41),RealmEvent.Death.PLAGUE),
            new RealmEvent.PersonDied(announcement,new PersonId(41),RealmEvent.Death.AGE))).isEmpty();
        var wrong=new RealmEvent.SiteMade(new Head(48,22,List.of(),other,List.of(),35),mine);
        var different=new RealmEvent.HamletFounded(head.at(Optional.of(9)),here,8,grant.barony());
        var unrelated=new RealmEvent.HamletFounded(new Head(70,22,List.of(),here,List.of(),35).at(head.feature()),here,8,grant.barony());
        for(List<RealmEvent> denied:List.<List<RealmEvent>>of(List.of(grant,wrong),List.of(different,works),List.of(unrelated,works)))
            assert RealmCredit.notices(ix,22,denied).equals(Map.of(here,EnumSet.of(Cause.GRANT)));
        System.out.println("PASS public plague only, local charter and corresponding mine, remote, private, stale and unrelated plans excluded");
    }
    public static void main(String[] args) {
        reports(index(1));
        var ix=index(1);
        assert ix.lands(ix.holding(new HoldingId(4))).equals(List.of(new LandId(1),new LandId(2)));
        assert RealmCredit.crownSeat(ix,new LandId(2));
        for(int i:List.of(1,5,6)) assert !RealmCredit.crownSeat(ix,new LandId(i));
        assert !RealmCredit.crownSeat(index(0),new LandId(1));
        assert !TownTrade.Law.FREE.crownSeat(new UUID(0,1));
        System.out.println("PASS real title index includes vassals, excludes neighbours and requires an occupied royal seat");
    }
}
