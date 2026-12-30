package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** One registered lease at the town's actual trading square. The lease conveys
 * ground rent only. Houses, private locks and chunk upkeep have other owners. */
public final class MarketGround {
    static final int TERM=28, PRICE=8, DIVISOR=10;
    static final String TERMS="One bead per ten of other firms’ settled market sales. No rent without sales. "+
        "Moving or erasing the square suspends rent. No refund or building rights.";
    public record Site(int district,int x,int z) {}
    public record View(int district,int number,long end,long ask,long turnover,long rent,
                       boolean active,boolean owner,boolean pledged) {
        public String asset() { return token(number); }
        public String label() {
            return "Market Ground · District "+district+
                (number==0?" · new lease": " · deed #"+number+" to day "+end)+
                (active?"":" · suspended")+(pledged?" · pledged":"")+(ask>0?" · "+ask+" beads":"");
        }
        public String terms() {
            return label()+"\n"+turnover+" settled in the last seven days here. "+
                (number==0?"Term "+TERM+" days. ":rent+" rent paid under this deed. ")+TERMS;
        }
    }
    /** Public figures omit the survey, beneficial owner, buyer and liens. */
    record Report(boolean active,long end,long turnover,long gross,long rent,long ask) {}
    private Site site,parcel;
    private int number;
    private long end,ask,rent,billed;
    private Map<Long,Long> receipts=new TreeMap<>();
    private Map<Integer,Long> fractions=new TreeMap<>();

    public static boolean asset(String id) { return id.startsWith("ground-"); }
    private static String token(int number) { return "ground-"+number; }
    private String key() { return token(number); }
    private boolean leased() { return parcel!=null; }
    private boolean trading(Exchange b) { return leased() && parcel.equals(site) && b.day<end; }
    private long turnover() { return receipts.values().stream().reduce(0L,Math::addExact); }
    private long price() { return leased()?ask:PRICE; }
    private Deal pledge(Exchange b) {
        if(!leased()) return null;
        for(Deal d:b.deals.values()) if(d.asset().equals(key())) return d;
        return null;
    }
    private String holder(Exchange b) {
        if(!leased()) return "";
        for(var e:b.holdings.entrySet()) if(e.getValue().containsKey(key())) return e.getKey();
        throw new IllegalArgumentException("Missing market deed");
    }
    /** An old price cannot authorize a different district. Repayment, withdrawal
     * of an offer and release of title remain possible while rent is suspended. */
    public void validate(Exchange b,String order,java.util.function.Supplier<Site> survey) {
        String[] a=order.split(" ");
        int op=a[0].equals("manage")?2:0;
        if(a.length<=op+1) return;
        boolean dependent=switch(a[op]) {
            case "buyground","listground" -> true;
            case "offer" -> a.length>op+2 && asset(a[op+2]);
            case "take" -> {
                var d=b.deals.get((int)number(a[op+1]));
                yield d!=null && asset(d.asset());
            }
            default -> false;
        };
        if(dependent) require(site!=null && site.equals(survey.get()),"Market survey changed. Await the next local register.");
    }
    void restore() {
        receipts=new TreeMap<>(receipts);
        fractions=new TreeMap<>(fractions);
    }
    void audit(Exchange b) {
        require(receipts.size()<=7 && receipts.entrySet().stream().allMatch(e->e.getKey()<=b.day &&
            e.getKey()>=b.day-6 && e.getValue()>0),"Invalid market receipts");
        require(fractions.size()<=64 && fractions.entrySet().stream().allMatch(e->b.firms.containsKey(e.getKey()) &&
            e.getValue()>0 && e.getValue()<DIVISOR),"Invalid rent remainder");
        require(ask>=0 && ask<=1_000_000 && billed>=0 && rent>=0 && rent<=billed/DIVISOR &&
            billed-rent*DIVISOR==fractions.values().stream().mapToLong(Long::longValue).sum(),"Invalid ground terms");
        int count=0;
        for(var h:b.holdings.values()) for(var a:h.entrySet()) if(asset(a.getKey())) {
            require(leased() && key().equals(a.getKey()) && a.getValue()==1,"Invalid market title");
            count++;
        }
        require(leased()?count==1 && number>0 && number<b.next && end>0:
            count==0 && number==0 && end==0 && rent==0 && ask==0 && fractions.isEmpty(),"Broken ground register");
        for(Deal d:b.deals.values()) if(asset(d.asset()))
            require(leased() && d.asset().equals(key()) && d.kind()==Kind.MORTGAGE && d.units()==1 &&
                d.end()<end && ask==0 && b.get(lock(d.id()),key())==1,"Missing mortgage title");
    }

