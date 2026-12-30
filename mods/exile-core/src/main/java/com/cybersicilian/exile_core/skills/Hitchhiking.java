package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.net.PrivateGlow;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.phys.Vec3;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Each leg belongs to one riding character and one vehicle. Stopped time never earns rest. */
public final class Hitchhiking {
    private static final String THUMB = "hitchhiking.thumb";
    private static final Map<ServerPlayer,Leg> legs = new WeakHashMap<>();
    public static java.util.function.BiPredicate<ServerPlayer,Boolean> coach=(p,apply)->false;
    private Hitchhiking() {}

    static void register() {
        add("hitchhiking.thumb", "an empty hand", "Slow an empty cart or a party boat. Signal other pilots.",
                c -> !c.p.isPassenger() && c.h.isEmpty() && target(c,false), c -> thumb(c.p,c.ride));
        add("hitchhiking.good_company", "a paid coach arrival", "Tell the driver a story within two minutes. Choose one adjoining town. Only border tolls apply.",
                c -> coach.test(c.p,false), c -> coach.test(c.p,true));
        add("hitchhiking.backseat", "a party boat or stopped minecart", "Look to one side to nudge the tiller or along a rail to push off once per ride.",
                c -> stopped(c.p) || steering(c.p), c -> steering(c.p) ? nudge(c.p) : kick(c.p));
        add("hitchhiking.are_we_there_yet", "a passenger train or minecart", "Mark the next station, brake or end of track.",
                c -> publicTransport(c.p.getVehicle()), c -> {
            var stop = RailJourney.destination(c.p);
            if (stop == null) return c.say("No stop in sight.");
            FieldWays.pin(c.p,"Destination",stop);
            Cue.mark(c.p,stop);
            return true;
        });
        add("hitchhiking.roof_rider", "a train roof or ship deck", "Sit where you stand on a train or ship. Crouch to dismount. From a seat, change to a passing cart or party boat.",
                c -> c.p.isPassenger() ? passenger(c.p) && !active(c.p,"transfer") && moving(c.p.getVehicle()) && target(c,true) : deck(c),
                c -> c.p.isPassenger() ? transfer(c.p,c.ride) : RoofSeat.under(c.p,true)!=null);
    }

    private static boolean deck(PerkAction c) {
        UUID id=RoofSeat.under(c.p,false);
        if (id==null) return false;
        if (c.ride!=null) return id.equals(c.ride.vehicle());
        c.ride=new Target(id,null);
        return true;
    }

    public static boolean publicTransport(Entity e) {
        return e instanceof Minecart || e instanceof RoofSeat seat && seat.train()!=null || e != null && RailJourney.train(e);
    }

    static boolean passenger(ServerPlayer p) {
        Entity vehicle = p.getVehicle();
        return vehicle != null && vehicle.getControllingPassenger() != p
                && (vehicle instanceof RoofSeat || vehicle instanceof Boat || vehicle instanceof LivingEntity || publicTransport(vehicle));
    }

    private static boolean moving(Entity vehicle) {
        return vehicle.getDeltaMovement().horizontalDistanceSqr() > .0001
                || vehicle.position().distanceToSqr(vehicle.xo,vehicle.yo,vehicle.zo) > .0001;
    }

    record Target(UUID vehicle, UUID driver) {
        static Target of(Entity ride) {
            var pilot = ride.getControllingPassenger();
            return new Target(ride.getUUID(),pilot == null ? null : Characters.idOf(pilot));
        }
    }

    static boolean valid(ServerPlayer p, String id, Target target) {
        if (!id.equals(THUMB) && !id.equals(OddJobsWaveSevenPerks.ROOF_RIDER)) return true;
        if (target == null) return false;
        if (id.equals(OddJobsWaveSevenPerks.ROOF_RIDER) && !p.isPassenger())
            return target.vehicle().equals(RoofSeat.under(p,false));
        var ride = p.serverLevel().getEntity(target.vehicle);
        return ride != null && target.equals(Target.of(ride)) && eligible(p,ride,!id.equals(THUMB));
    }

    private static boolean eligible(ServerPlayer p, Entity ride, boolean transfer) {
        if (ride == p.getVehicle() || !ride.isAlive() || ride.isPassenger() || p.distanceToSqr(ride) > 81
                || !p.hasLineOfSight(ride) || !moving(ride) || !p.level().mayInteract(p,ride.blockPosition())) return false;
        if (ride instanceof Minecart) return !ride.isVehicle();
        return ride instanceof Boat && ride.getControllingPassenger() instanceof ServerPlayer pilot && pilot != p
                && (!transfer || ride.getPassengers().size() == 1 && Fellows.sameParty(p,pilot));
    }

    private static boolean target(PerkAction c, boolean transfer) {
        if (c.ride != null) return valid(c.p,transfer ? OddJobsWaveSevenPerks.ROOF_RIDER : THUMB,c.ride);
        var p = c.p;
        var ride = near(p,Entity.class,9).stream().filter(e -> e instanceof Minecart || e instanceof Boat)
                .filter(e -> eligible(p,e,transfer))
                .filter(e -> e == c.target || p.getLookAngle().dot(e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize()) > .94)
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (ride == null) return false;
        c.ride = Target.of(ride);
        return true;
    }

