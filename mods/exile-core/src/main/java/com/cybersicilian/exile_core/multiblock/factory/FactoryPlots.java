package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.factory.FactoryLayout;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Cell;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Size;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every factory interior in the world, saved with the overworld ({@code data/exile_core_factory_plots.dat}). A plot
 * is numbered once and never reused; its room keeps the size it was built at, wherever its controller is carried
 * (the number travels on the controller's item). The plot also remembers where its building stands now (its anchor),
 * where the way out lands, whether its doorway is open, and which of its wall cells hold ports.
 */
public final class FactoryPlots extends SavedData {
    private static final String NAME = "exile_core_factory_plots";
    private static final Factory<FactoryPlots> FACTORY = new Factory<>(FactoryPlots::new, FactoryPlots::load);

    /** One interior. {@code anchorDim} and {@code anchor} are where its controller stands; null before it first formed. */
    public static final class Plot {
        public final int number;
        public final Size size;
        boolean built;
        boolean open;
        @Nullable ResourceKey<Level> anchorDim;
        @Nullable BlockPos anchor;
        @Nullable BlockPos exit;
        final Set<BlockPos> ports = new HashSet<>();

        Plot(int number, Size size) {
            this.number = number;
            this.size = size;
        }

        public Cell origin() { return FactoryLayout.plotOrigin(number); }

        public BlockPos interiorMin() { return block(FactoryLayout.interiorMin(origin())); }

        public BlockPos interiorMax() { return block(FactoryLayout.interiorMax(origin(), size)); }

        public boolean open() { return open; }

        @Nullable public ResourceKey<Level> anchorDim() { return anchorDim; }

        @Nullable public BlockPos anchor() { return anchor; }

        /** Where a player leaving through a closed door lands: outside the building's door, or null. */
        @Nullable public BlockPos exit() { return exit; }

        /** Whether a position is inside this plot's walls, walls included. */
        public boolean contains(BlockPos p) {
            BlockPos a = interiorMin().offset(-1, -1, -1), b = interiorMax().offset(1, 1, 1);
            return p.getX() >= a.getX() && p.getX() <= b.getX() && p.getY() >= a.getY() && p.getY() <= b.getY()
                    && p.getZ() >= a.getZ() && p.getZ() <= b.getZ();
        }
    }

    private final Map<Integer, Plot> plots = new HashMap<>();
    private int next;

    public static FactoryPlots get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static BlockPos block(Cell c) { return new BlockPos(c.x(), c.y(), c.z()); }

    /** A new plot with a room of this size. */
    public Plot allocate(Size size) {
        Plot p = new Plot(next++, size);
        plots.put(p.number, p);
        setDirty();
        return p;
    }

    public Optional<Plot> plot(int number) { return Optional.ofNullable(plots.get(number)); }

    /** The plot whose walls hold this factory-dimension position. */
    public Optional<Plot> plotAt(BlockPos p) {
        if (p.getX() < 0 || p.getZ() < 0) return Optional.empty();
        int col = p.getX() / FactoryLayout.PLOT_SPACING, row = p.getZ() / FactoryLayout.PLOT_SPACING;
        if (col >= FactoryLayout.PLOTS_PER_ROW) return Optional.empty();
        Plot plot = plots.get(row * FactoryLayout.PLOTS_PER_ROW + col);
        return plot != null && plot.contains(p) ? Optional.of(plot) : Optional.empty();
    }

    void markBuilt(Plot p) { p.built = true; setDirty(); }

    void anchor(Plot p, ResourceKey<Level> dim, BlockPos controller, @Nullable BlockPos exit) {
        p.anchorDim = dim;
        p.anchor = controller.immutable();
        p.exit = exit == null ? null : exit.immutable();
        setDirty();
    }

    void setOpen(Plot p, boolean open) {
        if (p.open != open) { p.open = open; setDirty(); }
    }

    void setPorts(Plot p, Set<BlockPos> ports) {
        p.ports.clear();
        p.ports.addAll(ports);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("next", next);
        ListTag list = new ListTag();
        for (Plot p : plots.values()) {
            CompoundTag e = new CompoundTag();
            e.putInt("n", p.number);
            e.putIntArray("size", new int[] {p.size.width(), p.size.height(), p.size.depth()});
            e.putBoolean("built", p.built);
            e.putBoolean("open", p.open);
            if (p.anchorDim != null && p.anchor != null) {
                e.putString("dim", p.anchorDim.location().toString());
                e.putLong("anchor", p.anchor.asLong());
            }
            if (p.exit != null) e.putLong("exit", p.exit.asLong());
            ListTag ports = new ListTag();
            for (BlockPos q : p.ports) ports.add(LongTag.valueOf(q.asLong()));
            e.put("ports", ports);
            list.add(e);
        }
        tag.put("plots", list);
        return tag;
    }

    private static FactoryPlots load(CompoundTag tag, HolderLookup.Provider registries) {
        FactoryPlots d = new FactoryPlots();
        d.next = tag.getInt("next");
        for (Tag t : tag.getList("plots", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            int[] s = e.getIntArray("size");
            if (s.length != 3) continue;
            Plot p = new Plot(e.getInt("n"), new Size(s[0], s[1], s[2]));
            p.built = e.getBoolean("built");
            p.open = e.getBoolean("open");
            if (e.contains("dim")) {
                ResourceLocation dim = ResourceLocation.tryParse(e.getString("dim"));
                if (dim != null) {
                    p.anchorDim = ResourceKey.create(Registries.DIMENSION, dim);
                    p.anchor = BlockPos.of(e.getLong("anchor"));
                }
            }
            if (e.contains("exit")) p.exit = BlockPos.of(e.getLong("exit"));
            for (Tag q : e.getList("ports", Tag.TAG_LONG)) p.ports.add(BlockPos.of(((LongTag) q).getAsLong()));
            d.plots.put(p.number, p);
            d.next = Math.max(d.next, p.number + 1);
        }
        return d;
    }
}
