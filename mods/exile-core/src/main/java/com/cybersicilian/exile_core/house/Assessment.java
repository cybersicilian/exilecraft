package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.Aesthetics;
import net.minecraft.nbt.CompoundTag;

/**
 * What a Realtor made of one room of a home, kept with the house. A rescan finds the room again by its bounds.
 *
 * @param bounds      the room's inclusive bounds when it was seen
 * @param looks       what its decoration counted for then ({@link com.cybersicilian.exile.rules.RoomScore#looks})
 * @param fingerprint the room's summary then, so a room that has changed can be told from one that hasn't
 */
public record Assessment(int[] bounds, Aesthetics.Verdict verdict, double looks, String fingerprint) {
    /** Whether {@code other} bounds are this room's: they share at least half of the larger. */
    boolean fits(int[] other) {
        if (bounds.length < 6 || other.length < 6) return false;
        long shared = 1, mine = 1, theirs = 1;
        for (int i = 0; i < 3; i++) {
            shared *= Math.max(0, Math.min(bounds[i + 3], other[i + 3]) - Math.max(bounds[i], other[i]) + 1);
            mine *= bounds[i + 3] - bounds[i] + 1;
            theirs *= other[i + 3] - other[i] + 1;
        }
        return 2 * shared >= Math.max(mine, theirs);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("bounds", bounds);
        t.putString("grade", verdict.grade().id());
        t.putString("praise", verdict.praise().id());
        t.putString("fault", verdict.fault().id());
        t.putDouble("looks", looks);
        t.putString("room", fingerprint);
        return t;
    }

    static Assessment load(CompoundTag t) {
        return new Assessment(t.getIntArray("bounds"), new Aesthetics.Verdict(
                Aesthetics.Grade.byId(t.getString("grade")).orElse(Aesthetics.Grade.BARE),
                Aesthetics.Aspect.byId(t.getString("praise")).orElse(Aesthetics.Aspect.NONE),
                Aesthetics.Aspect.byId(t.getString("fault")).orElse(Aesthetics.Aspect.NONE)), t.getDouble("looks"), t.getString("room"));
    }
}
