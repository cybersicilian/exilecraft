package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.CookingPerks;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.house.RoomUses;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** One choice from dishes actually eaten during a shared meal. Never grants a bystander's plate. */
public final class SharedTable {
    private SharedTable() {}
    private static final Map<ServerPlayer,Seat> meals=new WeakHashMap<>();
    private static final long WINDOW=600;
    private static final double RANGE=6;
    private static final String PREFIX="feast.";

    private static final class Seat {
        final UUID character;
        final Vec3 position;
        final long end;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        final Map<String,Food> dishes=new LinkedHashMap<>();
        final Map<String,Cuisine.TableEffect> effects=new LinkedHashMap<>();
        final Map<String,Cuisine.TableEffect> offers=new LinkedHashMap<>();
        boolean chosen;
        Seat(ServerPlayer p,long now) {
            character=Characters.id(p);
            position=p.position();
            end=now+WINDOW;
            dimension=p.level().dimension();
        }
        boolean valid(ServerPlayer p,long now) {
            return now<end && p.isAlive() && !p.isSpectator() && dimension==p.level().dimension()
                    && position.distanceToSqr(p.position())<=RANGE*RANGE && Characters.id(p).equals(character);
        }
        void offer(ServerPlayer p,Collection<Cuisine.TableEffect> choices,long now) {
            if(chosen)return;
            boolean empty=offers.isEmpty();
            for(var effect:choices)if(effect.untilTick()>now)keep(offers,effect);
            if(empty && !offers.isEmpty())p.displayClientMessage(Component.literal("Feast · Alt + Use to Choose a Table Effect"),true);
        }
        static void keep(Map<String,Cuisine.TableEffect> menu,Cuisine.TableEffect item) {
            menu.merge(item.effect(),item,(a,b)->a.untilTick()>b.untilTick()?a:b);
        }
    }

    public static void eat(ServerPlayer diner,Food food,List<Cuisine.TableEffect> effects,long now) {
        if(diner.isSpectator() || !diner.isAlive())return;
        var seat=meals.get(diner);
        if(seat==null || !seat.valid(diner,now)){
            seat=new Seat(diner,now);
            meals.put(diner,seat);
        }
        seat.dishes.put(food.id(),food);
        for(var effect:effects)Seat.keep(seat.effects,effect);
        var hosts=new ArrayList<ServerPlayer>();
        var diners=new ArrayList<ServerPlayer>();
        for(var guest:diner.serverLevel().getEntitiesOfClass(ServerPlayer.class,diner.getBoundingBox().inflate(RANGE))) {
            var recent=meals.get(guest);
            if(recent==null || !recent.valid(guest,now) || !diner.closerThan(guest,RANGE+.001)
                    || guest!=diner && !guest.hasLineOfSight(diner))continue;
            diners.add(guest);
            if(ExileSkills.has(guest,CookingPerks.BANQUET) || ExileSkills.has(guest,CookingPerks.FEASTMAKER))hosts.add(guest);
        }
        if(diners.size()<2)return;
        for(var host:hosts) {
            boolean feast=ExileSkills.has(host,CookingPerks.FEASTMAKER);
            boolean banquet=ExileSkills.has(host,CookingPerks.BANQUET);
            var group=diners.stream().filter(guest->host.distanceToSqr(guest)<=RANGE*RANGE
                    && (host==guest || host.hasLineOfSight(guest))).toList();
            if(group.size()<2)continue;
            var choices=new LinkedHashMap<String,Cuisine.TableEffect>();
            if(feast)for(var source:group)
                for(var effect:meals.get(source).effects.values())Seat.keep(choices,effect);
            for(var guest:group) {
                if(banquet)for(var dish:meals.get(host).dishes.values())
                    guest.getData(ExileFood.STATE).recordEaten(dish.id(),dish.tier());
                if(feast)meals.get(guest).offer(guest,choices.values(),now);
            }
        }
    }

    /** The same meal window as table effects, restricted to a host who ate beside this table. */
    static boolean ateHere(ServerPlayer p, net.minecraft.core.BlockPos at) {
        var seat = meals.get(p);
        return seat != null && seat.valid(p,p.level().getGameTime()) && seat.position.closerThan(at.getCenter(),4)
                && com.cybersicilian.exile_core.house.Houses.inHome(p,net.minecraft.core.BlockPos.containing(seat.position))
                && seat.dishes.values().stream().anyMatch(f -> f.tier().isDish());
    }

    static void options(ServerPlayer p,long now,List<String> rows,Set<String> ids) {
        Seat seat=meals.get(p);
        if(seat==null || seat.chosen || !seat.valid(p,now))return;
        for(var effect:seat.offers.values()){
            if(effect.untilTick()<=now)continue;
            String key=PREFIX+effect.effect();
            if(key.length()>96 || !ids.add(key))continue;
            rows.add(key+"\n"+PerkAction.displayName(key)+"\nFeast · Choose One\n"
                    +Math.max(1,(effect.untilTick()-now)/20)+" s left");
        }
    }

    static boolean pick(ServerPlayer p,String key,long now) {
        var seat=meals.get(p);
        if(seat==null || seat.chosen || !seat.valid(p,now))return false;
        var effect=seat.offers.get(key.substring(PREFIX.length()));
        if(effect==null || effect.untilTick()<=now)return false;
        seat.chosen=true;
        p.getData(ExileFood.STATE).addTableEffect(RoomUses.dine(p,effect,now));
        return true;
    }
}
