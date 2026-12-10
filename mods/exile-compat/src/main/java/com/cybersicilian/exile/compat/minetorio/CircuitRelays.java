package com.cybersicilian.exile.compat.minetorio;

import io.github.stainlessstasis.manifold.factory_power.CableAnchorProvider;
import io.github.stainlessstasis.manifold.factory_power.network.PowerLinkable;
import io.github.stainlessstasis.manifold.multiblock.MultiblockFillerRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * MineTorio's red and green wires ride the grid's poles (#1351): a block in {@code #exile_core:circuit_relays} (the
 * Satiscraftory power pole and transmission tower) takes a wire the way MineTorio's own electric poles did. It only
 * relays: it neither reads nor sets a signal. A wire's reach from it is its power cable span (pole 32, tower 128), so
 * a circuit hops pole to pole along the same line as the power.
 *
 * <p>Ian's rule (2026-11-30): "circuits should not directly work with rotational, absent things that take an electrical
 * signal". So no Create block is ever a relay, tagged or not; circuits reach rotation only through blocks that take an
 * electrical signal (MineTorio's power switch feeding an electric motor, redstone on electricity).
 */
public final class CircuitRelays {
    public static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_core", "circuit_relays"));
    /** MineTorio's own wire reach, for a tagged relay with no cable span of its own. */
    public static final double DEFAULT_REACH = 9.0;
    /** How far below the power cable a circuit wire hangs, as MineTorio hangs one under its own poles' wire. */
    private static final double UNDER_CABLE = 0.18;
    /** Red to one side of the anchor, green to the other, MineTorio's own spacing. */
    private static final double SIDE = 0.07;
    /** The rotation mod whose blocks a circuit never touches (Ian's rule above). */
    private static final String ROTATION_NAMESPACE = "create";

    private CircuitRelays() {
    }

    /** Whether the block at {@code pos} relays MineTorio circuit wires. */
    public static boolean is(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(TAG)
                && !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(ROTATION_NAMESPACE);
    }

    /** The relay a click on one of its multiblock's filler cells means, or null when the click is not on a relay. */
    public static @Nullable BlockPos controllerOf(Level level, BlockPos clicked) {
        BlockPos controller = MultiblockFillerRegistry.controllerPosAt(level, clicked);
        return controller != null && is(level, controller) ? controller : null;
    }

    /**
     * Where a circuit wire ends at this relay (#2891): at the pole's head, just under its power cable and to one side by
     * colour, or null when {@code pos} is no relay with a cable anchor (MineTorio's renderer then draws its own end).
     */
    public static @Nullable Vec3 wireEnd(Level level, BlockPos pos, boolean red) {
        if (!is(level, pos) || !(level.getBlockEntity(pos) instanceof CableAnchorProvider anchor)) return null;
        double side = red ? SIDE : -SIDE;
        return anchor.getCableAnchorPos().add(side, -UNDER_CABLE, side);
    }

    /** How far a circuit wire may run from this relay: its power cable span, else MineTorio's reach. */
    public static double reach(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PowerLinkable linkable ? linkable.getMaxCableSpan() : DEFAULT_REACH;
    }
}
