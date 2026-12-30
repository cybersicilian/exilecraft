package com.cybersicilian.exile_commons.finance;

import java.util.*;
import java.util.function.Predicate;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** An elected officer manages an equity account. A company it controls signs
 * its own contracts. The house cannot pledge the members or assume debt. */
public final class HouseBooks {
    public static final String NOTICE="House equity only. On disband, open share orders cancel and the town inherits this vault and its shares. The house Ledger stays separate.";
    private static final Set<String> EQUITY=Set.of("deposit","withdraw","found","buy","sell","cancel",
            "elect","dividend","retain","expand","halt","merge","manage");
    private Set<UUID> mandates=new TreeSet<>();
    void restore() { mandates=new TreeSet<>(mandates); }
    public static String key(UUID id) { return "h"+id; }
    static boolean house(String who) { return who.length()==37 && who.charAt(0)=='h'; }
    static boolean records(String who) { return who.startsWith("p") || who.startsWith("f") || house(who); }
    void authorize(String who,String op) {
        if(!house(who)) return;
        require(EQUITY.contains(op),"Open a managed charter for contracts. The house holds cash and shares.");
        UUID id=UUID.fromString(who.substring(1));
        require(mandates.contains(id) || op.equals("deposit") && mandates.size()<256,"Fund this house from its own Ledger first");
        mandates.add(id);
    }
    /** Called only on an authoritative local town close. Existing shared
     * Ledger balances remain under the normal Company rules. */
    public void reconcile(Exchange b,Predicate<UUID> registered) {
        for(UUID id:List.copyOf(mandates)) {
            String office=key(id);
            if(!registered.test(id)) {
                for(Order o:List.copyOf(b.orders.values())) if(office.equals(o.who())) b.cancel(office,o.id());
                b.inherit(office,TOWN);
                mandates.remove(id);
            } else if(!b.hasEstate(office)) mandates.remove(id);
        }
    }
}
