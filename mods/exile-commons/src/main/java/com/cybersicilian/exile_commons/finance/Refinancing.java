package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/**
 * Bridge a near deposit with an ordinary, unsecured bond. A branch receivable
 * can justify asking for time. Only the successful issue adds spendable beads.
 */
public final class Refinancing {
    private Refinancing() {}
    public record Need(long draw,long withdrawal,long collection,long end) {
        public String label() { return "Deposit gap "+amount(draw)+" · day "+withdrawal; }
        String terms() {
            return label()+". Branch payment expected day "+collection+". Seek "+amount(draw)+
                " now. Repay "+amount((draw+1))+" by day "+end+" even if the road shuts or the borrower fails.";
        }
    }
    record Bill(int serial,Need need) {}
    static Need opportunity(Exchange b,Firm bank) {
        if(bank==null || !bank(bank.kind) || bank.failed || bank.missed>0 || bank.bill!=null ||
                b.perils.unrest(b.day) || b.deals.size()>=230 || b.estates.due(bank.id)>0) return null;
        return shortfall(b,bank);
    }
    private static Need shortfall(Exchange b,Firm bank) {
        var loan=b.branches.report(bank.id);
        if(loan==null || loan.impaired() || loan.collected()>0 || loan.due()<=b.day+1 ||
                loan.due()>b.day+12 || loan.promised()-loan.principal()<=1) return null;
        long cash=b.cash(bank.key()), deposits=0, first=Long.MAX_VALUE;
        for(var d:b.deals.values()) {
            if(!d.writer().equals(bank.key())) continue;
            if(d.kind()==Kind.BOND && !matches(bank,d)) return null;
            if(d.live() && d.kind()==Kind.SAVINGS && d.end()<=b.day+3 && d.end()<loan.due()) {
                first=min(first,d.end());
                deposits=addExact(deposits,d.balance());
            }
        }
        long gap=deposits-cash;
        if(first<=b.day || gap<2 || gap>10 || gap+1>loan.promised()) return null;
        // Even success must cover every commitment and leave the reserve.
        if(addExact(cash,loan.promised())<addExact(due(b,bank.key()),bank.reserve+1)) return null;
        return new Need(gap,first,loan.due(),loan.due()+2);
    }
    static boolean matches(Firm issuer,Deal d) {
        return issuer!=null && issuer.bill!=null && issuer.bill.serial()==d.id();
    }
    static Firm issuer(Exchange b,Deal d) {
        if(d.kind()!=Kind.BOND || !d.writer().startsWith("f")) return null;
        var bank=b.firms.get(Integer.parseInt(d.writer().substring(1)));
        return matches(bank,d)?bank:null;
    }
    static void issue(Exchange b,Firm bank) {
        var need=opportunity(b,bank);
        require(need!=null,"No qualifying deposit gap");
        int serial=b.next;
        offer(b,bank.key(),Kind.BOND,CASH,1,need.draw(),1,need.end()-b.day);
        bank.bill=new Bill(serial,need);
        b.entry(bank.key(),"Bridge bond #"+serial+" · "+need.terms());
    }
    static boolean current(Exchange b,Firm bank) {
        return !bank.failed && bank.missed==0 && bank.bill!=null &&
            !b.perils.unrest(b.day) && bank.bill.need().equals(shortfall(b,bank));
    }
    static void review(Exchange b,Firm bank,boolean open) {
        if(!bank(bank.kind) || bank.failed) return;
        if(bank.bill!=null) {
            var d=b.deals.get(bank.bill.serial());
            if(!d.live() && !current(b,bank)) {
                b.entry(bank.key(),"Bridge #"+d.id()+" withdrawn · funding needs changed.");
                finish(b,d);
            }
        }
        if(open && (bank.id==1 || CorporateControl.resident(b,bank)) && opportunity(b,bank)!=null)
            issue(b,bank);
    }
    /** Protect the actual deposits while the borrowing proceeds are in the till. */
    static long protect(Exchange b,Firm bank) {
        if(bank.bill==null || !b.deals.get(bank.bill.serial()).live()) return 0;
        long keep=0;
        for(var d:b.deals.values()) if(d.writer().equals(bank.key()) && d.live() &&
            d.kind()==Kind.SAVINGS && d.end()<bank.bill.need().collection()) keep=addExact(keep,d.balance());
        return keep;
    }
    static boolean willing(Exchange b,Firm lender) {
        return Banking.cushion(lender)<=40 && lender.missed==0 && !b.perils.unrest(b.day);
    }
    /** Publish the link only if both sides are still disclosed at this
     * counter. No issue number, creditor, deposit detail or destination. */
    static long[] publicTerms(Exchange b,Firm bank,int included) {
        if(bank.bill==null || bank.bill.serial()!=included || bank.failed) return null;
        var advance=b.branches.report(bank.id);
        if(advance==null || advance.due()!=bank.bill.need().collection()) return null;
        var deed=b.deals.get(included);
        return new long[]{deed.face(),deed.live()?1:0};
    }
    static void audit(Exchange b,Firm bank) {
        if(bank.bill==null) return;
        var d=b.deals.get(bank.bill.serial());
        var gap=bank.bill.need();
        require(bank(bank.kind) && d!=null && issuer(b,d)==bank && gap!=null &&
            gap.draw()>=2 && gap.draw()<=10 && d.face()==gap.draw() && d.fee()==1 &&
            d.end()==gap.end() && gap.withdrawal()>d.opened() && gap.withdrawal()<gap.collection() &&
            gap.end()==gap.collection()+2,"Inconsistent bridge bond");
    }
}