    private static boolean thumb(ServerPlayer p, Target target) {
        if (!valid(p,THUMB,target) || !ready(p,"thumbSignal",60)) return false;
        Entity e = p.serverLevel().getEntity(target.vehicle);
        if (e instanceof Minecart) push(e,e.getDeltaMovement().multiply(.25,1,.25));
        else if (e.getControllingPassenger() instanceof ServerPlayer pilot) {
            if (Fellows.sameParty(p,pilot)) {
                push(e,e.getDeltaMovement().multiply(.25,1,.25));
                pilot.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(e));
            }
            PrivateGlow.flash(pilot,p,60);
            tell(pilot,p,"Can I catch a ride?");
        } else return false;
        return true;
    }

    static boolean transfer(ServerPlayer p, Target target) {
        if (!passenger(p) || !moving(p.getVehicle()) || active(p,"transfer")
                || !valid(p,OddJobsWaveSevenPerks.ROOF_RIDER,target)) return false;
        Entity next = p.serverLevel().getEntity(target.vehicle);
        Vec3 seat = next.getPassengerRidingPosition(p).subtract(p.getVehicleAttachmentPoint(next));
        var room = p.getBoundingBox().move(seat.subtract(p.position()));
        if (next instanceof Boat) room = room.expandTowards(next.getForward().scale(-.6));
        if (!p.level().getWorldBorder().isWithinBounds(room) || p.level().getBlockCollisions(p,room).iterator().hasNext()
                || !p.startRiding(next,false)) return false;
        start(p,"transfer",60);
        return true;
    }

    private static boolean stopped(ServerPlayer p) {
        Leg leg = legs.get(p);
        return leg != null && leg.belongs(p) && !leg.kicked && p.getVehicle() instanceof Minecart cart
                && cart.getDeltaMovement().horizontalDistanceSqr() < .0004;
    }

    static boolean kick(ServerPlayer p) {
        if (!stopped(p) || !(p.getVehicle() instanceof Minecart cart)) return false;
        var exit = RailJourney.kick(p,cart);
        if (exit == null) return false;
        legs.get(p).kicked = true;
        push(cart,new Vec3(exit.getStepX()*.36,cart.getDeltaMovement().y,exit.getStepZ()*.36));
        return true;
    }

    static final class Leg {
        final UUID character, vehicle;
        Vec3 position;
        int moving;
        boolean kicked;

        Leg(ServerPlayer p) {
            character = Characters.id(p);
            vehicle = p.getVehicle().getUUID();
            position = p.getVehicle().position();
        }

        boolean belongs(ServerPlayer p) {
            return p.isPassenger() && vehicle.equals(p.getVehicle().getUUID()) && Characters.is(p,character);
        }
    }

    private static boolean steering(ServerPlayer p) {
        Leg leg=legs.get(p);
        return leg!=null && leg.belongs(p) && !leg.kicked && p.getVehicle() instanceof Boat boat
                && boat.getControllingPassenger() instanceof ServerPlayer pilot && pilot!=p
                && Fellows.sameParty(p,pilot);
    }

    static boolean nudge(ServerPlayer p) {
        if (!steering(p)) return false;
        var boat=(Boat)p.getVehicle();
        var pilot=(ServerPlayer)boat.getControllingPassenger();
        float turn=net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(p.getYRot()-boat.getYRot()),-15f,15f);
        if (Math.abs(turn)<1) return false;
        legs.get(p).kicked=true;
        boat.setYRot(boat.getYRot()+turn);
        pilot.connection.send(new net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket(boat));
        return true;
    }

    static boolean ahead(Vec3 forward, Vec3 offset) {
        return offset.lengthSqr() <= 32*32 && forward.multiply(1,0,1).normalize()
                .dot(offset.multiply(1,0,1).normalize()) >= .5;
    }

    static void tick(ServerPlayer p) {
        var vehicle = p.getVehicle();
        if (vehicle == null || !NicheActs.real(p) || !p.isAlive() || p.isSpectator()) {
            legs.remove(p);
            return;
        }
        var leg = legs.get(p);
        if (leg == null || !leg.belongs(p)) {
            leg = new Leg(p);
            legs.put(p,leg);
        }
        boolean rider = passenger(p);
        Vec3 step = vehicle.position().subtract(leg.position);
        leg.position = vehicle.position();
        double distance = step.horizontalDistance();
        if (distance > 24) {
            leg.moving = 0;
            return;
        }
        if (!rider) {
            leg.moving = 0;
            return;
        }
        if (distance <= .01) return;
        if (has(p,AlongsidePerks.NAP_IN_TRANSIT) && leg.moving < 1200 && ++leg.moving == 1200) {
            p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            Stamina.refill(p);
            Cue.done(p.serverLevel(),p.blockPosition());
        }
        if (p.tickCount % 20 == 0 && has(p,OddJobsWaveSevenPerks.LOOKOUT)) {
            for (Mob mob : near(p,Mob.class,32))
                if (mob instanceof Enemy && ahead(step,mob.position().subtract(p.position()))) PrivateGlow.flash(p,mob,24);
        }
    }
}
