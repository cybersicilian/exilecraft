package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** The receiver can offer only unpledged stock of an insolvent charter.
 * One local fixing and one quantity cap govern residents and visitors alike. */
public final class ReceiverSales {
    private ReceiverSales() {}
    public record Lot(int issuer,String good,long each,long available) {
        public String label() { return "#"+issuer+" · "+good+" × "+available+" @ "+each; }
    }
    static Lot quote(Exchange b,int id,String good) {
        Firm f=b.firms.get(id);
        long fixing=b.quotes.getOrDefault(good,0L);
        if(f==null || !f.failed || fixing<1 || fixing>1_000_000 || good.equals(CASH) ||
                good.matches("[cp][0-9]+")) return null;
        long each=ceilDiv(fixing*3,4);
        long needed=b.estates.due(id)-b.cash(f.key());
        long available=min(min(b.get(f.key(),good),needed/each),100);
        return available<1?null:new Lot(id,good,each,available);
    }
    static List<Lot> list(Exchange b) {
        var sales=new ArrayList<Lot>();
        for(Firm f:b.firms.values()) if(f.failed) {
            for(String good:b.holdings.getOrDefault(f.key(),Map.of()).keySet()) {
                Lot lot=quote(b,f.id,good);
                if(lot!=null) sales.add(lot);
            }
        }
        if(sales.size()<=64) return sales;
        Collections.rotate(sales,-floorMod(b.day,sales.size()));
        return sales.subList(0,64);
    }
    static void buy(Exchange b,String who,int id,String good,long units) {
        var lot=quote(b,id,good);
        require(lot!=null && units>0 && units<=lot.available,"Lot unavailable at the receiver");
        var estate=b.firms.get(id);
        long total=multiplyExact(lot.each,units);
        if(who.startsWith("f")) {
            var buyer=b.firm(Integer.parseInt(who.substring(1)));
            require(b.free(buyer)>=total,"This money is committed");
            buyer.inputs=addExact(buyer.inputs,total);
        }
        b.pay(who,estate.key(),total);
        b.send(estate.key(),who,good,units);
        Contracts.income(b,estate.key(),total);
        estate.proceeds=addExact(estate.proceeds,total);
        b.entry(who,"Receiver #"+id+" · received "+units+" "+good+" · paid "+total);
    }
    /** An actual shift can take one input before a public purchase. A live
     * treasury bid or an output fixing still needs to justify the shift. */
    static void supply(Exchange b,Firm buyer,String input,String output,long overhead,LocalLots lots) {
        if(!CorporateControl.resident(b,buyer) || buyer.missed>0 || b.get(buyer.key(),input)>0 ||
                buyer.kind==Trade.VENTURE || buyer.kind==Trade.TRADER) return;
        long budget=b.free(buyer)-overhead;
        if(budget<=0) return;
        for(Firm estate:b.firms.values()) {
            if(!estate.failed) continue;
            var lot=quote(b,estate.id,input);
            if(lot==null || lot.each>budget || lots.bid(output)<=lot.each+overhead ||
                    b.get(TOWN,input)>0 && lots.ask(input)<=lot.each) continue;
            buy(b,buyer.key(),estate.id,input,1);
            return;
        }
    }
}
