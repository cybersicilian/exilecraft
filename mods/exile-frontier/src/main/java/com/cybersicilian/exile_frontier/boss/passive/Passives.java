package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * A boss's {@link Passive}s, run together: ticked while the boss is not held ({@link Stance#of}), saved under one key
 * (each passive in its own compound, by its place in the list) and ended with the fight.
 */
public final class Passives {
    public static final Passives NONE = new Passives(List.of());
    private final List<Passive> list;
    private boolean ended;

    public Passives(List<Passive> list) {
        this.list = List.copyOf(list);
    }

    public boolean isEmpty() {
        return list.isEmpty();
    }

    public void tick(FrontierBoss boss, ServerLevel level) {
        Stance stance = Stance.of(boss);
        if (stance == null || ended) return;
        for (Passive p : list) p.tick(boss, level, stance);
    }

    /** Ends every passive, once. */
    public void end(FrontierBoss boss, ServerLevel level, boolean won) {
        if (ended) return;
        ended = true;
        for (Passive p : list) p.end(boss, level, won);
    }

    public void save(CompoundTag tag, String key) {
        if (list.isEmpty()) return;
        CompoundTag out = new CompoundTag();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = new CompoundTag();
            list.get(i).save(one);
            if (!one.isEmpty()) out.put(Integer.toString(i), one);
        }
        tag.put(key, out);
    }

    public void load(CompoundTag tag, String key) {
        CompoundTag in = tag.getCompound(key);
        for (int i = 0; i < list.size(); i++) list.get(i).load(in.getCompound(Integer.toString(i)));
    }
}
