package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.function.Function;
import static java.lang.Math.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Base.*;

/** Read the actual world each time, never write the floor's advantages into an item or a spell. */
public final class RuneMaterials {
    private RuneMaterials(){}
    public enum Base {
        STONE("Stone",""), BLACKSTONE("Blackstone","Permanence"), COPPER("Copper","Haste"),
        IRON("Iron","Equilibrium"), GOLD("Gold","Conservation"), LAPIS("Lapis","Insight"),
        AMETHYST("Amethyst","Harmony"), EMERALD("Emerald","Abundance");
        public final String name,circle;
        Base(String name,String circle){this.name=name;this.circle=circle;}
    }
    // Resolve before taking votes or comparing segments. Optional packages are never class-loaded.
    public static Base identity(String id){
        if(id==null)return STONE;
        return switch(id){
            case "minecraft:blackstone","minecraft:polished_blackstone","botania:livingrock" -> BLACKSTONE;
            case "minecraft:copper_block","minecraft:exposed_copper","minecraft:weathered_copper",
                 "minecraft:oxidized_copper","minecraft:waxed_copper_block","minecraft:waxed_exposed_copper",
                 "minecraft:waxed_weathered_copper","minecraft:waxed_oxidized_copper","tconstruct:cobalt_block" -> COPPER;
            case "minecraft:iron_block","create:andesite_alloy_block" -> IRON;
            case "minecraft:gold_block","create:brass_block" -> GOLD;
            case "minecraft:lapis_block","ae2:fluix_block" -> LAPIS;
            case "minecraft:amethyst_block","botania:manasteel_block","ars_nouveau:source_gem_block" -> AMETHYST;
            case "minecraft:emerald_block","botania:livingwood" -> EMERALD;
            default -> STONE;
        };
    }
    public record Ring(Base base,int quarter) {
        public Ring {
            if(base==null || base==STONE || quarter<2 || quarter>4)throw new IllegalArgumentException();
        }
        public int percent(){return quarter*25;}
    }
    public record Surface(Base local,Map<Integer,Base> links,List<Ring> circles) {
        public static final Surface PLAIN=new Surface(STONE,Map.of(),List.of());
        public Surface {
            Objects.requireNonNull(local);
            links=Map.copyOf(links);
            for(int side:links.keySet())if(side<0 || side>3)throw new IllegalArgumentException();
            var best=new EnumMap<Base,Ring>(Base.class);
            for(var r:circles)best.merge(r.base,r,(a,b)->a.quarter>=b.quarter?a:b);
            circles=best.values().stream().sorted(Comparator.comparingInt(Ring::quarter)
                    .reversed().thenComparing(Ring::base)).limit(2).toList();
        }
        public Base along(int side){return links.getOrDefault(side,STONE);}
        private int solo(Base b,int effect){return local==b?effect:0;}
        private int link(Base b,int effect){return links.containsValue(b)?effect:0;}
        public int circle(Base b,int full){
            for(var r:circles)if(r.base==b)return (full*r.quarter+2)/4;
            return 0;
        }
        /** Hundredths of a listening tick. Never reset partial debt when the floor changes. */
        public int upkeep(){return 100-solo(BLACKSTONE,15)-link(BLACKSTONE,10)-circle(BLACKSTONE,20);}
        /** Direction-specific, even when a fork has just one matching exit. */
        public int delay(int side){
            int ticks=8-solo(COPPER,2)-(along(side)==COPPER?1:0);
            return max(3,round(ticks*(100-circle(COPPER,20))/100f));
        }
        /** Queue permits are local. The global frame budget, recursion and hop limits still apply. */
        public int queue(int side){
            return 8+solo(IRON,4)+(along(side)==IRON?2:0)+circle(IRON,4);
        }
        public int payPercent(boolean restorative){
            return 100-solo(GOLD,10)-link(GOLD,5)-circle(GOLD,15)
                    -(restorative?solo(EMERALD,20)+link(EMERALD,10):0);
        }
        public int charge(int nativeCost,boolean restorative){
            return nativeCost<=0?0:(int)(((long)nativeCost*payPercent(restorative)+99)/100);
        }
        /** Native mana the sentry may hold temporarily for an already-funded discounted cast. */
        public int allowance(int reserve,boolean restorative){
            return clamp((long)reserve*100/payPercent(restorative),0,Integer.MAX_VALUE);
        }
        public double range(int base){
            return min(16,base*(100+solo(LAPIS,25)+link(LAPIS,25)+circle(LAPIS,25))/100d);
        }
        /** Maximum whole units through this inlet in one second. No free energy. */
        public int intake(){return 20+solo(AMETHYST,4)+link(AMETHYST,4)+circle(AMETHYST,8);}
        /** After an actual harvest, accelerate the replant. Never mint a drop or call Harvest twice. */
        public int growth(){return circle(EMERALD,100);}
    }
    private static final Cell ZERO=new Cell(0,0);
    /** The path is the maximal straight run of trace-only Relay cells, exclusive of glyphs.
     * Both endpoints must be present and the entire directed run must agree. A short seam has no
     * substrate of its own. A mixed path carries events without a material bonus. */
    public static Map<Integer,Base> links(Tile here,Function<Cell,Tile> tiles,Function<Cell,Base> material){
        if(!here.rune() || here.kind()==Kind.SPAN)return Map.of();
        var found=new HashMap<Integer,Base>();
        for(int side=0;side<4;side++){
            Cell at=ZERO.next(side);
            Tile first=tiles.apply(at);
            if(first.kind()!=Kind.SPAN)continue;
            boolean outbound=first.emits(side);
            int flow=outbound?side:side^2;
            if(!first.emits(flow) || outbound && !here.emits(side))continue;
            Base path=material.apply(at);
            for(int step=1;step<NETWORK_LIMIT;step++){
                at=at.next(side);
                var next=tiles.apply(at);
                if(next.kind()!=Kind.SPAN){
                    if(next.rune() && (outbound || next.emits(flow)))found.put(side,path);
                    break;
                }
                if(!next.emits(flow))break;
                if(path!=material.apply(at))path=STONE;
            }
        }
        return Map.copyOf(found);
    }
    /** Count each tile hit by either complete stroke once, including seams, corners and crossing tiles.
     * The little points outside the ring and the enclosed disk need clearance but do not vote. */
    public static Set<Cell> perimeter(Orbit ring){
        if(!ring.drawable())return Set.of();
        Set<Cell> points=new LinkedHashSet<>();
        double bound=ring.extent()+.5;
        for(int x=(int)ceil(ring.x()-bound);x<=ring.x()+bound;x++)
            for(int z=(int)ceil(ring.z()-bound);z<=ring.z()+bound;z++){
                double dx=abs(x-ring.x()),dz=abs(z-ring.z());
                double near=hypot(max(0,dx-.5),max(0,dz-.5)),far=hypot(dx+.5,dz+.5);
                if(touches(near,far,ring.radius(),RuneBands.INNER_WIDTH)
                        || touches(near,far,ring.radius()+RuneBands.STEP,RuneBands.OUTER_WIDTH))
                    points.add(new Cell(x,z));
            }
        return Collections.unmodifiableSet(points);
    }
    private static boolean touches(double near,double far,double radius,double width){
        return near<=radius+width/2 && far>=radius-width/2;
    }
    public static Optional<Ring> dominant(Collection<Base> votes){
        var counts=new int[Base.values().length];
        for(var b:votes)counts[b.ordinal()]++;
        int n=votes.size(),hits=0;
        Base winner=STONE;
        // Plain stone dilutes, but never awards an effect. An exact 50/50 color tie follows the listed order.
        for(var b:Base.values())if(b!=STONE && counts[b.ordinal()]>hits){
            hits=counts[b.ordinal()];winner=b;
        }
        if(hits==0 || 2*hits<n)return Optional.empty();
        return Optional.of(new Ring(winner,hits==n?4:4*hits>=3*n?3:2));
    }
    public static Optional<Ring> attune(Orbit ring,Function<Cell,Base> rim){
        return dominant(perimeter(ring).stream().map(rim).toList());
    }
    public static Surface resolve(Board board,Function<Cell,Base> material,Function<Cell,Base> rim,List<Orbit> circles){
        Tile here=board.tile(ZERO);
        // A straight Relay is the path itself. Its base cannot earn both a local and a path bonus.
        var base=here.kind()==Kind.SPAN?STONE:material.apply(ZERO);
        var bonuses=new ArrayList<Ring>();
        for(var ring:circles){
            if(!ring.drawable() || hypot(ring.x(),ring.z())>ring.radius())continue;
            attune(ring,rim).ifPresent(bonuses::add);
        }
        var paths=links(here,board::tile,material);
        if(base==STONE && paths.isEmpty() && bonuses.isEmpty())return Surface.PLAIN;
        return new Surface(base,paths,bonuses);
    }
}
