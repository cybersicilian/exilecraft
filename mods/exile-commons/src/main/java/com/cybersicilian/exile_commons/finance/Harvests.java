package com.cybersicilian.exile_commons.finance;

import java.util.*;

/** Gross production is evidence, never a second delivery. Compare two complete
 * dates from the same source. An absent weigh-in is not a zero harvest. */
public final class Harvests {
    public static final List<String> CROPS=List.of("grain","produce");
    private static final long LIMIT=1_000_000_000L;

    // Keep physical for old books. A pre-Annal receipt defaults to simulated=false.
    private record Receipt(long day,double amount,boolean physical,boolean simulated) {}
    enum Source { TOWN, FIELD, ANNAL }
    record Comparison(Source source,long observed,double before,double after) {
        String text() {
            String origin=switch(source) {
                case TOWN -> "Town tally";
                case FIELD -> "District scales";
                case ANNAL -> "Annal return";
            };
            return origin+" · days "+(observed-1)+"–"+observed+" · "+units(before)+" → "+units(after)+" units";
        }
        private static String units(double n) {
            return java.math.BigDecimal.valueOf(n).setScale(3,java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
        }
    }
    private Map<String,Receipt> prior=new TreeMap<>();
    private Map<Long,Map<String,Long>> field=new TreeMap<>();
    private Map<Long,Map<String,Double>> delayed=new TreeMap<>();
    void restore() {
        prior=new TreeMap<>(prior);
        field=new TreeMap<>(field);
        field.replaceAll((day,counts)->new TreeMap<>(counts));
        delayed=new TreeMap<>(delayed);
        delayed.replaceAll((day,counts)->new TreeMap<>(counts));
    }
    public boolean gathered(long day,String crop,long units) {
        if(day<0 || !CROPS.contains(crop) || units<1 || units>1_000_000) return false;
        field.computeIfAbsent(day,n->new TreeMap<>()).merge(crop,units,Math::addExact);
        while(field.size()>3) field.remove(Collections.min(field.keySet()));
        return true;
    }

    /** Annal sends the last completed production day at every checkpoint.
     * Its first possible arrival is just after the following close. File it
     * at the next close, never retroactively or more than once. */
    public boolean receive(long closed,long measured,Map<String,Double> made) {
        if(measured<0 || measured>Long.MAX_VALUE-2 || measured+2<=closed ||
                delayed.containsKey(measured) || made.isEmpty() || made.size()>CROPS.size()) return false;
        for(var e:made.entrySet()) if(!CROPS.contains(e.getKey()) || !valid(e.getValue())) return false;
        delayed.put(measured,new TreeMap<>(made));
        while(delayed.size()>2) delayed.remove(Collections.min(delayed.keySet()));
        return true;
    }
    private static boolean valid(Double n) { return n!=null && n>=0 && n<=LIMIT; }

    void close(Exchange b,Map<String,Double> produced) {
        long day=b.day;
        var weighed=field.getOrDefault(day-1,Map.of());
        var returns=delayed.getOrDefault(day-2,Map.of());
        for(String crop:CROPS) {
            boolean physical=weighed.containsKey(crop);
            boolean local=produced.containsKey(crop);
            Receipt last=prior.get(crop);
            if(last!=null && last.day>=day) continue;
            if(physical && produced.getOrDefault(crop,0.0)>0) continue;
            boolean simulated=!physical && !local;
            if(simulated && !returns.containsKey(crop)) continue;
            // The previous close weighed this same district day in person.
            if(simulated && last!=null && last.day==day-1 && last.physical) continue;
            double amount=physical?weighed.get(crop).doubleValue():simulated?returns.get(crop):produced.get(crop);
            if(!valid(amount)) continue;
            prior.put(crop,new Receipt(day,amount,physical,simulated));
            if(last==null || last.day!=day-1 || last.physical!=physical || last.simulated!=simulated ||
                    !valid(last.amount) || last.amount<2 || amount>last.amount/2) continue;
            Source source=physical?Source.FIELD:simulated?Source.ANNAL:Source.TOWN;
            long observed=day-(physical?1:simulated?2:0);
            if(observed>=1) Perils.harvest(b,crop,new Comparison(source,observed,last.amount,amount));
        }
        field.keySet().removeIf(d->d<day);
        delayed.keySet().removeIf(d->d<=day-2);
    }
}
