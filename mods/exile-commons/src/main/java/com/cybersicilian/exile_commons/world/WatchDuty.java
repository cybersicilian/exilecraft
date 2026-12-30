package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Sleep;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.*;

final class WatchDuty {
    private WatchDuty() {}
    private static final String FROM="exile_approach_origin";
    private static final Map<ServerPlayer,Duty> ACTIVE=new WeakHashMap<>();
    private record Duty(UUID character,UUID town,long first,long last,Map<UUID,List<BlockPos>> trails) {}

    private record Replay(UUID character, UUID town, Iterator<List<BlockPos>> trails) {}
    private static final Map<ServerPlayer, Replay> REPLAY = new WeakHashMap<>();

    // One source and at most twelve actual samples per player per tick, even after a crowded night.
    private static void replay(ServerPlayer p) {
        var view = REPLAY.get(p);
        if (view == null) return;
        if (!p.isAlive() || !Characters.is(p,view.character()) || !inTown(p,view.town()) || !view.trails().hasNext()) {
            REPLAY.remove(p);
            return;
        }
        var path = view.trails().next();
        Cue.mark(p,path.getFirst());
        int count = Math.min(12,path.size());
        for (int i=0; i<count; i++) {
            var q = path.get(i*(path.size()-1)/Math.max(1,count-1));
            p.serverLevel().sendParticles(p,ParticleTypes.SOUL,true,
                    q.getX()+.5,q.getY()+.3,q.getZ()+.5,1,0,0,0,0);
        }
    }

    static void init() {
        com.cybersicilian.exile_core.skills.FireworkPerks.audience(TownCall::show);
        NeoForge.EVENT_BUS.addListener(WatchDuty::origin);
        NeoForge.EVENT_BUS.addListener(WatchDuty::observe);
        NeoForge.EVENT_BUS.addListener(WatchBells::bind);
        NeoForge.EVENT_BUS.addListener(WatchBells::trigger);
        NeoForge.EVENT_BUS.addListener(WatchBells::remove);
    }

    private static void origin(EntityJoinLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel l && e.getEntity() instanceof Mob m && m instanceof Enemy) {
            var tag=m.getPersistentData();
            String world=l.dimension().location().toString();
            if (world.equals(tag.getString(FROM+"_world"))) return;
            tag.putString(FROM+"_world",world);
            tag.putLong(FROM,m.blockPosition().asLong());
        }
    }

    private static void observe(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!REPLAY.isEmpty()) replay(p);
        if (p.tickCount%40!=9 || !NicheActs.real(p)) return;
        boolean track=ExileSkills.has(p,TRACKS_AT_DAWN);
        boolean rest=ExileSkills.has(p,NIGHT_SHIFT);
        if (!track && !rest) { ACTIVE.remove(p); return; }
        var level=p.serverLevel();
        long now=level.getGameTime();
        var at=p.blockPosition();
        var duty=ACTIVE.get(p);
        if (!p.isAlive() || p.isSleeping() || p.isSpectator() || p.isPassenger()) { ACTIVE.remove(p); return; }
        if (duty!=null && (!Characters.is(p,duty.character()) || now-duty.last()>80)) {
            ACTIVE.remove(p);
            duty=null;
        }
        if (!LocalSky.nightAt(level,at)) {
            if (duty==null) return;
            ACTIVE.remove(p);
            if (duty.last()-duty.first()<6000 || !inTown(p,duty.town())) return;
            if (rest) {
                Sleep.slept(p);
                Stamina.refill(p);
                p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
                Cue.done(level,at);
            }
            if (track) REPLAY.put(p,new Replay(duty.character(),duty.town(),duty.trails().values().iterator()));
            return;
        }
        if (!NightWatch.watching(p)) { ACTIVE.remove(p); return; }
        var settlement=SettlementData.get(p.server).townAt(level,at).orElseThrow();
        UUID town=settlement.settlement.id;
        if (duty==null || !town.equals(duty.town()))
            duty=new Duty(Characters.id(p),town,now,now,new HashMap<>());
        ACTIVE.put(p,new Duty(duty.character(),town,duty.first(),now,duty.trails()));
        if (!track) return;
        for (var m:level.getEntitiesOfClass(Mob.class,new AABB(settlement.center).inflate(NightWatch.SPOT),
                m -> m instanceof Enemy && m.isAlive())) {
            var path=duty.trails().computeIfAbsent(m.getUUID(),k -> new ArrayList<>());
            if (path.isEmpty()) path.add(m.getPersistentData().contains(FROM) ?
                    BlockPos.of(m.getPersistentData().getLong(FROM)) : m.blockPosition());
            if (path.getLast().distSqr(m.blockPosition())>=9) path.add(m.blockPosition());
        }
    }

    static boolean inTown(ServerPlayer p,UUID town) {
        return SettlementData.get(p.server).townAt(p.serverLevel(),p.blockPosition())
                .filter(t -> town.equals(t.settlement.id)).isPresent();
    }
}
