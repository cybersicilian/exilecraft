package com.cybersicilian.exile_core.paint.client;

/**
 * Sodium's block renderer as paint's mixin leaves it: the paint of the block it is meshing now ({@code Paint.NONE} for
 * none), looked up once per block. Read by the Iris hook that marks a Glow Coat for shader packs (#1596).
 */
public interface PaintMesher {
    int exile$paint();
}
