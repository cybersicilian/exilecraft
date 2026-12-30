package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Private routing table for a single local close. Only actual two-way roads and
 * funded branches can relay sealed mail. No prices or family data travel with it. */
public final class PostalNetwork {
    record Route(List<UUID> stops,long days) {
        UUID end() { return stops.getLast(); }
        boolean valid() {
            return days>0 && days<=120 && stops!=null && stops.size()>=2 && stops.size()<=121 &&
                stops.stream().noneMatch(Objects::isNull) && new HashSet<>(stops).size()==stops.size();
        }
    }
    record Home(UUID town,String partner,long purse,long floor,boolean fed) {}
    private final Map<String,Home> homes=new TreeMap<>();
    private final Set<String> duplicates=new HashSet<>();
    private final Map<UUID,Map<UUID,Integer>> roads=new TreeMap<>();
    private final Map<UUID,Map<UUID,Route>> paths=new HashMap<>();
    private final Map<UUID,Firm> branches=new TreeMap<>();

    public void register(UUID town,MarketDay m) {
        for(var p:m.people) {
            String id=p.id();
            register(id,new Home(town,m.households.partner(id),m.purses.get(id),m.households.reserve(p),p.fed()));
        }
    }
    void register(String id,Home home) {
        if(homes.putIfAbsent(id,home)!=null) duplicates.add(id);
    }
    public void ambiguous(UUID id) { duplicates.add("n"+id); }
    public void connect(UUID a,UUID b,int days) {
        if(!a.equals(b) && days>0) roads.computeIfAbsent(a,k->new TreeMap<>()).merge(b,days,Math::min);
    }
    private Map<UUID,Route> reachable(UUID source) {
        var best=new TreeMap<UUID,Route>();
        var queue=new PriorityQueue<>(Comparator.comparingLong(Route::days).thenComparing(Route::end));
        var start=new Route(List.of(source),0);
        best.put(source,start);
        queue.add(start);
        while(!queue.isEmpty()) {
            Route here=queue.remove();
            if(best.get(here.end())!=here) continue;
            for(var e:roads.getOrDefault(here.end(),Map.of()).entrySet()) {
                UUID next=e.getKey();
                if(!branches.containsKey(next)) continue;
                Integer back=roads.getOrDefault(next,Map.of()).get(here.end());
                if(back==null) continue;
                long delay=here.days+(branches.get(here.end()).id==1 && branches.get(next).id==1?
                    1L:(long)e.getValue()+back);
                if(delay>120 || best.containsKey(next) && best.get(next).days<=delay) continue;
                var stops=new ArrayList<>(here.stops);
                stops.add(next);
                var path=new Route(List.copyOf(stops),delay);
                best.put(next,path);
                queue.add(path);
            }
        }
        return best;
    }
    private Route route(UUID origin,UUID dest) {
        if(origin.equals(dest) || !branches.containsKey(origin) || !branches.containsKey(dest)) return null;
        return paths.computeIfAbsent(origin,this::reachable).get(dest);
    }

    /** Run on a disposable map of immutable book references and return purse
     * debits. The caller publishes both together or discards both on failure. */
    public Map<String,Long> close(Map<UUID,Exchange> books,long day) {
        duplicates.forEach(homes::remove);
        paths.clear();
        branches.clear();
        books.forEach((town,b)->{
            if(b.day!=day) return;
            Firm bank=Remittances.counter(b);
            if(bank!=null) branches.put(town,bank);
        });
        // Look up actual balances, avoiding an all-pairs scan of towns.
        for(UUID source:branches.keySet()) {
            Map<UUID,Set<String>> groups=new TreeMap<>();
            var from=books.get(source);
            for(String who:from.holdings.keySet()) {
                Home current=homes.get(who);
                if(current!=null && !source.equals(current.town) && from.cash(who)>1)
                    groups.computeIfAbsent(current.town,k->new TreeSet<>()).add(who);
            }
            for(var e:groups.entrySet()) {
                UUID dest=e.getKey();
                Route path=route(source,dest);
                if(path==null) continue;
                var result=Remittances.forward(books.get(source),books.get(dest),e.getValue(),path);
                if(result==null) continue;
                books.put(source,result.source());
                books.put(dest,result.destination());
            }
        }
        Map<String,Long> debits=new TreeMap<>();
        for(var entry:homes.entrySet()) {
            String who=entry.getKey();
            Home target=entry.getValue();
            if(target.partner==null || target.purse>=target.floor) continue;
            Home donor=homes.get(target.partner);
            if(donor==null || !who.equals(donor.partner)) continue;
            Route path=route(target.town,donor.town);
            if(path==null) continue;
            Exchange receiving=books.get(target.town);
            var pending=receiving.remittances.asks.get(who);
            long need=max(0,target.floor-target.purse-Remittances.free(receiving,who));
            if(need==0) continue;
            if(pending==null || !pending.sender().equals(target.partner) || !path.equals(pending.path())) {
                if(receiving.remittances.asks.size()>=128) continue;
                var draft=receiving.draft();
                draft.remittances.asks.put(who,new Remittances.Request(target.partner,path,day,need));
                commit(books,target.town,draft,receiving.census());
                continue;
            }
            if(day<pending.sent()+path.days) continue;
            // Only the dated request reaches the donor. The receiving office
            // refuses excess support. Keep the donor's entire debt and food floor.
            Exchange sending=books.get(donor.town);
            long spare=donor.fed && donor.purse>donor.floor?
                max(0,donor.purse-donor.floor-due(sending,target.partner)):0;
            long gift=min(min(need,pending.amount()),spare/2);
            var draft=receiving.draft();
            draft.remittances.asks.remove(who);
            if(gift>0 && day<=pending.sent()+path.days+7) {
                require(debits.putIfAbsent(target.partner,gift+1)==null,"Duplicate household withdrawal");
                draft.change(who,CASH,gift+1);
                Remittances.postage(draft,who,branches.get(target.town).id);
                commit(books,target.town,draft,addExact(receiving.census(),gift+1));
            } else commit(books,target.town,draft,receiving.census());
        }
        return debits;
    }
    private static void commit(Map<UUID,Exchange> books,UUID town,Exchange draft,long expected) {
        draft.revision=incrementExact(draft.revision);
        draft.audit();
        require(draft.census()==expected,"Household letter failed to balance");
        books.put(town,draft);
    }
}
