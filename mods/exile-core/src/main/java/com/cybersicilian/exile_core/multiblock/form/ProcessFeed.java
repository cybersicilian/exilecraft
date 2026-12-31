package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.nbt.CompoundTag;

/**
 * Position of the batch waiting on a timed bed. The server latches only on a
 * change of state or deadline. This is a drawing coordinate, never a credit
 * towards the following cut. A successful payment retires it immediately.
 */
public final class ProcessFeed {
    private static final String KEY="process_feed";
    private ProcessFeed() {}

    /** Call after the owner has actually changed the bed. */
    public static void stock(FormedMachine m, int count) {
        var data=m.data();
        if (count<=0) {
            cleared(data);
        } else if (!data.contains(KEY)) {
            data.put(KEY,new CompoundTag());
            if (m instanceof FormedMasterBlockEntity master)
                master.body().refreshState(master);
        }
    }

    static void cleared(CompoundTag data) {
        data.remove(KEY);
    }

    static boolean observe(CompoundTag data, long tick, boolean moving) {
        if (!data.contains(KEY)) return false;
        var feed=data.getCompound(KEY);
        long due=data.getLong("next");
        if (feed.getBoolean("running")==moving && (!moving || feed.getLong("due")==due)) return false;
        float position=position(feed,tick,0);
        feed.putFloat("fraction",position);
        feed.putBoolean("running",moving);
        feed.putLong("time",tick);
        feed.putLong("due",due);
        return true;
    }

    private static float position(CompoundTag feed,long tick,float partial) {
        float at=Math.clamp(feed.getFloat("fraction"),0f,1f);
        if (!feed.getBoolean("running")) return at;
        long start=feed.getLong("time"), due=feed.getLong("due");
        if (tick<start) return at;
        if (due<=start || tick>=due) return 1;
        return at+(1-at)*Math.clamp(((tick-start)+partial)/(due-start),0f,1f);
    }

    /** Older worlds without a captured bed use their existing service timer. */
    public static float at(CompoundTag data, long tick, float partial, boolean moving) {
        if (data.contains(KEY)) return position(data.getCompound(KEY),tick,partial);
        int duration=data.getInt("period");
        if (duration<1) duration=data.getInt("cycle_ticks");
        if (!moving || duration<1) return 0;
        return Math.clamp(1-(data.getLong("next")-tick-partial)/duration,0f,1f);
    }
}
