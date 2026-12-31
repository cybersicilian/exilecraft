package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.finance.TradingDesk.Claim;
import java.util.Locale;
import static com.cybersicilian.exile_commons.client.TradingPanel.money;

/** Put the next liability, expiry and actual sale price ahead of descriptive
 * copy. Each action retains its unabbreviated terms in narration and detail. */
final class DeskRows {
    private DeskRows() {}
    static String shortName(String label) {
        return switch(label) {
            case "Bond Sales" -> "Sales";
            case "My Deeds" -> "Deeds";
            case "Positions" -> "Held";
            case "Receipts" -> "Slips";
            default -> label;
        };
    }
    static String deed(Claim d) {
        String type=switch(d.kind()) {
            case "SOVEREIGN" -> "Crown";
            case "SAVINGS" -> "Deposit";
            case "CONVERTIBLE" -> "Convertible";
            case "CALAMITY" -> d.asset().equals("cargo")?"Cargo":"Stores";
            default -> d.kind().charAt(0)+d.kind().substring(1).toLowerCase(Locale.ROOT);
        };
        String end="d"+d.end();
        if(d.margin()>0) return "! "+money(d.margin())+" "+(d.deadline()<0?"now":"by d"+d.deadline())+" · "+type+" "+d.asset();
        if(d.ask()>0) return (d.receiver()?"Estate ":"")+type+" @ "+money(d.ask())+" · "+end;
        if(d.counter()>0) return "Counter · "+money(d.counter())+" + "+money(d.counterFee())+" · "+end;
        if(d.kind().equals("POLICY") && !d.evidence().isEmpty()) return "! Claim · "+end+" · "+d.evidence();
        String asset=d.asset().equals("beads") || d.kind().equals("CALAMITY")?"":d.asset()+" ";
        return (d.directed()?"◆ ":"")+type+" "+end+" · "+asset+d.units()+" @ "+money(d.strike())+" + "+money(d.premium());
    }
}
