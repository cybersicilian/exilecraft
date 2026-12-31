package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import static java.lang.Math.*;

/** Per contract, in whole beads. The premium covers the entire lot.
 * Profit assumes economically favourable exercise before the deadline. */
public record OptionPayoff(boolean call,boolean writer,long units,long strike,long premium) {
    public OptionPayoff {
        if(units<=0 || units>1_000_000 || strike<=0 || strike>1_000_000 || premium<=0 || premium>1_000_000)
            throw new IllegalArgumentException("Invalid option terms");
    }
    public long net(long price) {
        if(price<0) throw new IllegalArgumentException("Negative scenario price");
        long intrinsic=max(0,call?price-strike:strike-price);
        long buyer=subtractExact(multiplyExact(units,intrinsic),premium);
        return writer?-buyer:buyer;
    }
    public long upper() {
        return max(2*strike,strike+ceilDiv(premium,units)+1);
    }
    public long move(long price,int direction) {
        long next=clamp(price+direction*ceilDiv(upper(),100),0,upper());
        if(price<strike && next>strike || price>strike && next<strike) return strike;
        return next;
    }
    public String point(long price) {
        long value=net(price);
        return "Share "+amount(price)+" · "+(writer?"writer":"buyer")+" net "+(value>0?"+":"")+amount(value);
    }
    public String threshold() {
        long face=strike*units;
        long total=call?face+premium:face-premium;
        if(total<0) return "Premium exceeds put proceeds. Buyer cannot break even.";
        if(total%units==0) return "Break-even "+amount(total/units)+" per share.";
        return "Buyer first profits "+(call?"at or above "+amount(ceilDiv(total,units)):"at or below "+amount(total/units))+" per share.";
    }
    public String delivery() {
        long total=strike*units;
        return call?(writer?"Deliver "+units+" shares for "+amount(total):"Pay "+amount(total)+" for "+units+" shares"):
                (writer?"Pay "+amount(total)+" for "+units+" shares":"Deliver "+units+" shares for "+amount(total));
    }
    public String summary() {
        return threshold()+" "+point(0)+". "+point(upper())+". If exercised, "+delivery().toLowerCase(java.util.Locale.ROOT)+
            ". Excludes changes in the underlying holding. No automatic exercise.";
    }
}
