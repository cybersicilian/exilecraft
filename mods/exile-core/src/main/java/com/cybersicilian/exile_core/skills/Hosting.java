package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import static com.cybersicilian.exile_core.skills.OddJobsWaveSevenPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** The host owns invitations and reputation. A resident keeps their normal work and combat priorities. */
public final class Hosting {
    private static final String GUESTS = "supperGuests", VISITS = "homeVisits";
    private static final Map<Mob,Map<UUID,Long>> INSIDE = new WeakHashMap<>();
    private Hosting() {}

    static void register() {
        add("hosting.dinner_party", "an adult townsperson near home", "Invite this guest for dusk. Repeat to withdraw the invitation.",
                Hosting::mayInvite, Hosting::invite);
        HomeMeals.register();
        RegularGuests.register();
        ServerPerkTicks.add(e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0 && has(p,DINNER_PARTY)) dusk(p);
        });
    }

    static boolean guest(ServerPlayer p, Mob m) {
        return m != null && m.level() == p.level() && FieldSociety.host != null && FieldSociety.host.guest(p,m,0);
    }

    static boolean window(ServerPlayer p, BlockPos pos) {
        if (Houses.inHome(p,pos)) return true;
        for (var side : Direction.Plane.HORIZONTAL) if (Houses.inHome(p,pos.relative(side))) return true;
        return false;
    }

    private static boolean go(ServerPlayer p, Mob m, BlockPos place) {
        for (var side : Direction.Plane.HORIZONTAL) {
            BlockPos dest = place.relative(side);
            if (!p.level().hasChunkAt(dest) || !Houses.inHome(p,dest)) continue;
            var path = m.getNavigation().createPath(dest,0);
            if (path == null || !path.canReach() || !m.getNavigation().moveTo(path,0.75)) continue;
            start(m,"visiting",200);
            return true;
        }
        return false;
    }

    /** A setting can be occupied by just one guest. Only a host at home calls neighbours to the window. */
    static void welcome(ServerLevel level, BlockPos at, CompoundTag site, boolean seat) {
        if (level.getGameTime()%40 != 0 || !site.hasUUID("owner")) return;
        var p = Characters.awake(level.getServer(),site.getUUID("owner"));
        if (p == null || p.level() != level || !Houses.inHome(p,p.blockPosition())
                || !has(p,seat ? "hosting.lay_the_table" : "hosting.light_in_the_window")
                || !(seat ? Houses.inHome(p,at) : window(p,at))) return;
        var chosen = site.hasUUID("guest") ? site.getUUID("guest") : null;
        for (var m : level.getEntitiesOfClass(Mob.class,new AABB(at).inflate(12))) {
            boolean same = m.getUUID().equals(chosen);
            if (chosen != null && !same || !guest(p,m) || !same && (active(m,"visiting") || active(m,"seated"))) continue;
            if (Houses.inHome(p,m.blockPosition()) && (!seat || m.position().closerThan(at.getCenter(),1.9))) {
                if (!seat) continue;
                m.getNavigation().stop();
                m.setPose(Pose.SITTING);
                start(m,"seated",60);
            } else if (!go(p,m,at)) continue;
            if (seat) {
                if (!same) {
                    site.putUUID("guest",m.getUUID());
                    FieldMarks.get(level).setDirty();
                }
                return;
            }
        }
        if (chosen != null) {
            site.remove("guest");
            FieldMarks.get(level).setDirty();
        }
    }

    static int index(ListTag list, UUID id) {
        for (int i=0; i<list.size(); i++) {
            var row = list.getCompound(i);
            if (row.hasUUID("id") && row.getUUID("id").equals(id)) return i;
        }
        return -1;
    }

    private static boolean mayInvite(PerkAction c) {
        if (!guest(c.p,c.mob) || !c.p.hasLineOfSight(c.mob)) return false;
        var list = c.data.getList(GUESTS,Tag.TAG_COMPOUND);
        if (index(list,c.mob.getUUID()) >= 0) return true;
        var bed = Houses.homeBed(c.p,c.l.dimension()).orElse(null);
        return bed != null && bed.closerThan(c.mob.blockPosition(),32) && list.size()<4
                && LocalSky.ticksToDuskAt(c.l,bed)>0 && !Houses.inHome(c.p,c.mob.blockPosition());
    }

    static boolean toggle(ListTag list, UUID id, BlockPos bed, String dim, long dusk) {
        int i = index(list,id);
        if (i >= 0) { list.remove(i); return true; }
        if (list.size() >= 4 || bed == null) return false;
        var row = new CompoundTag();
        row.putUUID("id",id);
        row.putLong("bed",bed.asLong());
        row.putString("dim",dim);
        row.putLong("dusk",dusk);
        list.add(row);
        return true;
    }

    private static boolean invite(PerkAction c) {
        var list = c.data.getList(GUESTS,Tag.TAG_COMPOUND);
        var bed = Houses.homeBed(c.p,c.l.dimension()).orElse(null);
        long dusk = bed == null ? 0 : c.l.getDayTime()+LocalSky.ticksToDuskAt(c.l,bed);
        if (!toggle(list,c.mob.getUUID(),bed,c.l.dimension().location().toString(),dusk)) return false;
        c.data.put(GUESTS,list);
        return c.say(label(c.mob)+(index(list,c.mob.getUUID()) < 0 ? " · invitation withdrawn" : " · invited for dusk"));
    }

    private static void dusk(ServerPlayer p) {
        var data = state(p);
        if (!data.contains(GUESTS)) return;
        var list = data.getList(GUESTS,Tag.TAG_COMPOUND);
        var level = p.serverLevel();
        var bed = Houses.homeBed(p,level.dimension()).orElse(null);
        for (int i=list.size()-1; i>=0; i--) {
            var row = list.getCompound(i);
            long delay = level.getDayTime()-row.getLong("dusk");
            if (delay < 0) continue;
            if (delay > 2400 || !row.hasUUID("id")) { list.remove(i); continue; }
            if (bed == null || !row.getString("dim").equals(level.dimension().location().toString())
                    || row.getLong("bed") != bed.asLong() || !LocalSky.isNightAt(level,bed) || !Houses.inHome(p,p.blockPosition())
                    || !(level.getEntity(row.getUUID("id")) instanceof Mob m) || !guest(p,m) || !bed.closerThan(m.blockPosition(),40)) continue;
            if (Houses.inHome(p,m.blockPosition()) || go(p,m,bed)) {
                list.remove(i);
                Cue.done(level,m.blockPosition());
                award(p,"dinner_party");
            }
        }
        if (list.isEmpty()) data.remove(GUESTS);
    }

    public static boolean atDinner(Mob m) {
        return m.getTarget() == null && (active(m,"seated") || active(m,"visiting") && !m.getNavigation().isDone());
    }

    public static boolean defending(Mob m) { return RegularGuests.defending(m); }

    /** Called by a registered resident once a second, never by a right-click or a container. */
    public static void visit(Mob m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        RegularGuests.check(m);
        var homes = HouseData.get(level.getServer());
        String dim = level.dimension().location().toString();
        var ids = homes.ownersInRooms(dim,m.blockPosition());
        var visits = INSIDE.get(m);
        long now = level.getGameTime();
        if (visits != null) {
            var entries = visits.entrySet().iterator();
            while (entries.hasNext()) {
                var row = entries.next();
                if (ids.contains(row.getKey())) continue;
                entries.remove();
                var p = Characters.awake(level.getServer(),row.getKey());
                if (row.getValue()!=Long.MAX_VALUE && now-row.getValue() >= 100 && p != null && has(p,WELCOME_MAT)) departure(p,m);
            }
        }
        for (var id : ids) {
            var p = Characters.awake(level.getServer(),id);
            if (p==null || visits!=null && visits.containsKey(id)) continue;
            MannersPerks.ring(p,m);
            boolean welcome=has(p,WELCOME_MAT) && FieldSociety.host!=null && FieldSociety.host.guest(p,m,0);
            if (welcome || has(p,MannersPerks.DOORBELL))
                INSIDE.computeIfAbsent(m,key -> new HashMap<>()).put(id,welcome?now:Long.MAX_VALUE);
        }
        if (visits != null && visits.isEmpty()) INSIDE.remove(m);
    }

    private static void departure(ServerPlayer p, Mob guest) {
        long today = WorldCalendar.today(p.server);
        var log = state(p).getCompound(VISITS);
        if (log.getLong("day") != today) log = new CompoundTag();
        String name = guest.getUUID().toString();
        if (log.contains(name) || FieldSociety.host == null || !FieldSociety.host.guest(p,guest,3)) return;
        log.putLong("day",today);
        log.putBoolean(name,true);
        state(p).put(VISITS,log);
        guest.level().broadcastEntityEvent(guest,(byte)14);
        award(p,"welcome_mat");
    }

    static void award(ServerPlayer p, String id) {
        ExileXp.awardFirst(p,Skill.named("hosting"),4.0,id+":"+WorldCalendar.today(p.server));
    }
}
