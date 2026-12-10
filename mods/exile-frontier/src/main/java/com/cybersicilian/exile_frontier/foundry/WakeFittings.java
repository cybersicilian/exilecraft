package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.world.decor.DecorPalettes;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The Wake Hall's furniture, from its decor palette ({@code exile/decor_palettes/wake_hall.json}): pack mods' blocks by
 * role, each with a vanilla stand-in. Nothing in it is a work station, so the hall hands out no step of the
 * progression. Choices are a hash of the position, as in {@link FoundryDecor}.
 */
final class WakeFittings {
    private static final ResourceLocation PALETTE = ExileFrontier.id("wake_hall");

    private final FoundryBuilder b;

    WakeFittings(FoundryBuilder b) {
        this.b = b;
    }

    /** Places the palette's pick for a role, facing a way; nothing when the role is empty in this run. */
    void put(String role, int x, int y, int z, Direction facing) {
        BlockState state = pick(role, x, y, z, facing);
        if (state != null) {
            b.set(x, y, z, state);
        }
    }

    void put(String role, int x, int y, int z) {
        put(role, x, y, z, null);
    }

    /**
     * A bed from the palette, head at (x, y, z) and foot one step against {@code facing}, its sheets {@code color}
     * where the block takes one. Both halves are set, so a two-part bed never stands half laid.
     */
    void bed(String role, int x, int y, int z, Direction facing, String color) {
        BlockState s = pick(role, x, y, z, facing);
        if (s == null || !s.hasProperty(BlockStateProperties.BED_PART)) {
            return;
        }
        s = DecorPalettes.with(s, "color", color);
        b.set(x, y, z, s.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        b.set(x - facing.getStepX(), y, z - facing.getStepZ(), s.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
    }

    private BlockState pick(String role, int x, int y, int z, Direction facing) {
        return DecorPalettes.state(PALETTE, role, Map.of(), facing,
                RandomSource.create(b.roll(x, y + role.hashCode() % 64, z, Integer.MAX_VALUE)));
    }

    /** One to four books lying where they were put down. */
    void looseBooks(int x, int y, int z) {
        BlockState books = pick("loose_books", x, y, z, Direction.from2DDataValue(b.roll(x, y + 1, z, 4)));
        if (books != null) {
            books = DecorPalettes.with(books, "books", String.valueOf(1 + b.roll(x, y, z, 4)));
            b.set(x, y, z, DecorPalettes.with(books, "seed", String.valueOf(1 + b.roll(x, y + 2, z, 100))));
        }
    }

    /** A small thing left on a shelf or a floor: candles, an hourglass, an urn, a skull or a few books. */
    void oddment(int x, int y, int z) {
        switch (b.roll(x, y + 5, z, 6)) {
            case 0, 1 -> FoundryDecor.candleCluster(b, x, y, z);
            case 2 -> FoundryDecor.skull(b, x, y, z);
            case 3 -> put("oddment", x, y, z);
            default -> looseBooks(x, y, z);
        }
    }

    /** Joins up a rail or the like with what stands beside it (the builder sets blocks without neighbour updates). */
    void join(int x, int y, int z) {
        BlockPos at = new BlockPos(x, y, z);
        b.set(x, y, z, Block.updateFromNeighbourShapes(b.level().getBlockState(at), b.level(), at));
    }
}
