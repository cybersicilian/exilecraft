package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.body.continence.LivestockNightSoil;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.food.husbandry.parlour.MilkingParlour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

public final class StockHandling {
    private static final Map<ServerPlayer,Set<UUID>> herds = new WeakHashMap<>();
    private static volatile Function<Mob,String> lines = mob -> mob.getType().getDescription().getString();

    private StockHandling() {}

    static void register() {
        add("husbandry.milking_parlour", "a parlour post, cauldron or basin", "Call cows and goats to the open stalls or the side of a basin.",
                c -> c.edit() && (station(c) != null || HusbandryPerks.isParlourStation(c.s)), StockHandling::queue);
        add("husbandry.check_the_teeth", "a calm animal", "Read growth or the remaining breeding cooldown.",
                c -> c.mob instanceof Animal a && a.getTarget()==null, c -> { HandlerPerks.checkTeeth(c.p,(Animal)c.mob); return true; });
        add("husbandry.draft_line", "a lead and grown draft stock", "Hitch an adult you bred to a nearby cart or unhitch it. Lead the animal to haul the load.",
                StockHandling::draft, StockHandling::hitch);
    }

    public static void installLines(Function<Mob,String> readLine) { lines = readLine; }
    static String line(Mob m) { return lines.apply(m); }

    static boolean mayHandle(ServerPlayer p,Animal a) {
        var d = a.getPersistentData().getCompound("exile_actions");
        return FieldAnimals.ours(a,p) && (d.hasUUID("keeper") ? p.getUUID().equals(d.getUUID("keeper"))
                : !d.contains("brand") || label(p).equals(d.getString("brand")));
    }

    static boolean free(ServerPlayer p,Animal a) {
        return a.isAlive() && !a.isLeashed() && !a.isPassenger() && !a.isVehicle()
                && !Tether.pinned(a,HandlerPerks.HALTER) && mayHandle(p,a) && Vehicles.drawing(a).isEmpty();
    }

    static int drive(ServerPlayer p) {
        Set<UUID> active = herds.remove(p);
        if (active != null) {
            for (var id : active)
                if (p.serverLevel().getEntity(id) instanceof Animal a && free(p,a)) a.getNavigation().stop();
            tell(p,p,"Herd released");
            return active.size();
        }
        Set<UUID> herd = new LinkedHashSet<>();
        for (Animal a : near(p,Animal.class,HusbandryPerks.DROVE_RANGE)) {
            if (!a.getType().is(LivestockNightSoil.LIVESTOCK) || !free(p,a)
                    || herds.values().stream().anyMatch(ids -> ids.contains(a.getUUID()))) continue;
            herd.add(a.getUUID());
            if (herd.size() >= HusbandryPerks.MAX_DROVE) break;
        }
        if (!herd.isEmpty()) {
            herds.put(p,herd);
            tell(p,p,"Driving · "+herd.size());
            follow(p);
        }
        return herd.size();
    }

    static void follow(ServerPlayer p) {
        var herd = herds.get(p);
        if (herd == null) return;
        if (!p.isAlive() || p.isSpectator() || !has(p,HusbandryPerks.DROVER)) {
            herds.remove(p);
            return;
        }
        herd.removeIf(id -> {
            if (!(p.serverLevel().getEntity(id) instanceof Animal a) || !free(p,a) || a.distanceToSqr(p) > 1024) return true;
            if (a.distanceToSqr(p) > 9) a.getNavigation().moveTo(p,1.25);
            return false;
        });
        if (herd.isEmpty()) herds.remove(p);
    }

    static void guard(ServerPlayer p,Wolf wolf) {
        if (wolf.getTarget()!=null && wolf.getTarget().isAlive()) return;
        near(wolf,Mob.class,12).stream().filter(m -> m instanceof Enemy && m.getTarget()==p
                && !m.isAlliedTo(p) && wolf.canAttack(m) && wolf.wantsToAttack(m,p) && wolf.hasLineOfSight(m))
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(p))).ifPresent(wolf::setTarget);
    }

    private static FormedMachine station(PerkAction c) {
        return c.l.getBlockEntity(c.b) instanceof FormedMachine m && MilkingParlour.ID.equals(m.definition()) ? m : null;
    }

    private static boolean queue(PerkAction c) {
        if (!ready(c.p,"parlour",40)) return false;
        var stations = new LinkedHashSet<BlockPos>();
        var parlour = station(c);
        if (parlour != null) {
            for (var cell : parlour.layout().interior())
                stations.add(parlour.controllerPos().offset(cell.dx(),cell.dy(),cell.dz()));
        } else {
            for (var dir : Direction.Plane.HORIZONTAL) stations.add(c.b.relative(dir));
        }
        stations.removeIf(at -> !allowed(c.p,at) || !c.l.isEmptyBlock(at) || !c.l.isEmptyBlock(at.above())
                || !c.l.getBlockState(at.below()).isFaceSturdy(c.l,at.below(),Direction.UP)
                || !c.l.getEntitiesOfClass(Animal.class,new net.minecraft.world.phys.AABB(at)).isEmpty());
        int count = 0;
        for (var a : near(c.p,Animal.class,18)) {
            if (stations.isEmpty()) break;
            if (a.isBaby() || !a.getType().is(Livestock.MILKED) || !free(c.p,a)) continue;
            var chosen = stations.iterator();
            while (chosen.hasNext()) {
                var pos = chosen.next();
                var path = a.getNavigation().createPath(pos,0);
                if (path == null || !path.canReach() || !a.getNavigation().moveTo(path,1)) continue;
                chosen.remove();
                count++;
                break;
            }
        }
        return c.say(count==0 ? "No open route for dairy stock." : "Called to stalls · "+count);
    }

    /** Also used by the genetics module for a second calf or foal from the same birth. */
    public static void inherit(AgeableMob child,Mob a,Mob b,Player breeder) {
        if (!(child instanceof Cow || child instanceof AbstractHorse) || a == null || b == null) return;
        if (breeder instanceof ServerPlayer p && has(p,HusbandryPerks.DRAFT_LINE)
                || HusbandryPerks.isDraftStock(a) && HusbandryPerks.isDraftStock(b))
            child.getPersistentData().putBoolean(HusbandryPerks.DRAFT_KEY,true);
    }

    static boolean draft(PerkAction c) {
        return c.mob instanceof Animal a && !a.isBaby() && mayHandle(c.p,a) && !a.isPassenger() && !a.isVehicle()
                && HusbandryPerks.isDraftStock(a) && c.h.is(Items.LEAD) && allowed(c.p,a.blockPosition());
    }

    static boolean hitch(PerkAction c) {
        var stock = (Animal)c.mob;
        if (stock.isLeashed() && stock.getLeashHolder()!=c.p) return false;
        if (Vehicles.drawing(stock).isPresent()) {
            Vehicles.unhitch(stock);
            return Vehicles.drawing(stock).isEmpty();
        }
        if (Tether.pinned(stock,HandlerPerks.HALTER)) return false;
        var cart = near(stock,Entity.class,4).stream().filter(e -> Vehicles.parked(e) && allowed(c.p,e.blockPosition())
                && !e.isVehicle() && c.p.hasLineOfSight(e)).min(Comparator.comparingDouble(e -> e.distanceToSqr(stock))).orElse(null);
        if (cart==null || !Vehicles.hitch(cart,stock)) return c.say("Bring an empty parked cart within four blocks.");
        Vehicles.accustom(stock);
        return true;
    }
}
