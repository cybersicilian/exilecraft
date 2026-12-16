package com.cybersicilian.exile_core.part;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/** A block entity whose contents stand where they are kept, drawn by part/client {@code PartRenderer}. */
public interface Shows {
    /** An item as it stands: its middle in texels with the block facing north, its turn in degrees, and its scale. */
    record Shown(ItemStack stack, float x, float y, float z, float xRot, float yRot, float zRot, float scale) {}

    List<Shown> shown();

    /** What stands there at {@code now} (game time with the partial tick), for contents that move as they are worked. */
    default List<Shown> shown(double now) { return shown(); }
}
