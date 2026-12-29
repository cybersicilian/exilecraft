package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** No party keys, private orders, account names, external locations or arbitrary text cross this boundary. */
final class Gazette {
    record Quote(long issued,long bid,long ask,long depth,List<long[]> tape) {}
    record Filing(int id,Trade kind,long cash,long reserve,long income,long wages,long inputs,long fees,long debt,
                  long dividends,long newsDay,News news,boolean failed,Quote common,Quote preferred,List<List<Object>> terms) {}
    static Quote quote(Exchange b,String a) {
        Order bid=b.best(a,true,""),ask=b.best(a,false,"");
        List<long[]> prints=b.tape.reversed().stream().filter(p->p.asset().equals(a)).limit(7)
                .map(p->new long[]{p.day(),p.price(),p.units(),p.primary()?1:0}).toList();
        return new Quote(b.issued(a),bid==null?0:bid.price(),ask==null?0:ask.price(),ask==null?0:ask.units(),prints);
    }
    static String publish(Exchange b) {
        List<Filing> out=new ArrayList<>();
        for(Firm f:b.firms.values()) {
            List<List<Object>> terms=new ArrayList<>();
            for(var d:b.deals.values()) {
                if(terms.size()>=12) break;
                if(!(d.writer().equals(f.key()) || f.id==1 && d.writer().equals(TOWN) ||
                     !d.writer().startsWith("f") && !d.writer().equals(TOWN) && !d.live() &&
                     d.asset().matches("[cp]"+f.id))) continue;
                terms.add(List.of(d.kind(),d.asset(),d.units(),d.price(),d.fee(),d.end(),d.live()));
            }
            out.add(new Filing(f.id,f.kind,b.cash(f.key()),f.reserve,f.income,f.wages,f.inputs,f.fees,
                    Contracts.due(b,f.key()),f.paid,f.newsDay,f.news,f.failed,quote(b,"c"+f.id),quote(b,"p"+f.id),terms));
        }
        return JSON.toJson(out);
    }
    static List<String> page(Exchange b,String who) {
        List<String> lines=new ArrayList<>();
        lines.add("◆ "+BANK+" · "+SIGN);
        lines.add(b.firms.get(1).director.equals("Vellum")?
            "Vellum: I outlived six crowns. Their arrears are in excellent health.":
            "Tithe: Vellum counts every bead twice. I prefer to collect it twice.");
        b.dispatches.read(b.day,lines);
        lines.add("Free vault · "+b.receipt(who));
        for(Firm f:b.firms.values()) {
            String a="c"+f.id;
            Quote q=quote(b,a);
            if(who.equals(f.director)) lines.add("Director · "+f.key()+" · free assets "+b.receipt(f.key()));
            if(f.id==1) lines.add("Branch reserves "+b.cash(HOARD)+" · deposit claims "+Contracts.due(b,HOARD));
            lines.add("#"+f.id+" "+f.kind+" · "+f.news+" · "+(f.director.equals(who)?"Director · ":"")+
                "cash "+b.cash(f.key())+" / reserve "+f.reserve+" · profit "+f.earnings()+" · debt "+Contracts.due(b,f.key())+
                " · common "+q.issued+"/10 · bid "+(q.bid==0?"—":q.bid)+" / ask "+(q.ask==0?"—":q.ask)+
                " · preferred "+b.issued("p"+f.id)+"/"+b.total("p"+f.id));
        }
        for(Order o:b.orders.values()) if(o.who().equals(who) || o.who().startsWith("f") &&
                b.firms.get(Integer.parseInt(o.who().substring(1))).director.equals(who))
            lines.add("Order "+o.id()+" · "+(o.bid()?"Buy ":"Sell ")+o.units()+" "+o.asset()+" @ "+o.price());
        for(var d:b.deals.values()) {
            boolean mine=who.equals(d.writer())||who.equals(d.holder());
            if(d.live()&&!mine && b.firms.values().stream().noneMatch(f->who.equals(f.director) &&
                    (d.writer().equals(f.key())||d.holder().equals(f.key())))) continue;
            lines.add("Deed "+d.id()+" · "+(d.live()?who.equals(d.writer())?"Written":"Held":"Open")+" "+d.kind()+
                " "+d.units()+" "+d.asset()+" @ "+d.price()+" · fee "+d.fee()+" · day "+d.end()+
                (d.kind()==Contracts.Kind.SHORT&&d.live()?" · margin "+Contracts.margin(b,d):"")+
                (mine?" · custody "+b.holdings.getOrDefault(lock(d.id()),Map.of()):""));
        }
        return lines;
    }
}
