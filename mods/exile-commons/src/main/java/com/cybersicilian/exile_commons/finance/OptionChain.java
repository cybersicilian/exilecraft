package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.TradingDesk.*;

/** The complete, already authorised statement for ONE local class. A writer
 * quotes the whole lot. Never rank different quantities by total premium,
 * mix signed deeds with available contracts or guess a missing side. */
public final class OptionChain {
    public static final long ALL=-1;
    public enum View {
        OFFERS("Offers"), MINE("Mine");
        public final String label;
        View(String label) { this.label=label; }
        boolean accepts(Claim c) {
            return this==MINE?c.writer()||c.holder():!c.live()&&!c.writer()&&!c.holder();
        }
    }
    public record Terms(long day,long strike,long units) {
        public String description() { return "Day "+day+" · "+units+" at "+DeskMoney.amount(strike)+" each"; }
    }
    public record Series(Terms terms,List<Claim> calls,List<Claim> puts) {
        public List<Claim> side(boolean call) { return call?calls:puts; }
        public String face(boolean call,boolean readOnly) {
            List<Claim> side=side(call);
            if(side.isEmpty()) return "—";
            Claim first=side.getFirst();
            if(side.size()>1) return first.writer() || first.live()?side.size()+" Deeds ›":
                side.size()+" · From "+DeskMoney.amount(first.premium())+" ›";
            return action(first,readOnly)+" "+DeskMoney.amount(first.premium());
        }
        public String hint(boolean call,boolean readOnly) {
            var side=side(call);
            String title=(call?"Call":"Put")+" · "+terms.description()+" · ";
            if(side.size()==1) return title+action(side.getFirst(),readOnly)+" · "+side.getFirst().terms();
            return title+side.size()+" deeds. Compare total premiums and collateral.";
        }
    }
    private static final Comparator<Terms> ORDER=Comparator.comparingLong(Terms::day)
        .thenComparingLong(Terms::strike).thenComparingLong(Terms::units);
    private static final Comparator<Claim> PREMIUM=Comparator.comparingLong(Claim::premium).thenComparingInt(Claim::id);
    private final List<Series> all;
    private final Map<Long,Integer> counts;
    public OptionChain(Statement s,Stock stock,View view) {
        Map<Terms,List<Claim>> groups=new TreeMap<>(ORDER);
        Map<Long,Integer> dates=new TreeMap<>();
        for(Claim c:s.claims()) {
            if(!c.option() || !stock.asset().equals(c.asset()) || !view.accepts(c) || c.end()<=s.day()) continue;
            Terms terms=new Terms(c.end(),c.strike(),c.units());
            groups.computeIfAbsent(terms,key->new ArrayList<>()).add(c);
            dates.merge(c.end(),1,Integer::sum);
        }
        counts=Collections.unmodifiableMap(dates);
        all=groups.entrySet().stream().map(e->new Series(e.getKey(),side(e.getValue(),true),side(e.getValue(),false))).toList();
    }
    private static List<Claim> side(List<Claim> choices,boolean call) {
        return choices.stream().filter(c->c.kind().equals(call?"CALL":"PUT")).sorted(PREMIUM).toList();
    }
    public static String action(Claim c,boolean readOnly) {
        return readOnly || c.action().isEmpty()?"Terms":c.action();
    }
    public Map<Long,Integer> expiries() { return counts; }
    public List<Series> rows(long expiry) {
        return expiry==ALL?all:all.stream().filter(r->r.terms.day==expiry).toList();
    }
}
