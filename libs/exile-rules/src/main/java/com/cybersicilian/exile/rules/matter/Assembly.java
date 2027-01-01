package com.cybersicilian.exile.rules.matter;

import java.util.*;
import java.util.function.Function;

/** Fixed recipe inputs give a lower bound on material coverage. Slot count is a design weight, never a mass. */
public record Assembly(int slots,Map<String,Integer> fixed) {
    public Assembly {
        fixed=Collections.unmodifiableSortedMap(new TreeMap<>(fixed));
        if (slots<1 || slots>36 || fixed.values().stream().anyMatch(n->n<1 || n>slots)
                || fixed.values().stream().mapToLong(Integer::longValue).sum()>slots)
            throw new IllegalArgumentException("Invalid material bill");
    }

    /** The effects of a missing component are neutral. No aggregate can answer a specialist role query. */
    public record Response(double coverage,double insulation,double resilience,double pores,double mass) {
        public static final Response UNKNOWN=new Response(0,0,0,0,0);
        public double casingLoss() { return Math.clamp(.5*coverage-insulation,-.5,.5); }
        public double shockMargin() { return Math.clamp(resilience-.5*coverage,-.5,.5); }
        public double friction() { return Math.clamp(.5*coverage-resilience+pores*.25,-.5,.5); }
    }

    public Response evaluate(Function<String,Optional<Material>> resolve) {
        int covered=0;
        double insulation=0, resilience=0, pores=0, mass=0;
        for (var e:fixed.entrySet()) {
            var part=resolve.apply(e.getKey());
            if (part.isEmpty()) continue;
            Material m=part.get();
            double weight=(double)e.getValue()/slots;
            covered+=e.getValue();
            insulation+=m.insulation()*weight;
            resilience+=m.resilience()*weight;
            pores+=m.sorption()*weight;
            mass+=m.mass()*weight;
        }
        return new Response((double)covered/slots,insulation,resilience,pores,mass);
    }
}
