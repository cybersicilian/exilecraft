package com.cybersicilian.exile_commons.world;

import java.util.*;
import com.cybersicilian.exile_commons.town.*;
import static com.cybersicilian.exile_commons.finance.CheckRecruitment.*;

public final class RecruitmentJourney {
    public static void main(String[] args) {
        var employer=poster(true,true);
        var village=heard(employer,false,6,false,true);
        var origin=new Migration.Place(new UUID(0,603),0,0,20,1);
        var forge=new Migration.Place(FORGE,128,0,41,1);
        var quay=new Migration.Place(new UUID(0,604),100,0,44,2);
        var options=List.of(forge,quay);
        Migration.Ties ties=(a,b)->0;
        java.util.function.ToDoubleFunction<Migration.Place> letter=
            p->village.recruitment.preference(WORKER,p.id(),6);
        assert Migration.destination(origin,options,Set.of(),ties).orElseThrow()==quay;
        assert Migration.destination(origin,options,Set.of(),ties,letter).orElseThrow()==forge;
        for(var unavailable:List.of(new Migration.Place(FORGE,128,0,41,0),new Migration.Place(FORGE,128,0,25,1),
                                   new Migration.Place(FORGE,513,0,50,1)))
            assert Migration.destination(origin,List.of(unavailable,quay),Set.of(),ties,letter).orElseThrow()==quay;
        var home=new Settlement(origin.id(),"Origination",0);
        var to=new Settlement(FORGE,"Foundry",0);
        to.freeBedrooms=1;
        var worker=new Townsperson(WORKER,null);
        worker.purse=6;
        home.people.add(worker);
        assert EconomySync.move(home,to,WORKER).orElseThrow()==worker;
        assert EconomySync.move(home,to,WORKER).isEmpty();
        assert !worker.housed && home.people.isEmpty() && to.people.getFirst()==worker && to.freeBedrooms==0;
        assert arrive(employer.draft(),village,worker.housed,false,true)==worker.purse;
        var towns=List.of(new SettlementData.Town(home,"minecraft:overworld",net.minecraft.core.BlockPos.ZERO),
            new SettlementData.Town(to,"minecraft:overworld",net.minecraft.core.BlockPos.ZERO));
        assert CountingHouse.duplicateResidents(towns).isEmpty();
        var stale=new Townsperson(WORKER,null);
        home.people.add(stale);
        assert CountingHouse.duplicateResidents(towns).equals(Set.of(WORKER));
        home.people.remove(stale);
        assert CountingHouse.duplicateResidents(towns).isEmpty();
        System.out.println("PASS duplicate resident on two town rolls suspends hiring and mail until a single home remains");
        worker.housed=true;
        worker.purse=arrive(employer,village,worker.housed,false,true);
        assert worker.purse==10;
        System.out.println("PASS vacancy changes only eligible migration ranking, real EconomySync move, one bed, pay after housing");
    }
}
