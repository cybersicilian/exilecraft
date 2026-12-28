package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/** Saved timers belong to the stone. This server-thread index holds no world or machine references. */
public final class CairnSpawns {
    private static final String KEY="cairn_spawn_";
    private static final Map<ServerLevel,Index> ACTIVE=new WeakHashMap<>();
    private static final long[] NO_TIMERS={};
    private record Field(int radius, long[] timers, int bound) {
        int count(long now) { return bound>0 ? bound : RitualRules.active(timers,now); }
    }
    private record Pair(Field battle, Field peace) {}

    private static final class Index {
        final Map<BlockPos,Pair> fields=new HashMap<>();
        long checked=Long.MIN_VALUE;
        final Long2IntOpenHashMap battles=new Long2IntOpenHashMap();
        boolean dirty=true;
        long expires=Long.MAX_VALUE;

        // Rebuild on the one-second Cairn pulse, never scan distant stones for each spawning chunk.
        void rebuild(long now) {
            battles.clear();
            expires=Long.MAX_VALUE;
            fields.forEach((p,pair) -> {
                Field b=pair.battle;
                if (b==null) return;
                for (long t:b.timers) if (t>now) expires=Math.min(expires,t);
                if (pair.peace!=null) for (long t:pair.peace.timers) if (t>now) expires=Math.min(expires,t);
                int stacks=b.count(now);
                if (pair.peace!=null && pair.peace.radius>=b.radius)
                    stacks-=pair.peace.count(now);
                if (stacks<=0) return;
                int r=b.radius;
                for (int x=(p.getX()-r)>>4;x<=(p.getX()+r)>>4;x++)
                    for (int z=(p.getZ()-r)>>4;z<=(p.getZ()+r)>>4;z++) {
                        int dx=p.getX()-Math.clamp(p.getX(),x*16,x*16+15);
                        int dz=p.getZ()-Math.clamp(p.getZ(),z*16,z*16+15);
                        if (dx*dx+dz*dz<=r*r) battles.addTo(ChunkPos.asLong(x,z),stacks);
                    }
            });
            dirty=false;
        }
    }

    private CairnSpawns() {}

    // One signed balance keeps opposing permanent stacks from trapping a Cairn at both caps.
    private static final String BOUND=KEY+"bound", PAUSED=KEY+"paused";

    static int bound(FormedMachine m) {
        return StarAura.charged(m) ? Math.clamp(m.data().getInt(BOUND),-3,3) : 0;
    }

    static boolean paused(FormedMachine m) { return m.data().getBoolean(PAUSED); }

    static boolean full(FormedMachine m,Action action) {
        return bound(m)==(action==Action.BATTLE ? 3 : -3);
    }

    static void release(FormedMachine m) {
        m.data().remove(BOUND);
        m.data().remove(PAUSED);
        remove(m);
    }

    /** Capture only live stacks on insertion or when loading a charged save with timed rites. */
    private static void sustain(FormedMachine m) {
        var data=m.data();
        if (!data.contains(KEY+"battle") && !data.contains(KEY+"peace")) return;
        int n=RitualRules.balance(data.getLongArray(KEY+"battle"),data.getLongArray(KEY+"peace"),
                m.level().getGameTime());
        for (String key:new String[]{KEY+"battle",KEY+"peace"}) {
            data.remove(key);
            data.remove(key+"_range");
        }
        data.putInt(BOUND,n);
        m.changed();
    }

    static void cast(FormedMachine m, Spell spell) {
        if (StarAura.charged(m)) {
            sustain(m);
            m.data().putInt(BOUND,RitualRules.shift(bound(m),spell.action()==Action.BATTLE));
        } else {
            String key=KEY+spell.action().key();
            long expires=m.level().getGameTime()+20L*spell.seconds();
            m.data().putLongArray(key,RitualRules.stack(m.data().getLongArray(key),expires));
            m.data().putInt(key+"_range",spell.radius());
        }
        m.changed();
        refresh(m);
    }

