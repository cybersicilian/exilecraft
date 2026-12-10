package com.cybersicilian.exile_core.part;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A part of a block you point at and use (a lever, a lid, an open book), as the block faces north. Ian, 2026-12-02: "I want
 * blocks to be diegetic and realistic in their interactions", so a block with two uses has two parts, never a sneak mode.
 * The outline shows the part you point at (part/client {@code PartOutlines}).
 */
public record Part(String name, AABB box) {
    /** How far off the part's face a hit may land and still count, in blocks: hits land on the block's shape, not on the part. */
    private static final double REACH = 0.5 / 16;

    /** A part from its corners in texels (sixteenths). */
    public static Part of(String name, double x0, double y0, double z0, double x1, double y1, double z1) {
        return new Part(name, new AABB(x0 / 16, y0 / 16, z0 / 16, x1 / 16, y1 / 16, z1 / 16));
    }

    /** A block with parts. */
    public interface Parted {
        /** The parts as it faces north; where two overlap the first is meant. */
        List<Part> parts(BlockState state);
    }

    /** The part of {@code state} at {@code pos} under the point {@code hit}. */
    public static Optional<Part> at(BlockState state, BlockPos pos, Vec3 hit) {
        if (!(state.getBlock() instanceof Parted block)) return Optional.empty();
        Vec3 in = Turned.toNorth(hit.subtract(Vec3.atLowerCornerOf(pos)), Turned.facing(state));
        for (Part p : block.parts(state)) if (p.box.inflate(REACH).contains(in)) return Optional.of(p);
        return Optional.empty();
    }

    /** Whether {@code hit} is on the part called {@code name}. */
    public static boolean is(String name, BlockState state, BlockPos pos, Vec3 hit) {
        return at(state, pos, hit).filter(p -> p.name.equals(name)).isPresent();
    }
}
