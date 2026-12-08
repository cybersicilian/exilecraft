package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.Turned;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/**
 * The shelf under a station table's top (#1863, after the grid benches' {@link StationKind#BENCH_SHELF}): the cook's
 * table, the workshop tables (the Chemist's bench) and the Alchemy bench keep a {@link Shelf} on the same board and
 * step, used by pointing at it and reached as any container. The table's block lists {@link Shelf.Layout#part} first
 * among its parts (where parts overlap the first is meant) and calls {@link #use} before its own uses.
 */
public final class TableShelf {
    private TableShelf() {}

    /** A table that faces whoever placed it: the benches' shelf, reached from its front under the top. */
    public static final Shelf.Layout FRONT = StationKind.BENCH_SHELF;

    /**
     * A table that faces nowhere (the Chemist's bench, the Alchemy bench): the same six places, reached from any side
     * under the top (11 px, as the benches' shelf part), so the top and everything above it stay the table's.
     */
    public static final Shelf.Layout ROUND = new Shelf.Layout(Part.of("shelf", 0, 0, 0, 16, 11, 16),
            StationKind.BENCH_SHELF.feet(), StationKind.BENCH_SHELF.scale());

    /** A block entity that keeps a table's shelf. */
    public interface Host {
        Shelf shelf();
    }

    /**
     * A use at {@code hit} on a table whose shelf is {@code shelf}: when it lands on the shelf's part, what the hand holds
     * goes on the place pointed at, an empty hand takes the stack nearest it, and the use is the shelf's (true) whether
     * or not anything moved. False when the hit is elsewhere on the table.
     */
    public static boolean use(ServerPlayer player, BlockState state, BlockPos pos, Vec3 hit, @Nullable Shelf shelf) {
        if (shelf == null || !Part.is(shelf.layout().part().name(), state, pos, hit)) return false;
        Vec3 at = Turned.toNorth(hit.subtract(Vec3.atLowerCornerOf(pos)), Turned.facing(state)).scale(16);
        ItemStack held = player.getMainHandItem();
        boolean putting = !held.isEmpty();
        if (shelf.use(player, held, at)) {
            player.level().playSound(null, pos, putting ? SoundEvents.BUNDLE_INSERT : SoundEvents.BUNDLE_REMOVE_ONE,
                    SoundSource.BLOCKS, 0.6f, 1.0f);
        } else {
            Cue.no(player, pos, Why.FULL);
        }
        return true;
    }

    /**
     * The shelf is a container like any other (as the benches', crafting/CraftingRegistry): hoppers, funnels, the recipe
     * rack and nearby storage reach it, the last once the table is in {@code #exile_core:items_only}.
     */
    public static <T extends BlockEntity & Host> void lend(RegisterCapabilitiesEvent event, BlockEntityType<T> type) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, (be, side) -> new InvWrapper(be.shelf()));
    }

    /** The shelf's tooltip line, the grid benches' own (#2831): how many stacks it holds. */
    public static void tip(List<Component> lines, Shelf.Layout layout) {
        lines.add(Component.translatable("block.exile_core.grid_bench.shelf", layout.size()).withStyle(ChatFormatting.GRAY));
    }

    /** A table broken: what stood on its shelf drops where it stood. */
    public static void spill(Level level, BlockPos pos, @Nullable Shelf shelf) {
        if (shelf != null) Containers.dropContents(level, pos, shelf);
    }
}
