package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.HaggleMemory;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.require;
import static com.cybersicilian.exile_commons.world.SettlementData.Town;

/** Real coin leaves the treasury only as each customer's own receipt reaches
 * a whole bead. Never pool remainders across people, keepers or branches. */
final class CounterEscrow {
    /** A missing keeper is not proof of death. A confirmed death preserves
     * earned coin here until a local close can credit the customer's Ledger. */
    private final Map<UUID,Long> closed=new TreeMap<>();

    RentBook rents = new RentBook();

    /** If the original chest is gone, release the private receipt to the same Ledger as a closed counter. */
    Runnable release(RentBook draft, Map<UUID,Long> returned) {
        var balances = new TreeMap<UUID,Long>();
        returned.forEach((who, held) -> balances.put(who, addExact(closed.getOrDefault(who, 0L), held)));
        return () -> {
            rents = draft;
            closed.putAll(balances);
        };
    }

    static long custody(Town t) {
        long coin=addExact(t.finance.census(), t.counterEscrow.rents.custody());
        for(long v:t.accounts.values()) coin=addExact(coin,v);
        for(long v:t.counterEscrow.closed.values()) coin=addExact(coin,v);
        for(var keeper:t.settlement.people) for(var claim:keeper.haggles.values())
            coin=addExact(coin,claim.funded());
        return coin;
    }

    boolean pending() { return !closed.isEmpty(); }
    void lostKeeper(Townsperson keeper) {
        // An unlinked body cannot retain customer money. This is a change of
        // storage only, including when hosted. No payment or treasury mutation.
        var moved=new TreeMap<UUID,Long>();
        keeper.haggles.forEach((id,claim)->{
            long paid=claim.funded();
            if(paid>0) moved.put(id,addExact(closed.getOrDefault(id,0L),paid));
        });
        closed.putAll(moved);
        for(var id:moved.keySet()) keeper.haggles.get(id).release();
    }
    void write(CompoundTag tag) {
        rents.write(tag);
        if(!pending()) return;
        var claims=new CompoundTag();
        closed.forEach((id,amount)->claims.putLong(id.toString(),amount));
        tag.put("counterEscrow",claims);
    }
    void read(CompoundTag tag) {
        rents.read(tag);
        var claims=tag.getCompound("counterEscrow");
        for(var key:claims.getAllKeys()) {
            long money=claims.getLong(key);
            require(money>0 && closed.putIfAbsent(UUID.fromString(key),money)==null,"Invalid closed shop proceeds");
        }
    }
    Map<UUID,Long> credits(FinanceAccess access,Town town) {
        access.requireSettlement();
        var balances=new HashMap<UUID,Long>();
        closed.forEach((customer,money)->balances.put(customer,
            addExact(town.accounts.getOrDefault(customer,0L),money)));
        return balances;
    }
    void delivered() { closed.clear(); }

    /** Merge only monetary rights. Tea, friendships, insults and patron favours
     * belong to the old customer. An extra whole bead formed by adding two
     * fractions has not yet left the treasury and cannot be withdrawn. */
    private record Rights(int shares,long hundredths,long reserved) {
        static Rights of(HaggleMemory claim) {
            return claim==null?new Rights(0,0,0):new Rights(claim.shares,claim.hundredths,claim.funded());
        }
        Rights plus(Rights other) {
            int total=addExact(shares,other.shares);
            require(total<=10,"Invalid shop participation");
            return new Rights(total,addExact(hundredths,other.hundredths),addExact(reserved,other.reserved));
        }
        void assign(HaggleMemory claim) {
            claim.shares=shares;
            claim.hundredths=hundredths;
            claim.unfunded=hundredths/100-reserved;
        }
    }
    /** All arithmetic occurs before any live change. The caller first proves
     * retired and surviving characters using the server's Sleeper register. */
    static Runnable retirement(FinanceAccess access,Town town,Map<UUID,UUID> heirs) {
        access.requireSettlement();
        if(heirs.isEmpty()) return ()->{};
        require(Collections.disjoint(heirs.keySet(),heirs.values()),"Choose a surviving heir");
        var balances=new HashMap<UUID,Long>();
        heirs.forEach((dead,heir)->{
            long amount=addExact(town.accounts.getOrDefault(dead,0L), town.counterEscrow.rents.held(dead));
            if(amount>0) balances.merge(heir,amount,Math::addExact);
        });
        balances.replaceAll((heir,amount)->addExact(town.accounts.getOrDefault(heir,0L),amount));
        var changes=new ArrayList<Runnable>();
        for(var keeper:town.settlement.people) {
            var next=new HashMap<UUID,Rights>();
            keeper.haggles.forEach((customer,memory)->{
                UUID heir=heirs.get(customer);
                if(heir==null || memory.shares==0 && memory.hundredths==0) return;
                next.merge(heir,Rights.of(memory),Rights::plus);
                changes.add(()->new Rights(0,0,0).assign(memory));
            });
            next.forEach((id,inherited)->{
                var joined=inherited.plus(Rights.of(keeper.haggles.get(id)));
                changes.add(()->joined.assign(keeper.haggles.computeIfAbsent(id,k->new HaggleMemory())));
            });
        }
        return ()->{
            heirs.keySet().forEach(town.counterEscrow.rents::retire);
            heirs.keySet().forEach(town.accounts::remove);
            town.accounts.putAll(balances);
            changes.forEach(Runnable::run);
        };
    }
}
