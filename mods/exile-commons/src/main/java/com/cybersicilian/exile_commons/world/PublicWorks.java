package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.finance.Projects;
import com.cybersicilian.exile_commons.finance.Exchange;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Rebuilding;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Projects.Need;

/** Finance only the remaining shortages after ordinary trade and road construction.
 * TownLinks owns the shipping manifest. An Annal caravan already owns its own cargo. */
final class PublicWorks {
    private PublicWorks() {}
    record Gap(Need need,String good,double units) {}

    static void close(SettlementData data,long day) {
        if(!CountingHouse.local()) return;
        List<TownTrade.Shipment> manifest=new ArrayList<>(TownLinks.lastHaul());
        List<SettlementData.Town> towns=new ArrayList<>();
        data.towns().forEach(towns::add);
        towns.sort(Comparator.comparing(t->t.settlement.id));
        for(var town:towns) {
            var s=town.settlement;
            if(town.finance.day!=day || !town.finance.projects.eligible(town.finance) ||
                    s.population()==0 || Settlement.SHUT.test(s)) continue;
            var links=TownLinks.linksOf(data,s.id);
            links.sort(Comparator.comparingInt((Transport.Link l)->l.length).thenComparing(l->l.a).thenComparing(l->l.b));
            outer: for(Gap gap:gaps(s,links,town.finance,DailyTick.goods)) {
                var purchase=town.finance.draft();
                int bought=purchase.projects.procure(purchase,gap.need,gap.good,gap.units);
                if(bought>0) {
                    s.market.addStock(gap.good,bought);
                    town.finance=purchase;
                    break;
                }
                if(Settlement.SIMULATED.test(s)) continue;
                for(var link:links) {
                    if(!link.inRange()) continue;
                    var source=data.town(link.a.equals(s.id)?link.b:link.a).orElse(null);
                    if(source==null || source.finance.day!=day || Settlement.SHUT.test(source.settlement)
                            || Settlement.SIMULATED.test(source.settlement)) continue;
                    var shipment=buy(town.finance,s,source.settlement,source.shelves,link,gap,manifest,DailyTick.goods);
                    if(shipment!=null) {
                        town.finance=shipment.book();
                        manifest.add(shipment.row());
                        break outer;
                    }
                }
            }
        }
        TownLinks.lastHaul=List.copyOf(manifest);
    }

    static List<Gap> gaps(Settlement s,List<Transport.Link> links,Exchange book,CommodityRegistry goods) {
        List<Gap> needs=new ArrayList<>();
        double food=goods.all().stream().filter(c->c.food()).mapToDouble(c->s.market.stock(c.id())).sum();
        boolean quarantine=Projects.quarantine(book);
        if(food<s.population()*(quarantine?2.0:1.0)) {
            for(String good:List.of("grain","produce","meals","fish","meat"))
                needs.add(new Gap(quarantine?Need.QUARANTINE:Need.FOOD,good,s.population()*2.0-food));
        }
        if(s.rebuilding.progress().length==0 && s.people.stream().anyMatch(p->"builder".equals(p.profession)))
            s.rebuilding.next().ifPresent(kind->new TreeMap<>(Rebuilding.COST.get(kind)).forEach((good,amount)->{
                double shortage=amount-s.market.stock(good);
                if(shortage>0) needs.add(new Gap(Need.REPAIR,good,shortage));
            }));
        for(var link:links) if(link.a.equals(s.id) && link.building!=null)
            new TreeMap<>(link.building.materialsPerBlock).forEach((good,per)->{
                double blocks=min(link.building.blocksPerBuilderDay,max(0,link.length-link.laid));
                double shortage=ceil(blocks*per)-s.market.stock(good);
                if(shortage>0) needs.add(new Gap(Need.ROAD,good,shortage));
            });
        var tools=goods.get("tools");
        boolean grant=Projects.outfitting(book);
        double floor=grant?min(4,1+ceil(s.population()/3.0)):1;
        if(tools.isPresent() && (grant || s.target(tools.get())>0) && s.market.stock("tools")<floor)
            needs.add(new Gap(grant?Need.OUTFIT:Need.TOOLS,"tools",floor-s.market.stock("tools")));
        return needs;
    }

    record Purchase(Exchange book,TownTrade.Shipment row) {}
    static Purchase buy(Exchange saved,Settlement buyer,Settlement seller,StoreCount shelves,Transport.Link link,
                                          Gap gap,List<TownTrade.Shipment> manifest,CommodityRegistry goods) {
        if(!link.inRange() || !(link.a.equals(seller.id)&&link.b.equals(buyer.id) ||
                link.b.equals(seller.id)&&link.a.equals(buyer.id))) return null;
        var commodity=goods.get(gap.good).orElse(null);
        if(commodity==null) return null;
        int used=manifest.stream().filter(t->(t.from().equals(link.a)&&t.to().equals(link.b)) ||
                (t.from().equals(link.b)&&t.to().equals(link.a))).mapToInt(TownTrade.Shipment::units).sum();
        double floor=max(seller.keep(commodity),seller.target(commodity));
        if(commodity.food()) floor=max(floor,2L*seller.population());
        int available=(int)min(link.built.cargoPerDay-used,seller.market.stock(gap.good)-floor);
        if(available<=0) return null;
        var terms=TownTrade.law().terms(TownTrade.stall(seller),TownTrade.stall(buyer));
        if(!terms.open()) return null;
        long ask=seller.market.price(commodity,seller.target(commodity));
        if(ask<=0 || ask>1_000_000 || terms.tollPerUnit()>1_000_000) return null;
        var book=saved.draft();
        var quote=new Projects.Quote(gap.need,gap.good,available,gap.units,ask,terms.tollMilli(ask),
                link.built.loss,seller.id.toString());
        var fill=book.projects.fund(book,quote);
        if(fill==null || seller.market.treasury()>Long.MAX_VALUE-fill.gross() ||
                fill.toll()>0 && terms.keeper().treasury()>Long.MAX_VALUE-fill.toll()) return null;
        // All prices, custody, law and capacity checked on this thread before mutation.
        FinanceStock.apply(shelves,seller.market,Map.of(gap.good,-(long)fill.sent()));
        buyer.market.addStock(gap.good,fill.arrived());
        seller.market.addTreasury(fill.gross()-fill.toll());
        if(fill.toll()>0) terms.keeper().addTreasury(fill.toll());
        return new Purchase(book,new TownTrade.Shipment(seller.id,buyer.id,gap.good,fill.sent(),fill.arrived(),fill.gross(),0,fill.toll()));
    }
}
