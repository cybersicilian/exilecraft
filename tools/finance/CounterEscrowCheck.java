package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.*;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import java.util.*;
import com.cybersicilian.exile_core.sim.SimSetup;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;
import static com.cybersicilian.exile_commons.world.FinanceAccess.*;

/** Exercise the real town and person serializers and both money projections.
 * No player entity, network, running game or private world is required. */
public final class CounterEscrowCheck {
    private static final UUID A=new UUID(4,2), B=new UUID(4,3), C=new UUID(4,4), K=new UUID(5,1);
    private static Town town(long id,long cash) {
        return new Town(new Settlement(new UUID(22,id),"Slate",cash),"minecraft:overworld",BlockPos.ZERO);
    }
    private static SettlementData world(Town... towns) throws Exception {
        SettlementData data=new SettlementData();
        var add=SettlementData.class.getDeclaredMethod("registerTown",Town.class);
        add.setAccessible(true);
        for(var town:towns) add.invoke(data,town);
        return data;
    }
    private static Town roundTrip(Town t) throws Exception {
        var write=SettlementData.class.getDeclaredMethod("writeTown",Town.class);
        var read=SettlementData.class.getDeclaredMethod("readTown",CompoundTag.class);
        write.setAccessible(true);
        read.setAccessible(true);
        return (Town)read.invoke(null,(CompoundTag)write.invoke(null,t));
    }
    private static HaggleMemory stake(Townsperson p,UUID who,int shares) {
        var m=new HaggleMemory();
        m.shares=shares;
        p.haggles.put(who,m);
        return m;
    }
    private static void check(SettlementData data,long sum,long offMarket) {
        assert data.census(List.of(),1).townMoney()==sum;
        var publicInflation=EconomyExport.inflation(data,5);
        assert publicInflation.get("money").getAsLong()==offMarket:publicInflation;
        assert !publicInflation.toString().contains(A.toString());
    }
    private static void refused(Runnable r) {
        try { r.run(); throw new AssertionError("Forbidden settlement"); }
        catch(IllegalArgumentException|ArithmeticException expected) { }
    }
    private static void migrate() throws Exception {
        var source=town(1,30);
        var keeper=new Townsperson(K,null);
        source.settlement.people.add(keeper);
        var a=stake(keeper,A,1);
        var b=stake(keeper,B,1);
        source.accounts.put(C,3L);
        source.finance.act("p"+A,7,0,"deposit 7");
        var target=town(2,20);
        var data=world(source,target);
        ResidentAccounts.dividend(source.settlement,keeper,75);
        assert a.hundredths==75 && b.hundredths==75;
        check(data,60,10); // 1.5 total but neither customer has earned a whole bead.
        ResidentAccounts.dividend(source.settlement,keeper,50);
        assert a.funded()==1 && b.funded()==1 && source.settlement.market.treasury()==28;
        check(data,60,12);
        assert EconomySync.move(source.settlement,target.settlement,K).isPresent();
        assert !source.counterEscrow.pending() && !target.counterEscrow.pending();
        check(data,60,12);
        var loaded=roundTrip(target);
        var person=loaded.settlement.person(K).orElseThrow();
        long cash=person.haggles.get(A).release();
        assert cash==1 && person.haggles.get(A).release()==0 && person.haggles.get(A).hundredths==25;
        var world=world(source,loaded);
        world.economy().see(A,cash,1,5);
        check(world,59,12); // The other bead remains in escrow. A now carries one.
        System.out.println("PASS separate fractional receipts, town and inflation census, migration, NBT and collection counted once");
    }
    private static void died() throws Exception {
        var t=town(3,20);
        var p=new Townsperson(K,null);
        t.settlement.people.add(p);
        stake(p,A,2);
        stake(p,C,1);
        ResidentAccounts.dividend(t.settlement,p,170);
        assert t.settlement.market.treasury()==16;
        t.settlement.remove(K);
        TownEvents.died(t.settlement,p,"beast");
        TownEvents.died(t.settlement,p,"beast");
        assert t.counterEscrow.pending() && t.accounts.isEmpty() && CounterEscrow.custody(t)==4;
        var reload=roundTrip(t);
        for(var mode:List.of(HOSTED,DISCONNECTED,CHECKPOINT))
            refused(()->reload.counterEscrow.credits(mode,reload));
        var data=world(reload);
        check(data,20,4);
        reload.accounts.put(A,Long.MAX_VALUE);
        refused(data::flushFinance);
        assert reload.counterEscrow.pending() && !reload.accounts.containsKey(C);
        reload.accounts.remove(A);
        assert data.flushFinance() && !data.flushFinance();
        assert reload.accounts.equals(Map.of(A,3L,C,1L));
        check(data,20,4);
        var retry=world(roundTrip(reload));
        assert !retry.flushFinance();
        check(retry,20,4);
        System.out.println("PASS closed counter retains funded beads through pending checkpoint, overflow and restart, pays each Ledger once");
    }
    private static void heirs() throws Exception {
        var t=town(4,40);
        var p=new Townsperson(K,null);
        t.settlement.people.add(p);
        t.accounts.put(A,8L);
        t.accounts.put(B,3L);
        t.accounts.put(C,4L);
        var a=stake(p,A,1);
        var b=stake(p,B,1);
        var c=stake(p,C,1);
        a.helped=true;
        b.warmth=8;
        c.counteredDay=4;
        ResidentAccounts.dividend(t.settlement,p,175);
        long baseline=CounterEscrow.custody(t);
        assert baseline==18;
        var heirs=Map.of(A,C,B,C);
        refused(()->CounterEscrow.retirement(HOSTED,t,heirs));
        refused(()->CounterEscrow.retirement(LOCAL,t,Map.of(A,B,B,A)));
        var commit=CounterEscrow.retirement(LOCAL,t,heirs);
        assert a.shares==1 && t.accounts.containsKey(A);
        commit.run();
        assert a.funded()==0 && b.funded()==0 && a.shares==0 && b.shares==0 && a.helped && b.warmth==8 && !c.helped && c.warmth==0 && c.counteredDay==4;
        assert c.shares==3 && c.hundredths==525 && c.funded()==3 && c.unfunded==2;
        assert CounterEscrow.custody(t)==baseline && t.accounts.equals(Map.of(C,15L));
        var reload=roundTrip(t);
        var keeper=reload.settlement.person(K).orElseThrow();
        var sole=keeper.haggles.get(C);
        assert sole.unfunded==2 && sole.release()==3 && sole.hundredths==225 && sole.release()==0;
        ResidentAccounts.dividend(reload.settlement,keeper,1);
        assert sole.hundredths==228 && sole.unfunded==0 && sole.funded()==2;
        assert reload.settlement.market.treasury()==35;
        assert CounterEscrow.custody(reload)+reload.settlement.market.treasury()+3==55;
        var before=sole.hundredths;
        ResidentAccounts.dividend(reload.settlement,keeper,Long.MAX_VALUE);
        assert sole.hundredths==before;
        System.out.println("PASS two retiring customers, one survivor, no transfer of personal favours or new money from merged fractions");
    }
    /** Only for a fresh standalone JVM. The actual NeoForge spec with its
     * default empty target allows local settlement without touching a save. */
    static void localConfig() throws Exception {
        var field=SimSetup.class.getDeclaredField("SPEC");
        field.setAccessible(true);
        var spec=(ModConfigSpec)field.get(null);
        if(spec.isLoaded()) throw new IllegalStateException("Requires an isolated process");
        var config=CommentedConfig.inMemory();
        spec.correct(config);
        assert spec.isCorrect(config);
        var constructor=Class.forName("net.neoforged.fml.config.LoadedConfig")
            .getDeclaredConstructor(CommentedConfig.class,java.nio.file.Path.class,net.neoforged.fml.config.ModConfig.class);
        constructor.setAccessible(true);
        spec.acceptConfig((IConfigSpec.ILoadedConfig)constructor.newInstance(config,null,null));
        assert CountingHouse.local();
    }
    public static void main(String[] args) throws Exception {
        localConfig();
        ResidentAccountsGameTest.checkAccounts();
        System.out.println("PASS actual resident accounts proof with one hundred retail settlements and saved patron memory");
        migrate();
        died();
        heirs();
    }
}
