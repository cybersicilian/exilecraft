package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Settlement;
import java.util.UUID;
import net.minecraft.core.BlockPos;

public final class HuntWitnessCheck {
    public static void main(String[] args) throws Exception {
        CounterEscrowCheck.localConfig();
        var actor=new UUID(2,44);
        var source=new UUID(3,5);
        var elsewhere=new UUID(3,6);
        var a=new SettlementData.Town(new Settlement(source,"Quay",12),"minecraft:overworld",BlockPos.ZERO);
        var b=new SettlementData.Town(new Settlement(elsewhere,"Tow",12),"minecraft:overworld",BlockPos.ZERO);
        var data=CounterEscrowCheck.world(a,b);
        var book=a.finance;
        book.day=1;
        assert book.act("p"+actor,13,book.revision,"deposit 13")==0;
        book.act("p"+actor,0,book.revision,"found venture 6");
        assert book.act("p-patron",24,book.revision,"deposit 24")==0;
        book.act("p-patron",0,book.revision,"offer writ hunt 1 24 2 7");
        book.act("p"+actor,0,book.revision,"manage 2 take 5");
        String before=book.bulletin();
        var lesser=SettlementData.huntCard(a,actor,1,3);
        var greater=SettlementData.huntCard(a,actor,1,4);
        assert lesser.quote().contains("Half pay 12") && greater.quote().contains("Final blow 24, otherwise 12");
        assert !lesser.stamp().equals(greater.stamp()) && SettlementData.huntCard(b,actor,1,4)==null;
        assert SettlementData.huntCard(a,source,1,4)==null && SettlementData.huntCard(a,actor,8,4)==null;
        assert data.attachHunt(elsewhere,actor,1,3)==0 && data.attachHunt(source,actor,1,3)==5;
        assert data.attachHunt(source,actor,1,6)==0 && SettlementData.huntCard(a,actor,1,6)==null;
        var copy=CounterEscrowCheck.roundTrip(a);
        var fresh=CounterEscrowCheck.world(copy,b);
        assert !fresh.witnessedHunt(elsewhere,actor,5,1,1,true);
        assert !fresh.witnessedHunt(source,actor,6,1,1,true);
        assert fresh.witnessedHunt(source,actor,5,1,1,true);
        assert !fresh.witnessedHunt(source,actor,5,1,1,false);
        assert copy.finance.bulletin().equals(before);
        var completed=CounterEscrowCheck.roundTrip(copy).finance;
        assert completed.census()==37;
        completed.act("p"+actor,0,completed.revision,"file 5");
        assert completed.cash("p-patron")==14 && completed.cash("p"+actor)==3 && completed.census()==37;
        assert completed.bulletin().contains("PEST") && !completed.bulletin().contains(actor.toString());
        System.out.println("PASS town and character binding, linked card and carried proof across two actual NBT saves, no remote settlement");
    }
}
