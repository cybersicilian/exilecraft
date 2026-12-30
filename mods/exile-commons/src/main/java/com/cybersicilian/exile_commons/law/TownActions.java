package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.law.fence.FenceSale;
import com.cybersicilian.exile_commons.law.watch.Watch;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

final class TownActions implements FieldSociety.Town {
    static void init() {
        FieldSociety.host=new TownActions();
        com.cybersicilian.exile_core.skills.SongPerks.audience(new TownMusic());
        TownWaste.init();
    }
    @Override public java.util.Optional<BlockPos> nearestTown(ServerPlayer p, Mob speaker) {
        if (!(speaker instanceof TownspersonEntity || speaker instanceof net.minecraft.world.entity.npc.AbstractVillager)
                || !speaker.isAlive() || p.level() != speaker.level()) return java.util.Optional.empty();
        return SettlementData.get(p.server).nearest(p.serverLevel(),p.blockPosition(),Double.POSITIVE_INFINITY)
                .map(t -> t.center);
    }

    @Override public boolean cellWall(ServerPlayer p, BlockPos wall) {
        var s=WatchData.get(p.server).sentence(Characters.id(p)).orElse(null);
        return s!=null && s.holds(p) && s.wall(wall)
                && wall.getY()>=s.min.getY() && wall.getY()<=s.max.getY();
    }

    @Override public boolean callJailer(ServerPlayer p, BlockPos bars) {
        return cellWall(p,bars) && com.cybersicilian.exile_commons.law.watch.Watch.callJailer(p,bars);
    }

    @Override public boolean guard(Mob entity) {
        return entity instanceof TownspersonEntity local && local.isGuard();
    }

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
    private static boolean offer(ServerPlayer p,Mob m,Townsperson who,String which) {
        if (who==null || !(m instanceof TownspersonEntity) || !m.isAlive() || m.isSleeping() || m.isBaby()
                || p.distanceToSqr(m)>36 || !p.hasLineOfSight(m)) return false;
        return switch (which) {
            case "sample" -> "cook".equals(who.profession) || "baker".equals(who.profession);
            case "sob" -> who.relationship(Characters.id(p))>=Relationship.Level.FRIENDLY.from
                    && who.purse>=2 && Purse.balance(p)<=Long.MAX_VALUE-2;
            default -> false;
        };
    }

    private static long pawn(ServerPlayer p,Mob m,SettlementData.Town town,Townsperson resident) {
        var stack=p.getMainHandItem();
        if (resident==null || !(m instanceof TownspersonEntity local) || !m.isAlive() || m.isSleeping() || m.isBaby()
                || !com.cybersicilian.exile_commons.law.talk.Underworld.keepsTavern(town,local)
                || p.distanceToSqr(m)>36 || !p.hasLineOfSight(m) || local.getTradingPlayer()!=null
                || stack.isEmpty() || Purse.value(stack)>0 || Purse.refuses(stack)
                || com.cybersicilian.exile_core.shop.ShopValues.holdsContents(stack)) return 0;
        long price=Math.min(resident.purse, FenceSale.honest(p,stack.copyWithCount(1)));
        return price>0 && Purse.balance(p)<=Long.MAX_VALUE-price ? price : 0;
    }

