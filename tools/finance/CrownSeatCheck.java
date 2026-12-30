package com.cybersicilian.exile_legends.realm;

import java.util.*;
import com.cybersicilian.exile.rules.realm.calc.Index;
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
    public static void main(String[] args) {
        var ix=index(1);
        assert ix.lands(ix.holding(new HoldingId(4))).equals(List.of(new LandId(1),new LandId(2)));
        assert RealmCredit.crownSeat(ix,new LandId(2));
        for(int i:List.of(1,5,6)) assert !RealmCredit.crownSeat(ix,new LandId(i));
        assert !RealmCredit.crownSeat(index(0),new LandId(1));
        assert !TownTrade.Law.FREE.crownSeat(new UUID(0,1));
        System.out.println("PASS real title index includes vassals, excludes neighbours and requires an occupied royal seat");
    }
}
