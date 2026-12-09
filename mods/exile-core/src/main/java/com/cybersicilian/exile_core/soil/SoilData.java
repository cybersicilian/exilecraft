package com.cybersicilian.exile_core.soil;

import com.cybersicilian.exile.rules.SoilNutrients;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The soils a crop, a tree or an amendment has touched, per level (#2501), saved as {@code data/exile_core_soil.dat}.
 * An untouched soil holds its table base and is not stored. Each entry is one packed long: nitrogen, phosphorus and
 * potassium in thousandths (10 bits each), then the game time it was last written (34 bits), so recovery since then
 * is worked out when it is next read ({@link SoilFertility#nutrients}).
 */
public final class SoilData extends SavedData {
    private static final String NAME = "exile_core_soil";
    private static final Factory<SoilData> FACTORY = new Factory<>(SoilData::new, SoilData::load);
    private static final int SCALE = 1000;
    private static final long TICK_MASK = (1L << 34) - 1;

    /** What was stored at a soil, and when. */
    public record Stored(SoilNutrients nutrients, long tick) {}

    private final Map<Long, Long> soils = new HashMap<>();

    public static SoilData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    @Nullable
    public Stored get(BlockPos pos) {
        Long packed = soils.get(pos.asLong());
        return packed == null ? null : unpack(packed);
    }

    public void put(BlockPos pos, SoilNutrients n, long tick) {
        Long before = soils.put(pos.asLong(), pack(n, tick));
        if (before == null || before != pack(n, tick)) setDirty();
    }

    public void forget(BlockPos pos) {
        if (soils.remove(pos.asLong()) != null) setDirty();
    }

    public int size() { return soils.size(); }

    static long pack(SoilNutrients n, long tick) {
        return (part(n.nitrogen()) << 54) | (part(n.phosphorus()) << 44) | (part(n.potassium()) << 34) | (tick & TICK_MASK);
    }

    static Stored unpack(long v) {
        return new Stored(new SoilNutrients(unpart(v >>> 54), unpart(v >>> 44), unpart(v >>> 34)), v & TICK_MASK);
    }

    private static long part(double x) { return Math.round(Math.max(0, Math.min(1, x)) * SCALE) & 0x3FF; }

    private static double unpart(long bits) { return Math.min(SCALE, bits & 0x3FF) / (double) SCALE; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] flat = new long[soils.size() * 2];
        int i = 0;
        for (Map.Entry<Long, Long> e : soils.entrySet()) {
            flat[i++] = e.getKey();
            flat[i++] = e.getValue();
        }
        tag.put("soils", new LongArrayTag(flat));
        return tag;
    }

    private static SoilData load(CompoundTag tag, HolderLookup.Provider registries) {
        SoilData data = new SoilData();
        long[] flat = tag.getLongArray("soils");
        for (int i = 0; i + 1 < flat.length; i += 2) data.soils.put(flat[i], flat[i + 1]);
        return data;
    }
}
