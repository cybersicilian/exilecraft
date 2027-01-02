package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf;
import com.mojang.blaze3d.vertex.PoseStack;

interface ToolRig {
    Leaf leaf(int col, int row, String layer);
    void move(PoseStack pose, Leaf leaf, float phase);

    /** Atlas texel to expose underneath this pixel, or -1 for no backing. */
    default int backing(int col, int row, Leaf leaf) { return -1; }
}
