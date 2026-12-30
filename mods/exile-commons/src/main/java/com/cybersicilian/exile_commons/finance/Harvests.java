package com.cybersicilian.exile_commons.finance;

import java.util.*;

/** Observations only. A district job already placed its drops in the world.
 * Compare the same product and source on consecutive dates. In particular,
 * switching between a physical district and a daily simulation is not a loss. */
public final class Harvests {
    public static final List<String> CROPS=List.of("grain","produce");
    private record Receipt(long day,double amount,boolean physical) {}
    private Map<String,Receipt> prior=new TreeMap<>();
    private Map<Long,Map<String,Long>> field=new TreeMap<>();
    void restore() {
        prior=new TreeMap<>(prior);
        field=new TreeMap<>(field);
        field.replaceAll((day,counts)->new TreeMap<>(counts));
    }
    public boolean gathered(long day,String crop,long units) {
        if(day<0 || !CROPS.contains(crop) || units<1 || units>1_000_000) return false;
        field.computeIfAbsent(day,n->new TreeMap<>()).merge(crop,units,Math::addExact);
        while(field.size()>3) field.remove(Collections.min(field.keySet()));
        return true;
    }
    void close(Exchange b,Map<String,Double> produced) {
        long day=b.day;
        var weighed=field.getOrDefault(day-1,Map.of());
        for(String crop:CROPS) {
            boolean physical=weighed.containsKey(crop);
            // Simultaneous production from distinct sources cannot be compared
            // to a single-source day. A missing weigh-in is not a zero.
            if(physical && produced.getOrDefault(crop,0.0)>0) continue;
            if(!physical && !produced.containsKey(crop)) continue;
            double amount=physical?weighed.get(crop).doubleValue():produced.get(crop);
            if(!Double.isFinite(amount) || amount<0) continue;
            Receipt last=prior.get(crop);
            if(last!=null && last.day>=day) continue;
            prior.put(crop,new Receipt(day,amount,physical));
            if(last!=null && last.day==day-1 && last.physical==physical &&
                    last.amount>=2 && amount<=last.amount/2)
                Perils.record(b,crop.equals("grain")?Perils.Cause.GRAIN:Perils.Cause.CROP,day,0);
        }
        field.keySet().removeIf(d->d<day);
    }
}
