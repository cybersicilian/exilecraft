package com.cybersicilian.exile_core.tongue;

import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile.rules.names.Tongue;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** What one character has learned of each tongue by ear and by eye (kept through death, as the Library is). */
public final class TongueStudy implements INBTSerializable<CompoundTag> {
    private final Map<String, Double> points = new TreeMap<>();

    public double points(String tongue) { return points.getOrDefault(tongue, 0.0); }

    public void add(String tongue, double more) { points.merge(tongue, more, (a, b) -> Math.min(Fluency.FULL, a + b)); }

    /** The most studied of a tongue's kin. */
    public double kin(Tongue t) { return t.kin().stream().mapToDouble(this::points).max().orElse(0); }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        points.forEach(t::putDouble);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        points.clear();
        for (String k : tag.getAllKeys()) points.put(k, tag.getDouble(k));
    }
}
