package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.*;
import java.util.*;
import java.nio.file.Files;
import com.cybersicilian.exile_commons.town.Settlement;
import net.minecraft.core.BlockPos;
import com.cybersicilian.exile_core.sim.SimSetup.SavedSource;
import net.minecraft.nbt.CompoundTag;
import static com.cybersicilian.exile_commons.world.FinanceAccess.*;

/** Source probe on the server classpath. No world or external endpoint needed. */
public final class AuthorityCheck {
    private static void denied(Runnable effect) {
        try { effect.run(); throw new AssertionError("Expected read-only custody"); }
        catch(IllegalArgumentException expected) { assert expected.getMessage().contains("Read Only"); }
    }
    private static final UUID A=new UUID(1,1), B=new UUID(1,2), C=new UUID(1,3);

    public static void main(String[] args) throws Exception {
        var dir=Files.createTempDirectory("finance-link-");
        var path=dir.resolve("economy-link.json");
        try {
            assert !EconomyLink.legacyHosted(path) && !Files.exists(path);
            Files.writeString(path,"{\"token\":\"\",\"live\":true}");
            assert !EconomyLink.legacyHosted(path);
            String legacy="{\"token\":\"test-only\",\"live\":false}";
            Files.writeString(path,legacy);
            assert EconomyLink.legacyHosted(path) && Files.readString(path).equals(legacy);
            Files.writeString(path,"{");
            assert EconomyLink.legacyHosted(path);
            Files.writeString(path," ".repeat(65537));
            assert EconomyLink.legacyHosted(path);
        } finally {
            Files.deleteIfExists(path);
            Files.delete(dir);
        }
        System.out.println("PASS old economy-only identity, disabled link, missing, unreadable and oversized settings");
        var session=new Session();
        assert session.observe(false,false,false,true)==LOCAL; // discovery I/O
        assert session.observe(false,true,true,false)==LOCAL;
        assert session.observe(false,true,false,false)==DISCONNECTED;
        assert session.observe(false,true,true,true)==CHECKPOINT;
        assert CHECKPOINT.publishable() && !CHECKPOINT.writable();
        assert DISCONNECTED.localEvidence() && !DISCONNECTED.publishable();
        assert session.observe(true,false,false,false)==HOSTED;
        assert session.observe(false,false,false,false)==HOSTED;
        assert session.observe(false,true,true,true)==HOSTED;
        session.stopped();
        assert session.observe(false,false,false,false)==LOCAL;
        System.out.println("PASS hosted loss or stand-down cannot claim custody, local checkpoints resume");

        session.restore(SavedSource.HOSTED,0);
        assert session.observe(false,false,false,false)==HOSTED;
        assert session.observe(false,true,true,false)==HOSTED;
        denied(()->session.observe(false,false,false,false).requireSettlement());
        session.stopped();
        for(var source:List.of(SavedSource.ANNAL,SavedSource.UNLINKED)) {
            session.restore(source,source==SavedSource.UNLINKED?17:0);
            assert session.observe(false,false,false,false)==DISCONNECTED;
            assert session.observe(false,true,false,false)==DISCONNECTED;
            assert session.observe(false,true,true,true)==CHECKPOINT;
            assert session.observe(false,true,true,false)==LOCAL;
            assert session.observe(false,false,false,false)==DISCONNECTED;
            session.stopped();
        }
        session.restore(SavedSource.UNLINKED,0);
        assert session.observe(false,false,false,false)==LOCAL;
        System.out.println("PASS a removed target cannot reclaim a hosted save, missing Annal stays disconnected, fresh world isolated");

        var b=new Exchange();
        b.day=1;
        assert b.act("n"+A,40,0,"deposit 40")==0;
        String initial=b.save();
        var preview=b.tradingDraft(1,false);
        assert preview.act("n"+A,0,b.revision,"withdraw 8")==8;
        var view=TradingDesk.view(b,"n"+A,0,"West Dock",0,List.of(),0,false,HOSTED.notice);
        var copy=TradingDesk.read(view.encode());
        assert copy.readOnly() && copy.vault()==40 && copy.notice().equals(HOSTED.notice);
        assert !TradingDesk.read(TradingDesk.view(b,"n"+A,0,"West Dock",0,List.of()).encode()).readOnly();
        EconomyLink.hostedSelected();
        assert !CountingHouse.local() && !EconomyLink.financeAccess().publishable();
        denied(()->CountingHouse.beginOrder(null));
        var field=CountingHouse.class.getDeclaredField("pending");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var receipts=(Map<Object,CountingHouse.Signature>)field.get(null);
        receipts.put(null,new CountingHouse.Signature(C,A,b.revision,0,"withdraw 8","review",900));
        denied(()->CountingHouse.beginOrder(null));
        assert receipts.isEmpty() && b.save().equals(initial);
        System.out.println("PASS hosted preview and previously issued signature refused, token consumed, private statement retained");

        // Null sentinels: reading any world, cargo or counter here is a failure.
        assert !CountingHouse.dawn(null,null,2,null,null);
        assert !CountingHouse.dawn(null,null,2);
        CountingHouse.retail(null,A,1);
        assert !ResidentAccounts.invest(null,null,null,false);
        assert !ResidentAccounts.invest(null,null,null,true);
        ResidentAccounts.dividend(null,null,100);
        PublicWorks.close(null,2);
        assert BuildAsks.postings(null,null).isEmpty();
        assert !BuildAsks.deliver(null,null,"build|timber",true);
        HarvestReceipts.gathered(null,null,null);
        var data=new SettlementData();
        assert !data.witnessedDelve(A,1,false,true,false,false);
        assert data.attachHunt(A,B,1,4)==0 && !data.witnessedHunt(A,B,3,1,1,true);
        data.settleInvestor(A,C,true);
        assert !data.flushFinance();
        var counter=new SettlementData.Town(new Settlement(A,"West Dock",10),"minecraft:overworld",BlockPos.ZERO);
        counter.finance=b.draft();
        data.incident(counter,Perils.Cause.FLOOD,1,5);
        assert !counter.notices.pending() && counter.finance.save().equals(initial);
        var notices=new FinanceNotices();
        assert !notices.death(HOSTED,b,A,B,false);
        assert !notices.loss(HOSTED,Perils.Cause.FLOOD,1,10);
        assert !notices.pending();
        System.out.println("PASS both dawn entries, retail, public works, harvest, proof, estates and losses keep hosted custody frozen");

        assert notices.death(CHECKPOINT,b,A,B,false);
        assert notices.death(DISCONNECTED,b,B,C,true);
        assert !notices.death(CHECKPOINT,b,A,C,true);
        denied(()->notices.stage(HOSTED,b));
        assert notices.pending() && b.save().equals(initial);
        var writer=SettlementData.class.getDeclaredMethod("writeTown",SettlementData.Town.class);
        var reader=SettlementData.class.getDeclaredMethod("readTown",CompoundTag.class);
        writer.setAccessible(true);
        reader.setAccessible(true);
        var legacy=(CompoundTag)writer.invoke(null,counter);
        assert !legacy.contains("financeNotices");
        legacy.remove("finance");
        var old=(SettlementData.Town)reader.invoke(null,legacy);
        assert !old.notices.pending() && old.finance.census()==0;
        counter.accounts.put(B,17L);
        counter.notices.restore(notices.save());
        var nbt=(CompoundTag)writer.invoke(null,counter);
        var decoded=(SettlementData.Town)reader.invoke(null,nbt);
        assert decoded.accounts.get(B)==17 && decoded.settlement.market.treasury()==10;
        assert decoded.notices.pending() && decoded.finance.save().equals(initial);
        assert decoded.notices.stage(LOCAL,decoded.finance).cash("p"+C)==40;
        assert decoded.notices.pending();
        System.out.println("PASS town NBT round trip retains private queue, vault, treasury, Ledger and legacy default");
        var saved=new FinanceNotices();
        saved.restore(notices.save());
        var heirs=saved.stage(LOCAL,Exchange.load(initial));
        assert heirs.cash("p"+C)==40 && heirs.census()==40 && !heirs.hasEstate("n"+A) && !heirs.hasEstate("n"+B);
        assert heirs.save().equals(notices.stage(LOCAL,b).save());
        assert heirs.save().equals(saved.stage(LOCAL,heirs).save());
        saved.delivered();
        assert !saved.pending() && saved.stage(LOCAL,heirs)==heirs;
        System.out.println("PASS ordered two-generation estate through saved checkpoint, no double distribution");

        var insurance=new Exchange();
        insurance.day=1;
        insurance.act("p"+C,100,insurance.revision,"deposit 100");
        insurance.act("p"+C,0,insurance.revision,"offer calamity beads 1 12 2 7");
        var m=new MarketDay(insurance);
        m.local=true;
        m.treasury=50;
        m.people.add(new MarketDay.Resident("n"+A,0,0,5,false,"",0));
        m.run(new MarketDay.Conditions(2,95,false,false,1,5));
        assert m.treasury==48 && insurance.cash("p"+C)==90;
        assert saved.loss(CHECKPOINT,Perils.Cause.FLOOD,2,5);
        assert !saved.loss(CHECKPOINT,Perils.Cause.FLOOD,2,400);
        var resumed=new FinanceNotices();
        resumed.restore(saved.save());
        var paid=resumed.stage(LOCAL,insurance.draft());
        assert paid.cash("treasury")==5 && paid.cash("p"+C)==97 && paid.census()+m.treasury==150;
        assert resumed.stage(LOCAL,paid).save().equals(paid.save());
        assert insurance.cash("treasury")==0;
        System.out.println("PASS insured flood paid once across checkpoint and reload, total cash and old draft preserved");
    }
}
