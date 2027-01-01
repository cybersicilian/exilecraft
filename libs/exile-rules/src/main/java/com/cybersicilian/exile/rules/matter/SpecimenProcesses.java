package com.cybersicilian.exile.rules.matter;

import java.util.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;

/** Only established transformations of a closed sample. No bulk extraction, inferred
 * recipes, byproducts or changes of grade. The machine owns time, power and inventory. */
public final class SpecimenProcesses {
    private SpecimenProcesses() {}
    public enum Station { MILL, HEARTH, CUPEL, PRESS, TUB, RETORT, CELL, FOUNDRY, SINTER }
    public record Conditions(int heat,boolean water,boolean powered) {
        public static final Conditions COLD=new Conditions(0,false,false);
        public Conditions { if (heat<0 || heat>10000) throw new IllegalArgumentException(); }
    }
    public record Plan(Product output,Change step,boolean spendsWater,boolean spendsPulse) {}

    public static Optional<Plan> plan(Product input,Station station,Conditions env) {
        boolean hot=env.heat>0;
        Change step=switch(station) {
            case MILL -> Change.GRIND;
            case HEARTH, FOUNDRY -> Change.MELT;
            case CUPEL -> hot?Change.MELT:Change.CAST;
            case PRESS -> Change.CAST;
            case TUB -> Change.DISSOLVE;
            case RETORT -> hot?Change.EVAPORATE:Change.CONDENSE;
            case CELL -> Change.EVAPORATE;
            case SINTER -> Change.CAST;
        };
        if (station==Station.SINTER) {
            if (!env.powered || input.phase()!=Phase.POWDER || env.heat<1700) return Optional.empty();
            return input.change(Change.MELT,true,true,false).flatMap(melt->melt.change(Change.CAST,false,true,false))
                    .map(out->new Plan(out,step,false,false));
        }
        if (station==Station.CELL && (!env.powered || input.phase()!=Phase.SOLUTION)) return Optional.empty();
        if (step==Change.MELT && input.form()==Material.Form.REFRACTORY && env.heat<1700) return Optional.empty();
        return input.change(step,hot || station==Station.CELL,true,env.water)
                .map(out->new Plan(out,step,step==Change.DISSOLVE,station==Station.CELL));
    }
}
