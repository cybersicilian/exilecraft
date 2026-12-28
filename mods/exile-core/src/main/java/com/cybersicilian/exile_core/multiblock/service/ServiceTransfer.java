package com.cybersicilian.exile_core.multiblock.service;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** A real Create chute bridges two opposed ports through the core.
 * One item per tier per axis per second, bounded work even for a vault. No intermediate inventory. */
final class ServiceTransfer {
    private ServiceTransfer() {}
    private static final int WINDOW = 8;

    // A machine west of the core presents its EAST face. A northern machine presents SOUTH.
    static final java.util.List<Direction> SOURCE_FACES = java.util.List.of(Direction.SOUTH, Direction.EAST);

    static void tick(ServerLevel level, BlockPos core) {
        if (!ServiceBook.current().bridges().contains(ServiceLink.id(level.getBlockState(core.above())))) return;
        for (var face : SOURCE_FACES) {
            var a = ServiceLink.from(level, core, face);
            var b = ServiceLink.from(level, core, face.getOpposite());
            if (a == null || b == null) continue;
            var input = level.getCapability(Capabilities.ItemHandler.BLOCK, a.target(), a.side());
            var output = level.getCapability(Capabilities.ItemHandler.BLOCK, b.target(), b.side());
            if (input == null || output == null || input == output) continue;
            int limit = ServiceLink.tier(level, core).units();
            for (int i = 0; i < limit; i++) {
                var result = move(input, output, level.getGameTime()/20);
                if (!result.left().isEmpty()) Block.popResource(level, core.above(2), result.left());
                if (!result.moved()) break;
                if (i == 0) {
                    ServiceCore.trace(level, a, true);
                    ServiceCore.trace(level, b, false);
                }
            }
        }
    }

    record Transfer(boolean moved, ItemStack left) {}

    static Transfer move(IItemHandler input, IItemHandler output, long phase) {
        int n = input.getSlots(), m = output.getSlots();
        if (n <= 0 || m <= 0 || input == output) return new Transfer(false, ItemStack.EMPTY);
        // Keep the first stack accessible every second. Sweep the remaining slots in
        // page pairs so even a large filtered receiver gets every source page.
        int width = WINDOW - 1;
        long pages = 1L + (m - 2) / width;
        int from = (int)((phase / pages) % (1L + (n - 2) / width)) * width;
        int to = (int)(phase % pages) * width;
        for (int x = 0; x < Math.min(WINDOW, n - from); x++) {
            int i = x == 0 ? 0 : from + x;
            var preview = input.extractItem(i, 1, true);
            if (preview.isEmpty() || preview.getCount() != 1) continue;
            for (int y = 0; y < Math.min(WINDOW, m - to); y++) {
                int j = y == 0 ? 0 : to + y;
                if (!output.insertItem(j, preview.copy(), true).isEmpty()) continue;
                var taken = input.extractItem(i, 1, false);
                if (taken.isEmpty()) return new Transfer(false, ItemStack.EMPTY);
                var left = taken.getCount() == 1 && ItemStack.isSameItemSameComponents(preview, taken)
                        ? output.insertItem(j, taken, false) : taken;
                if (left.isEmpty()) return new Transfer(true, ItemStack.EMPTY);
                return new Transfer(false, i < input.getSlots() ? input.insertItem(i, left, false) : left);
            }
        }
        return new Transfer(false, ItemStack.EMPTY);
    }
}