    @Override public String story(ServerPlayer p,Mob m,String topic) {
        if(topic.equals("sentence")) return WatchData.get(p.server).sentence(Characters.id(p)).map(s->s.secondsLeft()+" s").orElse("");
        var town=here(p);
        if(town==null) return "";
        var resident=person(p,m);
        var s=town.settlement;
        return switch(topic) {
            case "weather" -> m instanceof TownspersonEntity g && Watch.questioning(p,g) ? "?" : "";
            case "pawn" -> {
                long price=pawn(p,m,town,resident);
                yield price>0 ? Purse.format(price) : "";
            }
            case "founder" -> {
                if (resident == null || !resident.founder || !(m instanceof TownspersonEntity) || m.isBaby()) yield "";
                var player = town.charteredBy == null ? null : Characters.awake(p.server,town.charteredBy);
                yield player == null ? "I helped found " + s.name + "." : Characters.name(player) + " chartered " + s.name + ".";
            }
            case "sob","sample" -> offer(p,m,resident,topic) ? topic : "";
            case "stake" -> resident != null && m instanceof TownspersonEntity adult && !adult.isBaby()
                    ? (resident.purse >= 3 ? Purse.format(3) : "News") : "";
            case "news" -> {
                long date = com.cybersicilian.exile_core.calendar.WorldCalendar.today(p.server);
                var feast = com.cybersicilian.exile_core.calendar.WorldCalendar.reckoning().feastOn(date);
                if (feast.isPresent()) yield s.name + " · " + feast.get().name() + " today";
                for (var who : s.people) {
                    if (who.grownOn > 0 && who.grownOn == s.day)
                        yield s.name + " · " + Ownership.name(p.serverLevel(), who.id)
                                .map(c -> c.getString()).orElse("A child") + " came of age today";
                }
                var trades = new TreeMap<String,Integer>();
                for (var who : s.people) if (s.workedToday(who.id)) trades.merge(who.profession, 1, Integer::sum);
                if (!trades.isEmpty()) {
                    var busy = Collections.max(trades.entrySet(), Map.Entry.comparingByValue());
                    yield s.name + " · Day " + s.day + " · " + busy.getKey() + " × " + busy.getValue() + " on shift";
                }
                yield s.name + " · Day " + s.day + " · " + s.guards + " on watch · " + Math.round(s.safety) + "% safe";
            }
            case "wants" -> m instanceof TownspersonEntity entity
                    ? com.cybersicilian.exile_commons.law.talk.LawTalk.sizeUp(p,entity) : "";
            case "job" -> resident == null || resident.profession == null ? "" : resident.profession.replace('_',' ');
            case "work_quote" -> {
                if (resident == null || !(m instanceof TownspersonEntity) || !m.isAlive() || m.isSleeping() || m.isBaby()
                        || resident.profession == null || !p.hasLineOfSight(m)) yield "";
                var job = DailyTick.professions.get(resident.profession);
                if (job == null) yield "";
                String output = s.today(DailyTick.goods,job).getKey();
                long wage = s.wage(resident,DailyTick.professions,DailyTick.goods);
                yield resident.profession.replace('_',' ') + " · " + output.replace('_',' ') + " · "
                        + (long) Math.floor(s.market.stock(output)) + " in stock · " + Purse.format(wage) + " per day";
            }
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
            default -> s.name+" · "+s.people.size()+" residents · "+s.freeBeds+" free beds · "+s.guards+" guards";
        };
    }
    @Override public void encourage(ServerPlayer bard, Mob listener) {
        var person = person(bard, listener);
        if (person == null) return;
        // These persisted needs drive Mood.outputFactor before workshop inputs are consumed.
        var needs = person.needs;
        needs.community = Needs.clamp(needs.community + 20);
        needs.work = Needs.clamp(needs.work + 15);
        SettlementData.get(bard.server).setDirty();
    }

    @Override public boolean worker(ServerPlayer manager,Mob mob,boolean apply) {
        return mob instanceof TownspersonEntity body && ManagementTalk.encourage(manager,body,apply);
    }

    /** Visitors may have travelled beyond the town boundary. Count goodwill with the resident's own town. */
    @Override public boolean guest(ServerPlayer host, Mob mob, int regard) {
        if (!(mob instanceof TownspersonEntity guest) || !(mob.level() instanceof ServerLevel level)
                || host.server != level.getServer() || guest.home() == null || !guest.freeToVisit()) return false;
        var data = SettlementData.get(host.server);
        var town = data.townAt(level,guest.home()).orElse(null);
        if (town == null) return false;
        var person = town.settlement.person(guest.getUUID()).orElse(null);
        if (person == null || person.isChild(town.settlement.day)) return false;
        if (regard > 0) {
            var id = Characters.id(host);
            person.relationships.put(id,Relationship.clamp(person.relationship(id)+regard));
            data.setDirty();
        }
        return true;
    }

    @Override public boolean favour(ServerPlayer p,Mob m,int amount) {
        var t=person(p,m); if(t==null) return false;
        var me=Characters.id(p);
        t.relationships.put(me,Relationship.clamp(t.relationship(me)+amount));
        SettlementData.get(p.server).setDirty(); return true;
    }
    @Override public boolean stall(ServerPlayer p,Mob customer,ItemStack item) {
        var home = here(p);
        var buyer = person(p,customer);
        return home != null && buyer != null && StreetMarket.trade(p,home,buyer,customer,List.of(item));
    }

    @Override public boolean dispatch(ServerPlayer p,net.minecraft.world.entity.animal.horse.AbstractChestedHorse animal) {
        var from = here(p);
        if (from == null || !from.member(p) || !from.contains(p.serverLevel(), animal.blockPosition())) return false;
        var direction = p.getLookAngle().multiply(1,0,1).normalize();
        SettlementData.Town to = null;
        double distance = Double.MAX_VALUE;
        for (var town : SettlementData.get(p.server).towns()) {
            if (town == from || !town.dimension.equals(from.dimension) || !town.member(p)) continue;
            var offset = town.center.getCenter().subtract(animal.position()).multiply(1,0,1);
            double score = offset.lengthSqr() / (1.01 + direction.dot(offset.normalize()));
            if (score < distance) {
                distance = score;
                to = town;
            }
        }
        if (to == null) return false;
        com.cybersicilian.exile_core.skills.MountCare.send(animal,to.center);
        p.displayClientMessage(net.minecraft.network.chat.Component.literal(from.settlement.name+" → "+to.settlement.name),true);
        return true;
    }

    @Override public boolean isFence(ServerPlayer p, Mob m) {
        var town = here(p);
        return town != null && m instanceof TownspersonEntity && m.isAlive() && m.level() == p.level()
                && town.settlement.person(m.getUUID()).isPresent()
                && Fences.fenceIn(p.serverLevel(),town.settlement.id).filter(m.getUUID()::equals).isPresent();
    }

