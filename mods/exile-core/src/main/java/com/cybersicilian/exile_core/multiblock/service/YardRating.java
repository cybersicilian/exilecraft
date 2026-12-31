package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.crafting.GrandAssemblyForm;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile_core.alchemy.GreatCauldron;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle;
import com.cybersicilian.exile_core.crafting.Observatory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A single module's usable contribution, before other equipment or temporary
 * boosts. Every row is evaluated against the same server definitions as the
 * socket it describes. No world, position or installed state is sent to the book. */
public record YardRating(ResourceLocation core, Measure measure, double ceiling,
                         double bare, List<Double> standard, List<Double> graded) {
    static final int MAX_CORES=12;
    private static final ServiceBook.Tier MAX=new ServiceBook.Tier(4,4);

    public enum Measure {
        SPEED, EFFICIENCY, CAPACITY, YIELD, CHAMBERS, BATCH, SIGNAL, DURATION, REACH;

        /** Special consumers convert the module to their own operating units.
         * Their physical limits are independent of the registered core tier. */
        static Measure of(ResourceLocation host,ServiceBook.Module module) {
            return switch(module.upgrade().kind()) {
                case "processing" -> host.equals(GreatCauldron.ID)?BATCH:
                        host.equals(Observatory.ID)?SIGNAL:CHAMBERS;
                case "capacity" -> host.equals(HeartbloodCircle.ID)?DURATION:
                        host.equals(GrandAssemblyForm.ID)?REACH:CAPACITY;
                case "yield" -> YIELD;
                case "speed" -> SPEED;
                case "efficiency" -> EFFICIENCY;
                default -> throw new IllegalArgumentException("Unknown service effect");
            };
        }

        /** The curve stores potential, never extra physical lanes, bottles or redstone.
         * Display the capped primary and its secondary benefit together. */
        double amount(ServiceBook.Module module,ServiceBook.Tier tier) {
            return switch(this) {
                case CHAMBERS -> tier.totalUnits();
                case BATCH -> Math.min(5,tier.totalUnits());
                case SIGNAL -> 5*Math.min(5,tier.totalUnits());
                case DURATION -> Math.min(.75,module.at(tier).effect().capacity());
                default -> amount(module.at(tier).effect());
            };
        }

        double amount(UpgradeEffect effect) {
            return switch(this) {
                case SPEED -> effect.speed();
                case EFFICIENCY -> effect.efficiency();
                case CAPACITY -> effect.capacity();
                case YIELD -> effect.yield();
                case CHAMBERS -> effect.chambers();
                case BATCH -> Math.min(3,effect.chambers());
                case SIGNAL -> Math.min(15,5*effect.chambers());
                case DURATION -> Math.min(.5,effect.capacity());
                case REACH -> Math.clamp(UpgradeStats.of(List.of(effect)).scaled(8)-8,0,8);
            };
        }

        boolean discrete() { return this==CHAMBERS || this==BATCH || this==SIGNAL || this==REACH; }
        private boolean valid(double value) {
            if(!Double.isFinite(value) || value<0 || value==0 && this!=REACH || discrete() && Math.rint(value)!=value)return false;
            return switch(this) {
                case BATCH -> value<=5;
                case CHAMBERS -> value<=8;
                case REACH -> value<=8;
                case SIGNAL -> value<=25 && value%5==0;
                case DURATION -> value<=.75;
                case YIELD -> value<=1;
                case SPEED, EFFICIENCY -> value<=4.25;
                default -> value<=4;
            };
        }

        public String figure(double amount) {
            if(this==CHAMBERS && amount>4)return "+4 / +"+(10*((int)amount-4))+"%";
            if(this==BATCH && amount>3)return "+3 / "+ServiceWork.responseTicks((int)amount)+"t";
            if(this==SIGNAL && amount>15)return "15 / "+ServiceWork.responseTicks((int)amount/5)+"t";
            if(this==DURATION && amount>.5)return "+50% / −"+ServiceWork.channelReduction(amount)+"%";
            if(discrete())return (this==SIGNAL || amount==0?"":"+")+(int)amount;
            var percent=BigDecimal.valueOf(amount).movePointRight(2).setScale(5,RoundingMode.HALF_UP).stripTrailingZeros();
            return (percent.signum()==0?"<0.00001":"+"+percent.toPlainString())+"%";
        }

        public Component title(double amount) {
            String secondary = switch(this) {
                case CHAMBERS -> amount>4 ? "Speed" : "";
                case BATCH -> amount>3 ? "Water Check" : "";
                case SIGNAL -> amount>15 ? "Sky Check" : "";
                case DURATION -> amount>.5 ? "Channel Time" : "";
                default -> "";
            };
            if(secondary.isEmpty())return title();
            return title().copy().append(" / ").append(Component.translatableWithFallback(
                    "exile_core.service.secondary."+name().toLowerCase(Locale.ROOT),secondary));
        }

        public Component title() {
            return Component.translatable("exile_core.service.measure."+name().toLowerCase(Locale.ROOT));
        }
    }

    public YardRating {
        standard=List.copyOf(standard);
        graded=List.copyOf(graded);
        if(core==null || measure==null || standard.isEmpty() || standard.size()>4 || !graded.isEmpty() && graded.size()!=standard.size()
                || !measure.valid(ceiling) || !measure.valid(bare) || bare>ceiling)
            throw new IllegalArgumentException("Invalid core curve");
        double low=bare,high=bare;
        for(int i=0;i<standard.size();i++) {
            double a=standard.get(i),b=graded.isEmpty()?a:graded.get(i);
            if(!measure.valid(a) || !measure.valid(b) || a<low || b<high || b<a || b>ceiling)
                throw new IllegalArgumentException("Invalid course effect");
            low=a;
            high=b;
        }
    }

    public int maximum() { return standard.size()-1; }

    public double at(int count,boolean high) {
        if(count==-1)return bare;
        return (high && !graded.isEmpty()?graded:standard).get(count);
    }
    public boolean capped(int count,boolean high) { return at(count,high)>=ceiling; }
    /** Do not strand an intermediate course on a discrete plateau. */
    public int next(int count,boolean high) {
        double now=at(count,high);
        for(int n=count+1;n<=maximum();n++)if(at(n,high)>now)return n;
        return -1;
    }
    public boolean upgrade(int count) {
        return count>=0 && !graded.isEmpty() && at(count,true)>at(count,false);
    }

    /** Equivalent service modules on a host share a curve for each core.
     * Ambiguous modules get the full drawing but no misleading projection. */
    static List<YardRating> cores(ResourceLocation host,ServiceYards.Plan plan,List<ResourceLocation> caps,
                                  ServiceBook.Table table) {
        var module=table.match(host,caps.getFirst());
        if(module==null || table.tiers().size()>MAX_CORES || caps.stream()
                .map(id->table.match(host,id)).anyMatch(m->m==null || !module.upgrade().equals(m.upgrade())))
            return List.of();
        return table.tiers().keySet().stream()
                .sorted(Comparator.comparingDouble((ResourceLocation id)->table.tier(id).scale())
                        .thenComparingInt(id->table.tier(id).units()).thenComparing(Comparator.naturalOrder()))
                .map(id->forCore(host,id,table.tier(id),module,plan.sections(),false)).toList();
    }

    static YardRating forCore(ResourceLocation host,ResourceLocation core,ServiceBook.Tier tier,
                              ServiceBook.Module module,YardSections rules,boolean boosted) {
        var measure=Measure.of(host,module);
        var plain=new ArrayList<Double>();
        var high=new ArrayList<Double>();
        double bare=measure.amount(module,ServiceLink.effectiveTier(tier,ServiceYards.Installed.NONE,boosted));
        for(int i=0;i<=rules.courses().size();i++) {
            var base=ServiceLink.effectiveTier(tier,rules.result(i,false,null),boosted);
            plain.add(measure.amount(module,base));
            if(!rules.high().isEmpty()) {
                var improved=ServiceLink.effectiveTier(tier,rules.result(i,true,null),boosted);
                high.add(measure.amount(module,improved));
            }
        }
        double top = Math.max(measure.amount(module,MAX), high.isEmpty()?plain.getLast():high.getLast());
        return new YardRating(core,measure,top,bare,plain,high);
    }
}
