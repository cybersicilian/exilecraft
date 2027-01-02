package com.cybersicilian.exile_core.storage;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The ten-texel square inside the posts. Slots keep their places as neighbours are taken. */
public record ChestLayout(int slots) {
    public static final double BED = 9.25;

    private int columns() { return slots <= 9 ? 3 : slots <= 16 ? 4 : 5; }
    private int rows() { return (slots + columns() - 1) / columns(); }
    private int width(int row) { return Math.min(columns(), slots - row * columns()); }

    public float size() { return 10f / columns() / 16; }

    public Vec3 center(int slot) {
        int row = slot / columns();
        double x = 8 + (slot % columns() + 0.5 - width(row) / 2.0) * 10 / columns();
        return new Vec3(x, BED, 3 + (row + 0.5) * 10 / rows());
    }

    public int slot(BlockState state, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP) return -1;
        Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()))
                .yRot((float) Math.toRadians(state.getValue(PackChestBlock.FACING).toYRot() - 180))
                .scale(16).add(8, 8, 8);
        if (at.z < 3 || at.z >= 13) return -1;
        int row = (int) ((at.z - 3) * rows() / 10);
        int col = (int) Math.floor((at.x - 8) * columns() / 10 + width(row) / 2.0);
        return col < 0 || col >= width(row) ? -1 : row * columns() + col;
    }
}
