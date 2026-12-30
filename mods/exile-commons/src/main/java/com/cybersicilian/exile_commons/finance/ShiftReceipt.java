package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;

/**
 * Last paid ordinary day shift. This is a flow, never extra stock, a new
 * payment or a promise of freight. Goods sold may include carried output.
 * Keep counterparties, actual account balances and stock levels off the tape.
 */
public record ShiftReceipt(long day,long lots,long bought,long inputs,long wages,
                           long sold,long gross,long rent) {
    static boolean covered(Trade kind) {
        return switch(kind) {
            case FACTORY,WORKSHOP,SHOP,TRADER -> true;
            default -> false;
        };
    }

    static void file(Exchange b,Firm f,long cash,long lots,LocalLots.Lot purchase,long wages,
                     long sold,long gross,long rent,int desk,long premium) {
        var r=new ShiftReceipt(b.day,lots,purchase.units(),purchase.value(),wages,sold,gross,rent);
        require(addExact(cash,r.net())==b.cash(f.key()),"Unbalanced shift");
        f.batch=r;
        b.entry(f.key(),r.flow(f.kind)+" · "+amount(wages)+" wages"+
            (premium>0?" incl. "+amount(premium)+" hiring premium":"")+" · "+amount(lots)+" clearing #"+desk+
            (rent>0?" · "+amount(rent)+" rent":"")+" · cash "+amount(cash)+" → "+amount(b.cash(f.key())));
    }

    static void audit(Exchange b,Firm f) {
        var r=f.batch;
        if(r==null) return; // Older saves and firms which have yet to hire.
        require(covered(f.kind) && r.day>=0 && r.day<=b.day && r.day==f.lastRun &&
            r.lots>0 && r.lots<=11 && r.bought>=0 && r.bought<=r.lots &&
            r.inputs>=r.bought && r.inputs<=f.inputs && (r.bought>0 || r.inputs==0) &&
            r.wages>=r.lots && r.wages<=14*r.lots && r.wages<=f.wages &&
            r.sold>=0 && r.sold<=100 && r.gross>=r.sold && r.gross<=f.income &&
            (r.sold>0 || r.gross==0) && r.rent>=0 && r.rent<=ceilDiv(r.gross,10L) &&
            r.rent<=f.fees-r.lots,"Invalid shift receipt");
    }

    public long net() {
        return subtractExact(subtractExact(gross,rent),addExact(inputs,addExact(wages,lots)));
    }
    public String flow(Trade kind) {
        String output=lots==1 && kind==Trade.FACTORY?"ingot":lots==1 && Founders.output(kind).equals("meals")?"meal":Founders.output(kind);
        return lots+" "+InstitutionalOrders.input(kind)+" → "+lots+" "+output+
            " · bought "+bought+" for "+amount(inputs)+" · sold "+sold+" for "+amount(gross);
    }
    public String detail(Trade kind) {
        return "Day "+day+" · "+flow(kind)+"\nWages "+amount(wages)+" · clearing "+amount(lots)+
            " · ground rent "+amount(rent)+"\nCash change "+(net()>0?"+":"")+amount(net())+
            "\nOne paid day shift. Carried inputs were paid for earlier. Sales can include stored goods."+
            " A sale to the town does not prove a shipment.";
    }
}