    @Override public com.cybersicilian.exile_core.skills.HoardStock.Quote bulk(ServerPlayer p, Mob customer,
            com.cybersicilian.exile_core.skills.HoardStock.Quote agreed) {
        var town = here(p);
        if (town == null || !(customer instanceof TownspersonEntity resident) || resident.isBaby()
                || resident.getTradingPlayer() != null || p.level() != customer.level() || !p.hasLineOfSight(customer)
                || p.distanceToSqr(customer) > 36) return null;
        var person = town.settlement.person(resident.getUUID()).orElse(null);
        return person == null ? null : StreetMarket.bulk(p,town,person,resident,agreed);
    }

    @Override public boolean deal(ServerPlayer p,Mob m,String kind) {
        var town=here(p); var t=person(p,m);
        if(town==null || t==null) return false;
        switch(kind) {
            case "weather": return m instanceof TownspersonEntity g && Watch.changeSubject(p,g);
            case "loom": return m instanceof TownspersonEntity resident && resident.attend(p);
            case "pawn": {
                long price=pawn(p,m,town,t);
                if (price<=0) return false;
                t.purse-=price;
                p.getMainHandItem().shrink(1);
                Purse.add(p,price);
                break;
            }
            case "sample": return offer(p,m,t,kind);
            case "sob":
                if (!offer(p,m,t,kind)) return false;
                t.purse-=2;
                Purse.add(p,2);
                break;
            case "newBrew","restockBrew": {
                var bottle=p.getMainHandItem();
                long price=kind.equals("restockBrew") ? 3 : 2;
                if (m.isBaby() || m.isSleeping() || !m.isAlive() || !p.hasLineOfSight(m) || m.distanceToSqr(p)>36
                        || !com.cybersicilian.exile_core.food.larder.CellarDrink.own(p,bottle)
                        || t.purse<price || Purse.balance(p)>Long.MAX_VALUE-price) return false;
                t.purse-=price;
                bottle.shrink(1);
                Purse.add(p,price);
                break;
            }
            case "wager":
                if (t.purse < 3 || Purse.balance(p) > Long.MAX_VALUE - 3) return false;
                t.purse -= 3;
                Purse.add(p, 3);
                break;
            case "invest","collect": return ResidentAccounts.invest(p, town, t, kind.equals("collect"));
            case "mediate": return ResidentAccounts.mediate(p, town, t, m);
            case "round": return ResidentAccounts.round(p, town, m);
            case "fence":
                return m instanceof TownspersonEntity entity && isFence(p,m)
                        && FenceSale.open(p,entity,town.settlement.id,true);
            case "lot": return StreetMarket.trade(p,town,t,m,List.of(p.getMainHandItem(),p.getOffhandItem()));
            case "introduce":
                var second=other(p,m); if(second==null) return false;
                if (!(p.serverLevel().getEntity(second.id) instanceof Mob neighbour) || !m.hasLineOfSight(neighbour)
                        || !neighbour.isAlive()) return false;
                m.getLookControl().setLookAt(neighbour);
                neighbour.getLookControl().setLookAt(m);
                if (t.relationships.containsKey(second.id) && second.relationships.containsKey(t.id)) return false;
                t.relationships.putIfAbsent(second.id,1);
                second.relationships.putIfAbsent(t.id,1);
                com.cybersicilian.exile_core.cue.Cue.say(m, neighbour.getName());
                com.cybersicilian.exile_core.cue.Cue.say(neighbour, m.getName());
                break;
            case "vouch":
                var ally = Fellows.partyNear(p, p.position(), 5).stream()
                        .filter(a -> a != p && a.isAlive() && m.hasLineOfSight(a)
                                && !t.relationships.containsKey(Characters.id(a)))
                        .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
                if (ally == null) return false;
                t.relationships.put(Characters.id(ally), t.relationship(Characters.id(p)));
                m.getLookControl().setLookAt(ally);
                break;
            default: return false;
        }
        SettlementData.get(p.server).setDirty(); return true;
    }
    @Override public boolean hasFence(ServerLevel level, BlockPos wall) {
        return SettlementData.get(level.getServer()).townAt(level, wall)
                .flatMap(town -> Fences.fenceIn(level, town.settlement.id)).isPresent();
    }
    @Override public boolean road(ServerPlayer p) {
        return RoadSurfaces.isRoad(p.level().getBlockState(p.getOnPos()));
    }
    @Override public boolean guild(ServerPlayer p,BlockPos station) {
        var data = SettlementData.get(p.server);
        var town = data.townAt(p.serverLevel(),station).orElse(null);
        var sample = p.getOffhandItem();
        if (town == null || !town.specialty.isEmpty() || ShopPrice.marked(sample)) return false;
        var commodity = com.cybersicilian.exile_commons.economy.EconomyData.commodityFor(sample).orElse(null);
        if (commodity == null || TownShop.goods(commodity.id()).isEmpty()
                || !commodity.canSupply(town.settlement.tier, ProfessionWares.townAct(p.serverLevel(),town.center))) return false;
        town.specialty = commodity.id();
        p.getMainHandItem().shrink(1);
        data.setDirty();
        return true;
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
