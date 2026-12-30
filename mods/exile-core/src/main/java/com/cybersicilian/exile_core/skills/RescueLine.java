package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** An invitation cannot outlive the crew, the vessel, the party or the two awake characters. */
final class RescueLine {
    static final String PREFIX = HelmPerks.MAN_OVERBOARD + ".";
    private static final String CAST = PREFIX + "cast.", TAKE = PREFIX + "take.";
    private static final int REACH = 14;
    private static final Map<ServerPlayer,Line> lines = new WeakHashMap<>();
    private record Line(WeakReference<ServerPlayer> sender, UUID crew, UUID swimmer, UUID boat,
                        String choice, long until, boolean hauling) {
        ServerPlayer from(ServerPlayer to) {
            var p = sender.get();
            if (p == null || to.level().getGameTime() >= until || !Characters.is(p,crew) || !Characters.is(to,swimmer)
                    || !canReach(p,to) || !boat.equals(p.getVehicle().getUUID())) return null;
            return p;
        }
    }

    private RescueLine() {}

    private static boolean canReach(ServerPlayer p, ServerPlayer to) {
        return p != to && p.isAlive() && to.isAlive() && !p.isRemoved() && !to.isRemoved()
                && !p.isSpectator() && !to.isSpectator() && !p.isSleeping() && !to.isSleeping()
                && p.getVehicle() instanceof Boat && p.getMainHandItem().is(Items.LEAD)
                && to.isInWater() && !to.isPassenger() && !to.isVehicle()
                && p.level() == to.level() && p.distanceToSqr(to) <= REACH * REACH && p.hasLineOfSight(to)
                && Fellows.sameParty(p,to) && ExileSkills.has(p,HelmPerks.MAN_OVERBOARD);
    }

    static void options(PerkAction c, List<String> rows, Set<String> ids) {
        var p = c.p;
        Line l = lines.get(p);
        if (l != null && !l.hauling) {
            var from = l.from(p);
            if (from != null && ids.add(l.choice))
                rows.add(l.choice + "\nTake the Line · " + PerkAction.label(from) + "\n\nBoard or be pulled alongside. Crouch to let go.");
        }
        if (!c.h.is(Items.LEAD) || !(p.getVehicle() instanceof Boat) || !ExileSkills.has(p,HelmPerks.MAN_OVERBOARD)) return;
        for (var swimmer : PerkAction.near(p,ServerPlayer.class,REACH)) {
            if (!canReach(p,swimmer)) continue;
            String id = CAST + Characters.id(swimmer);
            if (ids.add(id)) rows.add(id + "\nThrow a Line · " + PerkAction.label(swimmer)
                    + "\nA lead\nYour party member can take the line for ten seconds.");
        }
    }

    static boolean pick(ServerPlayer p, String id) {
        if (id.startsWith(CAST)) {
            for (var to : PerkAction.near(p,ServerPlayer.class,REACH))
                if (id.equals(CAST + Characters.id(to))) return cast(p,to);
            return false;
        }
        Line l = lines.get(p);
        if (l == null || l.hauling || !l.choice.equals(id)) return false;
        lines.remove(p);
        ServerPlayer from = l.from(p);
        if (from == null || p.isShiftKeyDown()) return false;
        if (p.startRiding(from.getVehicle(),false)) return true;
        lines.put(p,new Line(l.sender,l.crew,l.swimmer,l.boat,id,p.level().getGameTime()+40,true));
        check(p);
        return true;
    }

    static boolean cast(ServerPlayer p, ServerPlayer to) {
        if (!canReach(p,to)) return false;
        Line prior = lines.get(to);
        if (prior != null && prior.hauling && prior.from(to) != null) return false;
        if (!PerkAction.ready(p,"castLine",20)) return false;
        lines.put(to,new Line(new WeakReference<>(p),Characters.id(p),Characters.id(to),p.getVehicle().getUUID(),
                TAKE + UUID.randomUUID(),p.level().getGameTime()+200,false));
        PerkAction.glance(p,to);
        PerkAction.glance(to,p);
        PerkAction.sound(to,SoundEvents.LEASH_KNOT_PLACE,1);
        to.displayClientMessage(Component.literal(PerkAction.label(p) + " threw a line. Alt + Use to take it."),true);
        return true;
    }

    static void check(ServerPlayer to) {
        Line l = lines.get(to);
        if (l == null) return;
        ServerPlayer p = l.from(to);
        if (p == null || to.isShiftKeyDown()) {
            lines.remove(to);
            return;
        }
        if (!l.hauling) return;
        Vec3 toward = p.position().subtract(to.position());
        if (toward.horizontalDistanceSqr() <= 2.25) {
            lines.remove(to);
            return;
        }
        Vec3 pull = toward.normalize().scale(.65);
        PerkAction.push(to,new Vec3(pull.x,Math.max(to.getDeltaMovement().y,.04),pull.z));
    }
}
