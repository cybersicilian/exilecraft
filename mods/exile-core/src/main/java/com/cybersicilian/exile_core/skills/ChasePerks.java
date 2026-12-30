package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Being chased (#2421), once a second over whatever has you as its mark ({@link MovePerks#chasers}):
 * <ul>
 *   <li><b>Running Away's Not the Fastest</b>: running past an ally (within 2 blocks, while you sprint), your chasers
 *       take them as their mark instead (once every ten seconds).</li>
 *   <li><b>Standing Still's Waiting Game</b>: a chaser that has lost sight of you gives up after three seconds while
 *       you stand still, not the long search it would make.</li>
 * </ul>
 * Bosses keep their mark.
 */
public final class ChasePerks {
    public static final String NOT_THE_FASTEST = "running_away.not_the_fastest", WAITING_GAME = "standing_still.waiting_game";
    static final double PAST = 2;
    static final int HAND_OFF_EVERY = 200, WAIT = 60;

    private static final WeakHashMap<ServerPlayer, Vec3> LAST = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Baton> RELAYS = new WeakHashMap<>();
    private static final ResourceLocation PACE = ResourceLocation.fromNamespaceAndPath("exile_core","relay");
    private record Baton(double speed, long end) {}

    private ChasePerks() {}

    private static List<Mob> pursuers(ServerPlayer p) {
        return MovePerks.chasers(p).stream().filter(m -> !m.getType().is(Tags.EntityTypes.BOSSES)).toList();
    }

    // Project the ally on this stride. Walking alongside, a teleport or a near miss cannot pass the baton.
    static boolean passed(Vec3 from, Vec3 to, Vec3 ally) {
        Vec3 step=to.subtract(from).multiply(1,0,1);
        double length=step.lengthSqr();
        if (length<.0001 || length>4) return false;
        double t=ally.subtract(from).dot(step)/length;
        return t>0 && t<=1 && from.lerp(to,t).distanceToSqr(ally)<=PAST*PAST;
    }

    private static void pass(ServerPlayer p, Vec3 from) {
        boolean relay=ExileSkills.has(p,BruntPerks.RELAY);
        boolean redirect=ExileSkills.has(p,NOT_THE_FASTEST);
        if (!relay && !redirect) return;
        for (ServerPlayer ally:p.serverLevel().players()) {
            if (ally==p || !ally.isAlive() || ally.isSpectator() || ally.isPassenger()
                    || !passed(from,p.position(),ally.position())
                    || !(p.isAlliedTo(ally) || SentinelPerks.ally(p,ally)) || !p.hasLineOfSight(ally)) continue;
            if (relay) {
                RELAYS.put(ally,new Baton(p.getAttributeValue(Attributes.MOVEMENT_SPEED),p.level().getGameTime()+200));
                pace(ally);
            }
            if (redirect && !ally.isCreative()) {
                var chasing=pursuers(p);
                if (!chasing.isEmpty() && NicheActs.rationed(p,"not_the_fastest",HAND_OFF_EVERY))
                    for (Mob m:chasing) if (m.canAttack(ally)) m.setTarget(ally);
            }
        }
    }

    // A transient multiplier leaves footwear, sprint and injury modifiers intact when the ten seconds expire.
    private static void pace(ServerPlayer p) {
        Baton baton=RELAYS.get(p);
        if (baton==null) return;
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed==null) return;
        if (p.level().getGameTime()>=baton.end()) {
            RELAYS.remove(p);
            speed.removeModifier(PACE);
            return;
        }
        var old=speed.getModifier(PACE);
        double own=speed.getValue()/(old==null?1:1+old.amount());
        if (own<=0 || own>=baton.speed()) {
            if (old!=null) speed.removeModifier(PACE);
            return;
        }
        double gain=baton.speed()/own-1;
        if (old==null || Math.abs(old.amount()-gain)>1.e-6)
            speed.addOrUpdateTransientModifier(new AttributeModifier(PACE,gain,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    public static void init() {
        ServerPerkTicks.add(ChasePerks::onTick);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        pace(p);
        if (!p.isSprinting() && !LAST.containsKey(p) && !ExileSkills.has(p,BruntPerks.RELAY)
                && !ExileSkills.has(p,NOT_THE_FASTEST) && !ExileSkills.has(p,WAITING_GAME)) return;
        var prev=LAST.put(p,p.position());
        if (prev!=null && p.isSprinting() && !p.isPassenger()) pass(p,prev);
        if (p.tickCount % 20 != 0 || StillnessPerks.stillTicks(p) < WAIT) return;
        List<Mob> chasers = pursuers(p);
        if (ExileSkills.has(p, WAITING_GAME)) {
            for (Mob m : chasers) {
                if (!m.getSensing().hasLineOfSight(p)) m.setTarget(null);
            }
        }
    }
}