    private static Field read(FormedMachine m, Action action) {
        String key=KEY+action.key();
        long[] times=m.data().getLongArray(key);
        if (RitualRules.active(times,m.level().getGameTime())==0) {
            m.data().remove(key);
            m.data().remove(key+"_range");
            return null;
        }
        return new Field(Math.clamp(m.data().getInt(key+"_range"),1,48),times,0);
    }

    static int count(FormedMachine m,Action action) {
        if (StarAura.charged(m)) return Math.max(0,action==Action.BATTLE ? bound(m) : -bound(m));
        return RitualRules.active(m.data().getLongArray(KEY+action.key()),m.level().getGameTime());
    }

    static void refresh(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !m.data().contains(BOUND)
                && !m.data().contains(KEY+"battle") && !m.data().contains(KEY+"peace")) return;
        Pair pair;
        if (StarAura.charged(m)) {
            sustain(m);
            int n=bound(m);
            Action action=n>0 ? Action.BATTLE : Action.PEACE;
            var rules=HeartbloodLayout.rules();
            int tier=m.data().getInt("cairn_tier");
            var focus=rules==null ? null : rules.rites().stream().filter(r -> r.action()==action).findFirst().orElse(null);
            boolean pause=n!=0 && (focus==null || tier<focus.minimum());
            if (pause!=paused(m)) {
                m.data().putBoolean(PAUSED,pause);
                m.changed();
            }
            if (pause || n==0) {
                remove(m);
                if (n==0) m.data().remove(BOUND);
                return;
            }
            int radius=focus.pattern().power(tier-focus.minimum()+1).radius();
            var field=new Field(radius,NO_TIMERS,Math.abs(n));
            pair=n>0 ? new Pair(field,null) : new Pair(null,field);
        } else {
            pair=new Pair(read(m,Action.BATTLE),read(m,Action.PEACE));
            if (pair.battle==null && pair.peace==null) {
                remove(m);
                m.changed();
                return;
            }
        }
        Index index=ACTIVE.computeIfAbsent(level,l -> new Index());
        index.dirty|=!pair.equals(index.fields.put(m.controllerPos().above(),pair));
    }

    static void remove(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        Index index=ACTIVE.get(level);
        if (index!=null && index.fields.remove(m.controllerPos().above())!=null) index.dirty=true;
    }

    private static Index index(ServerLevel level) {
        Index index=ACTIVE.get(level);
        if (index==null) return null;
        if (index.checked!=level.getGameTime()) {
            index.checked=level.getGameTime();
            index.dirty|=index.fields.keySet().removeIf(p -> !level.hasChunkAt(p));
            if (index.fields.isEmpty()) {
                ACTIVE.remove(level);
                return null;
            }
        }
        return index;
    }

    /** Upper bound for a chunk. Each actual bonus position is checked against the exact sphere. */
    public static int attempts(ServerLevel level,ChunkPos chunk) {
        Index index=index(level);
        if (index==null) return 1;
        if (index.dirty || level.getGameTime()>=index.expires) index.rebuild(level.getGameTime());
        return RitualRules.factor(index.battles.get(chunk.toLong()));
    }

    private static int strength(Field field,double squared,long now) {
        return field!=null && squared<=field.radius*field.radius ? field.count(now) : 0;
    }

    static int pressure(ServerLevel level, BlockPos pos) {
        Index index=index(level);
        if (index==null) return 0;
        int total=0;
        long now=level.getGameTime();
        for (var entry:index.fields.entrySet()) {
            double d=entry.getKey().distSqr(pos);
            Pair pair=entry.getValue();
            total+=strength(pair.battle,d,now)-strength(pair.peace,d,now);
        }
        return total;
    }

    public static boolean bonus(ServerLevel level,BlockPos pos,int roll) {
        return roll<RitualRules.factor(pressure(level,pos));
    }

    static void checkPeace(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType()!=MobSpawnType.NATURAL ||
                event.getEntity().getType().getCategory()!=MobCategory.MONSTER) return;
        var level=event.getLevel().getLevel();
        int divisor=RitualRules.factor(-pressure(level,event.getEntity().blockPosition()));
        if (divisor>1 && level.random.nextInt(divisor)!=0)
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }
}
