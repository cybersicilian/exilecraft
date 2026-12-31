package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.net.StampNetwork.Pin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/** Update only footprints already supplied by the local survey. A page of bills is not a new survey. */
final class VisibleSites {
    private VisibleSites() {}
    static List<Pin> reconcile(UUID town,List<Pin> known,BuildNetwork.Works orders) {
        if (!orders.town() || !orders.townId().equals(town) || known.isEmpty()) return known;
        boolean complete=orders.first()==0 && orders.total()==orders.rows().size();
        var current=new HashMap<String,BuildNetwork.Row>();
        for (var row:orders.rows()) current.put(row.site().key(),row);
        var result=new ArrayList<Pin>();
        for (var pin:known) {
            var row=current.get(pin.site());
            if (row==null) {
                if (!complete) result.add(pin);
                continue;
            }
            if (!pin.blueprint().equals(row.blueprint()) || !pin.origin().equals(row.site().origin())) continue;
            var mode=row.site().mode();
            result.add(mode==pin.mode()?pin:new Pin(pin.site(),pin.blueprint(),pin.origin(),pin.width(),pin.depth(),mode));
        }
        return result.equals(known)?known:List.copyOf(result);
    }
}
