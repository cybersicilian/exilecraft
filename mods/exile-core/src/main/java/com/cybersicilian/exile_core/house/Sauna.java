package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.IndoorClimate;
import com.cybersicilian.exile.rules.IndoorClimate.Session;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.body.Grime;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;

/** One second per check. No offline credit or repeated cleansing while camping in a finished session. */
final class Sauna {
    private record Visit(ResourceKey<Level> dimension, long room, Session mode, int tick, int elapsed) {}
    private static final Map<ServerPlayer, Visit> VISITS = new WeakHashMap<>();

    private Sauna() {}

    static Session mode(RoomSummary room, RoomClimate.Reading air) {
        return IndoorClimate.sauna(room.climate().enclosed(), room.count("seat") > 0,
                room.trait(IndoorClimate.HEATED) > 0, room.trait(IndoorClimate.STEAM) > 0, air);
    }

    static void visit(ServerPlayer player, long key, RoomSummary room) {
        var level = player.serverLevel();
        var at = player.blockPosition();
        Session mode = mode(room, RoomClimate.read(room.climate(), RoomClimates.outdoor(level, at), RoomClimates.sunNow(level, at)));
        Visit last = VISITS.get(player);
        boolean same = last != null && last.dimension == level.dimension() && last.room == key
                && last.mode == mode && player.tickCount - last.tick == 20;
        int elapsed = mode.advance(same ? last.elapsed : 0, same);
        VISITS.put(player, new Visit(level.dimension(), key, mode, player.tickCount, elapsed));
        if (mode == Session.COLD) return;
        player.setTicksFrozen(Math.max(0, player.getTicksFrozen() - 40));
        var centre = player.position().add(0, 0.8, 0);
        if (mode == Session.STEAM) Cue.motes(level, centre, ParticleTypes.CLOUD, 3, 0.45);
        if (elapsed == mode.seconds && same && last.elapsed < elapsed) {
            if (mode == Session.STEAM) Grime.bathe(player);
            else Grime.wash(player);
            Cue.burst(level, centre, SoundEvents.FIRE_EXTINGUISH, 0.25f, 1.5f, ParticleTypes.BUBBLE_POP, 12);
        }
    }
}
