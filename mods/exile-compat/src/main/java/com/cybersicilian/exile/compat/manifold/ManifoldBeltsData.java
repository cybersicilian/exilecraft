package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.belt.BeltBody;
import io.github.stainlessstasis.manifold.rules.FactoryBelt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What {@link ManifoldBelts} knows of Create's belts, kept with the world (#2626 item 4) so a restart loses none of it:
 * each belt frozen as its chunk unloaded, each belt's two ends (the links that join the lines at them), and the belts
 * whose cargo is with the engine now (they hold still). Saved on the overworld's data as {@code exile_manifold_belts}.
 */
final class ManifoldBeltsData extends SavedData {
    private static final String NAME = "exile_manifold_belts";

    /** A belt's two ends, by its controller. */
    record Ends(BlockPos head, BlockPos tail) {}

    final Map<GlobalPos, ManifoldBelts.Frozen> frozen = new LinkedHashMap<>();
    final Map<GlobalPos, Ends> ends = new LinkedHashMap<>();
    /** Belts whose cargo is with the engine, and the line they went with. */
    final Map<GlobalPos, String> handed = new LinkedHashMap<>();

    static ManifoldBeltsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ManifoldBeltsData::new, ManifoldBeltsData::load, null), NAME);
    }

    /** Reads saved belt data (the restart path; GameTests round-trip through it). */
    static ManifoldBeltsData load(CompoundTag tag, HolderLookup.Provider registries) {
        ManifoldBeltsData d = new ManifoldBeltsData();
        for (Tag t : tag.getList("frozen", Tag.TAG_COMPOUND)) {
            ManifoldBelts.Frozen f = frozen((CompoundTag) t);
            if (f != null) d.frozen.put(f.controller(), f);
        }
        for (Tag t : tag.getList("ends", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            GlobalPos at = global(c);
            if (at != null) d.ends.put(at, new Ends(pos(c, "head"), pos(c, "tail")));
        }
        for (Tag t : tag.getList("handed", Tag.TAG_COMPOUND)) {
            GlobalPos at = global((CompoundTag) t);
            if (at != null) d.handed.put(at, ((CompoundTag) t).getString("line"));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag fs = new ListTag();
        for (ManifoldBelts.Frozen f : frozen.values()) fs.add(write(f));
        ListTag es = new ListTag();
        ends.forEach((at, e) -> {
            CompoundTag c = global(at);
            c.put("head", NbtUtils.writeBlockPos(e.head()));
            c.put("tail", NbtUtils.writeBlockPos(e.tail()));
            es.add(c);
        });
        ListTag hs = new ListTag();
        handed.forEach((at, line) -> {
            CompoundTag c = global(at);
            c.putString("line", line);
            hs.add(c);
        });
        tag.put("frozen", fs);
        tag.put("ends", es);
        tag.put("handed", hs);
        return tag;
    }

    private static CompoundTag write(ManifoldBelts.Frozen f) {
        CompoundTag c = global(f.controller());
        c.putInt("length", f.length());
        c.putString("body", f.body().id());
        c.putDouble("rpm", f.rpm());
        c.putBoolean("forward", f.forward());
        c.put("head", NbtUtils.writeBlockPos(f.head()));
        c.put("tail", NbtUtils.writeBlockPos(f.tail()));
        if (f.good() != null) c.putString("good", BuiltInRegistries.ITEM.getKey(f.good()).toString());
        c.putBoolean("mixed", f.mixed());
        ListTag parcels = new ListTag();
        for (FactoryBelt.Parcel p : f.carried()) {
            CompoundTag pc = new CompoundTag();
            pc.putInt("count", p.count);
            pc.putDouble("at", p.at);
            parcels.add(pc);
        }
        c.put("carried", parcels);
        if (f.wire() != null) {
            CompoundTag w = new CompoundTag();
            w.put("pulley", NbtUtils.writeBlockPos(f.wire().pulley()));
            w.putInt("setpoint", f.wire().setpoint());
            if (f.wire().beam()) w.putBoolean("beam", true);
            if (f.wire().from() != null) w.put("from", NbtUtils.writeBlockPos(f.wire().from()));
            c.put("wire", w);
        }
        return c;
    }

    private static @Nullable ManifoldBelts.Frozen frozen(CompoundTag c) {
        GlobalPos at = global(c);
        BeltBody body = BeltBody.byId(c.getString("body")).orElse(null);
        if (at == null || body == null) return null;
        Item good = null;
        if (c.contains("good")) {
            ResourceLocation id = ResourceLocation.tryParse(c.getString("good"));
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null; // its good is gone: it stays as it stood
            good = BuiltInRegistries.ITEM.get(id);
        }
        List<FactoryBelt.Parcel> carried = new ArrayList<>();
        for (Tag t : c.getList("carried", Tag.TAG_COMPOUND)) {
            CompoundTag pc = (CompoundTag) t;
            carried.add(new FactoryBelt.Parcel(pc.getInt("count"), pc.getDouble("at")));
        }
        CompoundTag w = c.getCompound("wire");
        ManifoldBelts.Wire wire = c.contains("wire", Tag.TAG_COMPOUND) ? new ManifoldBelts.Wire(pos(w, "pulley"), w.getInt("setpoint"),
                w.getBoolean("beam"), w.contains("from") ? pos(w, "from") : null) : null;
        return new ManifoldBelts.Frozen(at, c.getInt("length"), body, c.getDouble("rpm"), c.getBoolean("forward"),
                pos(c, "head"), pos(c, "tail"), good, c.getBoolean("mixed"), carried, wire);
    }

    private static CompoundTag global(GlobalPos at) {
        CompoundTag c = new CompoundTag();
        c.putString("dim", at.dimension().location().toString());
        c.put("pos", NbtUtils.writeBlockPos(at.pos()));
        return c;
    }

    private static @Nullable GlobalPos global(CompoundTag c) {
        ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
        return dim == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), pos(c, "pos"));
    }

    private static BlockPos pos(CompoundTag c, String key) {
        return NbtUtils.readBlockPos(c, key).orElse(BlockPos.ZERO);
    }
}