    void survey(Exchange b,Site current) {
        if(!Objects.equals(site,current)) receipts.clear();
        site=current;
        receipts.keySet().removeIf(d->d<b.day-6);
    }
    /** After debt service, including when a catch-up jumps over both dates. */
    void expire(Exchange b) {
        if(!leased() || b.day<end) return;
        require(pledge(b)==null,"Outstanding mortgage at lease expiry");
        String beneficiary=holder(b);
        b.change(beneficiary,key(),-1);
        b.entry(beneficiary,"Ground lease #"+number+" expired. Rent paid over the term "+rent+".");
        parcel=null;
        number=0;
        end=ask=rent=billed=0;
        fractions.clear();
    }
    /** Settle only against actual wholesale proceeds, once per seller. The
     * debtor retains rent while title is locked. Default transfers future rent. */
    void sold(Exchange b,Firm seller,long amount) {
        if(site==null || amount<=0) return;
        receipts.merge(b.day,amount,Math::addExact);
        if(!trading(b)) return;
        Deal loan=pledge(b);
        String landlord=loan==null?holder(b):loan.writer();
        if(landlord.equals(seller.key())) return;
        billed=addExact(billed,amount);
        long gross=addExact(amount,fractions.getOrDefault(seller.id,0L));
        long fee=gross/DIVISOR;
        if(gross%DIVISOR==0) fractions.remove(seller.id);
        else fractions.put(seller.id,gross%DIVISOR);
        if(fee==0) return;
        b.pay(seller.key(),landlord,fee);
        expense(b,seller.key(),fee);
        income(b,landlord,fee);
        rent=addExact(rent,fee);
        b.entry(landlord,"Ground lease #"+number+" · rent +"+fee+" on cleared sales.");
        b.entry(seller.key(),"Market ground rent −"+fee+" on cleared sales.");
    }
    Report report(Exchange b) {
        if(!leased() && site==null) return null;
        return new Report(!leased() || trading(b),end,turnover(),billed,rent,price());
    }
    View view(Exchange b,String who) {
        Report r=report(b);
        if(r==null) return null;
        Deal d=pledge(b);
        boolean pledged=d!=null && d.writer().equals(who);
        return new View((leased()?parcel:site).district(),number,end,r.ask,r.turnover,r.rent,r.active,
            pledged || leased() && b.get(who,key())==1,pledged);
    }
    void buy(Exchange b,String who,long expected) {
        long cost=price();
        require(site!=null && (!leased() || trading(b)) && expected==cost && cost>0,"Ground offer changed or suspended");
        String vendor=leased()?holder(b):TOWN;
        require(!vendor.equals(who) && pledge(b)==null,"Title unavailable");
        if(who.startsWith("f")) require(Banking.liquid(b,b.firm(Integer.parseInt(who.substring(1))))>=cost,
            "Operating reserves cannot fund a lease");
        b.pay(who,vendor,cost);
        expense(b,who,cost);
        income(b,vendor,cost);
        if(vendor.startsWith("f")) {
            var firm=b.firms.get(Integer.parseInt(vendor.substring(1)));
            if(firm.failed) firm.proceeds=addExact(firm.proceeds,cost);
        }
        if(!leased()) {
            number=b.serial();
            parcel=site;
            end=addExact(b.day,TERM);
            b.change(who,key(),1);
        } else {
            b.send(vendor,who,key(),1);
            b.entry(vendor,"Sold ground lease #"+number+" for "+cost+".");
            ask=0;
        }
        b.entry(who,"Purchased ground lease #"+number+" for "+cost+" · expires day "+end+".");
    }
    void list(Exchange b,String who,long amount) {
        require(leased() && b.get(who,key())==1,"The lease must be free and yours");
        require(amount==0?ask>0:trading(b) && ask==0,"No matching ground offer");
        ask=amount;
    }
    void secure(Exchange b,Deal d) {
        require(trading(b) && ask==0 && d.asset().equals(key()) && d.kind()==Kind.MORTGAGE &&
            d.units()==1 && d.end()<end,"Pledge one unlisted active title. Debt must end before the lease.");
    }
    boolean accepts(Exchange b,Firm lender,Deal d) {
        if(!trading(b) || !d.asset().equals(key()) || d.end()>=end || rent<2) return false;
        long ceiling=min(PRICE,turnover()/DIVISOR);
        return d.face()<=ceiling*(100-Banking.cushion(lender))/100;
    }
    boolean borrow(Exchange b,Firm f) {
        if(!trading(b) || ask!=0 || end<=b.day+6 || rent<2 || b.get(f.key(),key())!=1) return false;
        long principal=min(4,turnover()/(DIVISOR*2));
        if(principal<2) return false;
        offer(b,f.key(),Kind.MORTGAGE,key(),1,principal,1,6);
        return true;
    }
    void consider(Exchange b,MarketDay.Resident person,int risk) {
        String buyer=person.id();
        if(!Set.of("merchant","trader").contains(person.trade()) || risk<20 || person.mood()<50 || price()==0 ||
            b.cash(buyer)<price()*2 || !attractive(b) || b.get(buyer,key())>0) return;
        buy(b,buyer,price());
    }
    private boolean attractive(Exchange b) {
        if(site==null || leased() && !trading(b)) return false;
        long days=leased()?end-b.day:TERM;
        return min(1_000_000L,turnover()/DIVISOR)*days>=14*price();
    }
    // A resident investor can release title for food. No buyer is promised.
    void distress(Exchange b,String who) {
        if(trading(b) && ask==0 && b.get(who,key())==1)
            ask=max(1,min(PRICE,turnover()/DIVISOR)*(end-b.day)/TERM);
    }
    void consider(Exchange b,Firm buyer) {
        if(buyer.kind!=Trade.TRADER && buyer.kind!=Trade.FUND || !CorporateControl.resident(b,buyer) ||
           buyer.missed>0 || price()==0 || !attractive(b) || b.get(buyer.key(),key())>0 ||
           min(b.free(buyer),Banking.liquid(b,buyer))<price()*3) return;
        String vendor=holder(b);
        if(!vendor.isEmpty() && Banking.control(b,vendor).equals(CorporateControl.officer(b,buyer))) return;
        buy(b,buyer.key(),price());
    }
    void manage(Exchange b) {
        if(!trading(b) || ask!=0 || pledge(b)!=null) return;
        String owner=holder(b);
        if(owner.equals(TOWN)) ask=PRICE;
        else if(owner.startsWith("f")) {
            Firm f=b.firms.get(Integer.parseInt(owner.substring(1)));
            if(f.failed || isBank(b,owner) && (f.id==1 || CorporateControl.resident(b,f))) {
                long reference=min(PRICE,turnover()/DIVISOR);
                ask=max(1,reference*min(end-b.day,14L)/14);
            }
        }
    }
}
