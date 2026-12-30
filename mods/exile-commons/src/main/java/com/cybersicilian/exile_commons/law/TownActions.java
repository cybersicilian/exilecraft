package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile_commons.economy.MarketBuyer;
import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.law.fence.FenceSale;
import com.cybersicilian.exile_commons.law.watch.WatchData;
import com.cybersicilian.exile_commons.town.*;
import com.cybersicilian.exile_commons.world.*;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.skills.FieldSociety;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

final class TownActions implements FieldSociety.Town {
    static void init() { FieldSociety.host=new TownActions(); }
    static SettlementData.Town here(ServerPlayer p) {
        return SettlementData.get(p.server).townAt(p.serverLevel(),p.blockPosition()).orElse(null);
    }
    static Townsperson person(ServerPlayer p,Mob m) {
        var town=here(p);
        return town==null || m==null?null:town.settlement.person(m.getUUID()).orElse(null);
    }
    static Townsperson other(ServerPlayer p,Mob m) {
        var town=here(p);
        if(town==null) return null;
        for(var t:town.settlement.people) if(!t.id.equals(m.getUUID()) && p.serverLevel().getEntity(t.id) instanceof Mob n && n.distanceTo(m)<8) return t;
        return null;
    }
    @Override public String story(ServerPlayer p,Mob m,String topic) {
        if(topic.equals("sentence")) return WatchData.get(p.server).sentence(Characters.id(p)).map(s->s.secondsLeft()+" s").orElse("");
        var town=here(p);
        if(town==null) return "";
        var resident=person(p,m);
        var s=town.settlement;
        return switch(topic) {
            case "founder" -> {
                var founder=s.people.stream().filter(t->t.founder).findFirst().orElse(null);
                var player=town.charteredBy==null?null:Characters.awake(p.server,town.charteredBy);
                var elder=founder==null?null:p.serverLevel().getEntity(founder.id);
                yield s.name+" · "+(player!=null?Characters.name(player):elder!=null?elder.getName().getString():"Founding families");
            }
            case "wants" -> resident==null?"":resident.relationship(Characters.id(p))<0?"A favour":resident.purse<5?"Gem beads":"A drink";
            case "job" -> resident==null?"":resident.profession+" · "+(resident.employed()?"On shift":"Off duty");
            case "likes" -> {
                var who=other(p,m);
                yield who==null?"":p.serverLevel().getEntity(who.id).getName().getString()+" · "+who.likesKey();
            }
            case "town" -> s.name;
            case "standing" -> resident == null ? "" : Integer.toString(resident.relationship(Characters.id(p)));
            case "nextTown", "neighbour" -> {
                double best=Double.POSITIVE_INFINITY;
                String name="";
                for(var other:SettlementData.get(p.server).towns()){
                    if(other==town||!other.dimension.equals(town.dimension))continue;
                    double d=other.center.distSqr(town.center);
                    if (d >= best) continue;
                    best = d;
                    name = other.settlement.name;
                    if (topic.equals("neighbour")) {
                        int dx = other.center.getX() - town.center.getX();
                        int dz = other.center.getZ() - town.center.getZ();
                        var dest = other.settlement;
                        name += " · " + Math.abs(dx) + (dx < 0 ? " W" : " E") + " · "
                                + Math.abs(dz) + (dz < 0 ? " N" : " S") + " · "
                                + dest.freeBeds + " free beds · " + dest.guards + " guards";
                    }
                }
                yield name;
            }
            case "tomorrow" -> {
                long next=s.day+1;
                for(var child:s.people) if(child.grownOn==next)
                    yield s.name+" · A child comes of age at dawn";
                var tomorrow=com.cybersicilian.exile_core.calendar.WorldCalendar.today(p.server)+1;
                var day=com.cybersicilian.exile_core.calendar.WorldCalendar.reckoning().feastOn(tomorrow);
                if(day.isPresent())yield s.name+" · "+day.get().name()+" tomorrow";
                String prediction="";
                for(var who:s.people) {
                    if(who.isChild(next) || !(p.serverLevel().getEntity(who.id) instanceof Mob local))continue;
                    int offset=DayPlan.offset(who.id);
                    int t=8000;
                    while(t<12000 && DayPlan.at(t,offset)!=DayPlan.Phase.MARKET)t+=100;
                    if(t<12000){
                        prediction=s.name+" · "+local.getName().getString()+" at market tomorrow · "
                                +String.format(Locale.ROOT,"%02d:%02d",6+t/1000,t%1000*60/1000);
                        break;
                    }
                }
                yield prediction;
            }
            case "road" -> s.name+" · "+s.guards+" guards · "+Math.round(s.safety)+"% safe";
            default -> s.name+" · "+s.people.size()+" residents · "+s.freeBeds+" free beds · "+s.guards+" guards";
        };
    }
    @Override public boolean favour(ServerPlayer p,Mob m,int amount) {
        var t=person(p,m); if(t==null) return false;
        var me=Characters.id(p);
        t.relationships.put(me,Relationship.clamp(t.relationship(me)+amount));
        SettlementData.get(p.server).setDirty(); return true;
    }
    private static boolean sell(ServerPlayer p,boolean lot) {
        MarketBuyer market=new MarketBuyer();
        var stacks=lot?List.of(p.getMainHandItem(),p.getOffhandItem()):List.of(p.getMainHandItem().copyWithCount(1));
        for(ItemStack item:stacks) if(ShopPrice.marked(item) || item.isEmpty() || !item.getComponentsPatch().isEmpty()
                || market.quote(p,item).filter(q->q.copper()>0).isEmpty()) return false;
        long paid=0;
        for(ItemStack item:stacks) paid+=market.sell(p,item);
        if(!lot) p.getMainHandItem().shrink(1);
        Purse.add(p,paid); return true;
    }
    @Override public boolean deal(ServerPlayer p,Mob m,String kind) {
        var town=here(p); var t=person(p,m);
        if(town==null || t==null) return false;
        switch(kind) {
            case "fence":
                return m instanceof TownspersonEntity entity && Fences.fenceIn(p.serverLevel(),town.settlement.id).filter(t.id::equals).isPresent()
                        && FenceSale.open(p,entity,town.settlement.id);
            case "stall","lot": return sell(p,kind.equals("lot"));
            case "introduce":
                var second=other(p,m); if(second==null) return false;
                t.relationships.putIfAbsent(second.id,1); second.relationships.putIfAbsent(t.id,1); break;
            case "vouch":
                var ally=Fellows.partyNear(p,p.position(),5).stream().filter(a->a!=p).findFirst().orElse(null);
                if(ally==null || t.relationship(Characters.id(p))<=0) return false;
                t.relationships.putIfAbsent(Characters.id(ally),t.relationship(Characters.id(p))); break;
            default: return false;
        }
        SettlementData.get(p.server).setDirty(); return true;
    }
    @Override public boolean memo(ServerPlayer p,BlockPos pos) {
        var town=here(p); var be=p.level().getBlockEntity(pos);
        String order=p.getMainHandItem().getHoverName().getString().trim().toLowerCase(Locale.ROOT);
        if(town==null || be==null || !Set.of("hold","work").contains(order)) return false;
        for(var worker:town.settlement.people) {
            var job=worker.employment;
            if(job!=null && Characters.is(p,job.employer) && job.station==pos.asLong() && job.dimension.equals(p.level().dimension().location().toString())) {
                var d=be.getPersistentData();
                if(order.equals("hold")) d.putUUID("exile_hold",job.employer); else d.remove("exile_hold");
                be.setChanged(); p.getMainHandItem().shrink(1); return true;
            }
        }
        return false;
    }
}
