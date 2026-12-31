package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile.rules.power.Decay;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Redstone runs on electricity (Ian, 2026-11-29). Two rules, both server side:
 *
 * <ul>
 *   <li><b>Cells.</b> The Block of Redstone (vanilla's {@code PoweredBlock}, given a {@link #CHARGE} property by
 *       {@code PoweredBlockMixin}) is a single-use, decaying battery: its signal is its charge, 15 down to 0, and each
 *       unit decays on its own like a radioactive atom ({@link Decay}), so the charge falls with a half-life. Mined
 *       cells keep their charge (the loot table copies the state); a spent cell stays spent (no uncrafting).</li>
 *   <li><b>Switches pass on only the power they are given.</b> A block in {@link #NEEDS_POWER} (levers, buttons,
 *       plates, detectors, sensors) emits nothing unless a power source touches it: a charged cell, or a block that
 *       holds FE (a wire, a conduit, an accumulator). So every actuator downstream runs on electricity.</li>
 * </ul>
 */
public final class PowerCells {
    /** The cell's charge, which is also its signal. Vanilla's {@code power} property, so tools read it as power. */
    public static final IntegerProperty CHARGE = BlockStateProperties.POWER;
    public static final int FULL = 15;
    /** Switches and sensors that need a power source beside them to emit. */
    public static final TagKey<Block> NEEDS_POWER = tag("needs_power");
    /** Signal carriers (wire, repeaters, links): they pass a signal on and need nothing. Used by the audit only. */
    public static final TagKey<Block> CARRIES_POWER = tag("carries_power");

    private PowerCells() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** Whether this state is a cell (has the charge property). */
    public static boolean isCell(BlockState s) {
        return s.hasProperty(CHARGE) && s.getBlock() instanceof net.minecraft.world.level.block.PoweredBlock;
    }

    /** The charge of a cell, or 0 for anything else. */
    public static int charge(BlockState s) {
        return isCell(s) ? s.getValue(CHARGE) : 0;
    }

    /** One random tick of a cell: maybe lose a unit, at the rate {@link Decay} gives for the configured half-life. */
    public static void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        int n = charge(s);
        double p = Decay.chancePerRandomTick(n, PowerConfig.halfLifeTicks(), level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING));
        if (random.nextDouble() < p) decayOne(level, pos);
    }

    /** Take one unit from the cell at {@code pos} (no-op if it isn't a charged cell). */
    public static void decayOne(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        int n = charge(s);
        if (n > 0) level.setBlock(pos, s.setValue(CHARGE, n - 1), Block.UPDATE_ALL);
    }

    /** Whether a power source touches {@code pos}: a charged cell, or a block entity holding FE. */
    public static boolean touchesPower(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (!level.isLoaded(n)) continue;
            BlockState s = level.getBlockState(n);
            if (charge(s) > 0) return true;
            if (s.hasBlockEntity()) {
                IEnergyStorage e = level.getCapability(Capabilities.EnergyStorage.BLOCK, n, s, null, d.getOpposite());
                if (e != null && e.getEnergyStored() > 0) return true;
            }
        }
        return false;
    }

    /**
     * The gate {@code SignalNeedsPowerMixin} applies to weak and direct output. A switch
     * a powered copper golem just pressed has power from the golem's cell ({@code automata.GolemPresses}).
     */
    public static boolean unpowered(BlockState s, BlockGetter getter, BlockPos pos) {
        // Silence old vanilla observers even beside a cell. Structure-only warding eyes have their own block ID.
        if (s.is(Blocks.OBSERVER)) return true;
        return getter instanceof ServerLevel level && s.is(NEEDS_POWER) && !touchesPower(level, pos)
                && !com.cybersicilian.exile_core.automata.GolemPresses.live(level, pos);
    }

    /**
     * A cell beside switches came, went, filled or ran flat: their outputs changed without their own states changing,
     * so tell whatever they feed (their neighbours and the blocks those strongly power).
     */
    public static void notifySwitches(Level level, BlockPos cell) {
        if (level.isClientSide) return;
        for (Direction d : Direction.values()) {
            BlockPos sw = cell.relative(d);
            BlockState s = level.getBlockState(sw);
            if (!s.is(NEEDS_POWER)) continue;
            level.updateNeighborsAt(sw, s.getBlock());
            for (Direction d2 : Direction.values()) level.updateNeighborsAt(sw.relative(d2), s.getBlock());
        }
    }

    /** {@code onPlace} hook: a new cell, or one whose charge crossed zero. */
    public static void placed(BlockState now, Level level, BlockPos pos, BlockState old) {
        if (!old.is(now.getBlock()) || (charge(old) > 0) != (charge(now) > 0)) notifySwitches(level, pos);
    }

    /** {@code onRemove} hook: the cell is gone (the new state is already in place). */
    public static void removed(BlockState old, Level level, BlockPos pos, BlockState now) {
        if (!now.is(old.getBlock())) notifySwitches(level, pos);
    }
}
