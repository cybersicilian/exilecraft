package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.*;
import static com.cybersicilian.exile_commons.economy.trade.TownTrade.*;

/** A convoy clears its invoices before unloading. Price discovery and the
 * amount bought cannot depend on whether the master will make port. */
public final class SeaPassage {
    private SeaPassage() {}
    private static boolean lost(long day,long seed,UUID from,UUID to) {
        long voyage=seed ^ Long.rotateLeft(from.getMostSignificantBits(),19) ^ to.getLeastSignificantBits();
        return new SplittableRandom(voyage+day*0x9e3779b97f4a7c15L).nextInt(12)==0;
    }
    public static List<Shipment> haul(Transport.Link link,Stall a,Stall b,CommodityRegistry goods,
                                      Law law,long day,long seed,boolean thunder) {
        List<Shipment> manifest=TownTrade.haul(link,a,b,goods,law);
        if(!link.sea || !link.surveyed || day<0 || manifest.isEmpty()) return manifest;
        var result=new ArrayList<Shipment>();
        for(var line:manifest) {
            var destination=line.to().equals(a.id())?a.market():b.market();
            // One vessel per direction, shared by every commodity on the same manifest.
            boolean wreck=thunder && lost(day,seed,line.from(),line.to()) && line.received()>0 &&
                    destination.stock(line.commodity())+1e-8>=line.received();
            if(wreck) destination.addStock(line.commodity(),-line.received());
            result.add(new Shipment(line.from(),line.to(),line.commodity(),line.units(),wreck?0:line.received(),
                    line.paid(),line.owed(),line.toll(),true,wreck));
        }
        return result;
    }
}
