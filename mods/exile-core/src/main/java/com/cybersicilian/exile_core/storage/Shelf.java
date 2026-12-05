package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.Shows.Shown;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A shelf where things are kept in sight (Ian, 2026-12-02: "Things like the workbench should have storage space
 * underneath and show items on their shelves"): a few places of one stack each, standing where they lie. It keeps the
 * chest rule (items only), it is used by pointing at its part (what you hold goes on the place you point at, an empty
 * hand takes the nearest stack to it; {@link Places}), and it is reached as any container: the recipe rack, hoppers
 * and funnels, and {@code NearbyStorage} once its block is in {@code #exile_core:items_only}. A block entity keeps one,
 * saves it under {@link #KEY} and draws {@link #shown()} through {@code part/Shows}.
 */
public final class Shelf extends SimpleContainer implements ItemsOnly {
    public static final String KEY = "Shelf";

    /**
     * Where a shelf's places are, with the block facing north: the part you point at to use it, each place's foot (where
     * what stands there meets the board) in texels, and the scale things stand at.
     */
    public record Layout(Part part, List<Vec3> feet, float scale) {
        public Layout { feet = List.copyOf(feet); }

        public int size() { return feet.size(); }

        /** The middle of what stands in place {@code i}, in texels. */
        public Vec3 middle(int i) { return feet.get(i).add(0, 8 * scale, 0); }

        /**
         * The places by how near they are to a point (texels, facing north), nearest first. Depth counts a quarter as
         * much as height or width: you reach the back by pointing above what stands in front.
         */
        public List<Integer> byNearness(Vec3 at) {
            return IntStream.range(0, size()).boxed().sorted(Comparator.comparingDouble(i -> {
                Vec3 m = middle(i);
                double dx = m.x - at.x, dy = m.y - at.y, dz = (m.z - at.z) / 4;
                return dx * dx + dy * dy + dz * dz;
            })).toList();
        }
    }

    private final Layout layout;
    /** {@link #shown()} as last worked out: a bench draws it every frame, so it is rebuilt only when the shelf changes. */
    private List<Shown> shown;

    /** {@code changed}: the owner saves and tells clients (what stands on a shelf is drawn). */
    public Shelf(Layout layout, Runnable changed) {
        super(layout.size());
        this.layout = layout;
        addListener(c -> changed.run());
    }

    public Layout layout() { return layout; }

    @Override
    public void setChanged() {
        shown = null;
        super.setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) { return !StorageRules.refusedInItemStorage(stack); }

    /**
     * A hand at the shelf, pointing at {@code at} (texels, facing north): what it holds goes on the nearest place that
     * takes it, an empty hand takes the nearest stack. Returns false when nothing moved (a full shelf, a block the
     * chest rule refuses, an empty shelf).
     */
    public boolean use(Player player, ItemStack held, Vec3 at) {
        List<Integer> near = layout.byNearness(at);
        if (!held.isEmpty()) return Places.put(this, near.get(0), held, player) > 0;
        for (int i : near) {
            if (getItem(i).isEmpty()) continue;
            player.getInventory().placeItemBackInInventory(removeItem(i, getItem(i).getCount()));
            return true;
        }
        return false;
    }

    /** What stands on the shelf: one of each stack, with a copy or two behind it as it fills, each turned a little. */
    public List<Shown> shown() {
        if (shown == null) shown = List.copyOf(lay());
        return shown;
    }

    private List<Shown> lay() {
        List<Shown> out = new ArrayList<>();
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack s = getItem(i);
            if (s.isEmpty()) continue;
            Vec3 m = layout.middle(i);
            int more = Math.min(2, (s.getCount() - 1) * 3 / Math.max(1, s.getMaxStackSize()));
            float side = m.x > 8 ? -1 : 1, turn = i % 2 == 0 ? -1 : 1;
            for (int k = 0; k <= more; k++) {
                // a hair apart in depth from place to place, so neighbours that overlap never flicker
                out.add(new Shown(s, (float) m.x + side * 0.6f * k, (float) m.y, (float) m.z + k + 0.15f * (i % 3),
                        0, turn * (4 + 5 * k), 0, layout.scale()));
            }
        }
        return out;
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag own = new CompoundTag();
        ContainerHelper.saveAllItems(own, getItems(), registries);
        tag.put(KEY, own);
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        Collections.fill(getItems(), ItemStack.EMPTY);
        if (tag.contains(KEY)) ContainerHelper.loadAllItems(tag.getCompound(KEY), getItems(), registries);
        shown = null;
    }
}
