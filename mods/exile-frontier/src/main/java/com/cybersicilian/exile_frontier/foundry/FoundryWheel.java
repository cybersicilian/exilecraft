package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.world.decor.DecorPalettes;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A Create water wheel turned by a cistern fall (#1894): the water from a bronze spout drove the Foundry's bellows and
 * hammers, and a wheel hung on the wall beside the fall, its shaft into the stone, shows it. Decor only, no network.
 *
 * <p>Create's small wheel reads the fluid in its four neighbours across its axis and turns when water there flows
 * along its rim ({@code WaterWheelBlockEntity.determineAndApplyFlowScore}, also on every lazy tick). A fall's column
 * is falling water against the wall, so its flow points straight down: a wheel whose axle runs into the wall, set
 * one cell along the wall from the column, has that downward flow on one side and turns. It hangs at head height
 * against the wall, never in a column that must stay open, so the room stays passable. Without Create it is skipped.
 */
final class FoundryWheel {
    private static final ResourceLocation WHEEL = ResourceLocation.fromNamespaceAndPath("create", "water_wheel");
    private static final ResourceLocation SHAFT = ResourceLocation.fromNamespaceAndPath("create", "shaft");
    /** One cistern room with a fall in this many gets a wheel. */
    static final int ONE_IN = 3;

    private FoundryWheel() {
    }

    /**
     * Hangs a wheel beside the fall from {@code spout} (in the wall on side {@code out}, water spilling the other
     * way), on whichever side of the column the wall takes it. False where Create is absent or neither side fits.
     */
    static boolean place(FoundryBuilder b, FoundryAccents a, BlockPos spout, Direction out, Set<Long> clear) {
        Block wheel = block(WHEEL);
        Block shaft = block(SHAFT);
        if (wheel == null || shaft == null) {
            return false;
        }
        BlockPos column = spout.relative(out.getOpposite()).below(); // the falling water, mid-way down
        Direction first = b.roll(spout.getX(), spout.getY() + 67, spout.getZ(), 2) == 0
                ? out.getClockWise() : out.getCounterClockWise();
        for (Direction side : new Direction[] {first, first.getOpposite()}) {
            BlockPos at = column.relative(side);
            if (fits(a, at, side, out, clear)) {
                BlockPos in = at.relative(out);
                b.set(in.getX(), in.getY(), in.getZ(),
                        DecorPalettes.with(shaft.defaultBlockState(), "axis", out.getAxis().getSerializedName()));
                BlockState turning = DecorPalettes.with(wheel.defaultBlockState(), "facing",
                        out.getOpposite().getSerializedName());
                b.set(at.getX(), at.getY(), at.getZ(), turning);
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a wheel fits at {@code at}: open air off the kept columns, no other water on its rim to fight the fall,
     * and whole stone round the shaft's cell in the wall so the shaft opens onto nothing.
     */
    private static boolean fits(FoundryAccents a, BlockPos at, Direction side, Direction out, Set<Long> clear) {
        if (clear.contains(BlockPos.asLong(at.getX(), 0, at.getZ())) || !a.air(at)) {
            return false;
        }
        for (BlockPos rim : new BlockPos[] {at.above(), at.below(), at.relative(side)}) {
            if (!a.air(rim)) {
                return false; // furniture or other water there would stop or fight the wheel
            }
        }
        BlockPos in = at.relative(out);
        for (Direction d : Direction.values()) {
            if (d != out.getOpposite() && !a.solid(in.relative(d))) {
                return false;
            }
        }
        return a.solid(in);
    }

    @Nullable
    private static Block block(ResourceLocation id) {
        return BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
    }
}
