package com.cybersicilian.exile.compat.sable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * A Sable plot's saved form ({@code ServerLevelPlot.save}, Sable 2.0.6), made ready to load in another level. No Sable
 * types, so it is testable without Sable.
 * <ul>
 *   <li>Sections are keyed by their index in the level ({@code "chunks" -> <chunk> -> "sections" -> "<index>"}), not by
 *   their height, so a plot loaded into a level with another floor lands that floor's difference higher or lower by
 *   itself: overworld index 0 (y -64) is the Welkin's index 0 (y 272). That is how a ship's blocks rise above the
 *   Welkin's floor (#1607).</li>
 *   <li>Block entities keep absolute x, y and z, so they move by the plot's offset between the two levels and that same
 *   difference in floors ({@link #shift}).</li>
 *   <li>Scheduled block and fluid ticks also hold absolute positions; they are dropped, and the blocks tick again on
 *   their next update.</li>
 * </ul>
 */
public final class PlotShift {
    private PlotShift() {}

    /** Whether every saved section's index exists in a level of {@code sections} sections. */
    public static boolean fits(CompoundTag plot, int sections) {
        CompoundTag chunks = plot.getCompound("chunks");
        for (String c : chunks.getAllKeys()) {
            for (String s : chunks.getCompound(c).getCompound("sections").getAllKeys()) {
                int index;
                try {
                    index = Integer.parseInt(s);
                } catch (NumberFormatException e) {
                    return false;
                }
                if (index < 0 || index >= sections) return false;
            }
        }
        return true;
    }

    /** Moves every saved block entity by (dx, dy, dz) and drops the scheduled ticks. */
    public static void shift(CompoundTag plot, int dx, int dy, int dz) {
        CompoundTag chunks = plot.getCompound("chunks");
        for (String c : chunks.getAllKeys()) {
            CompoundTag chunk = chunks.getCompound(c);
            ListTag bes = chunk.getList("block_entities", Tag.TAG_COMPOUND);
            for (int i = 0; i < bes.size(); i++) {
                CompoundTag be = bes.getCompound(i);
                be.putInt("x", be.getInt("x") + dx);
                be.putInt("y", be.getInt("y") + dy);
                be.putInt("z", be.getInt("z") + dz);
            }
            chunk.remove("block_ticks");
            chunk.remove("fluid_ticks");
        }
    }
}
