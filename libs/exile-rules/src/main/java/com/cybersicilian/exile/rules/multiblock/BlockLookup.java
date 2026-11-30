package com.cybersicilian.exile.rules.multiblock;

/** The world, as a multiblock check reads it: the block at an offset from the controller, in world axes (x east, y up, z south). */
@FunctionalInterface
public interface BlockLookup {
    BlockInfo at(int dx, int dy, int dz);
}
