package com.cybersicilian.exile_core.chemistry.atoms;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Resolve only the loaded component. A split or a second vault must never silently redirect work. */
final class AtomLink {
    private static final int LIMIT = 512;

    static AtomMachine vault(ServerLevel level, AtomMachine machine) {
        BlockPos start = machine.getBlockPos().above();
        var pending = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        pending.add(start);
        seen.add(start);
        AtomMachine vault = null;
        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(AtomBlocks.CONDUIT.get())) return null;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                var at = pos.relative(dir, 2);
                if (!level.hasChunkAt(at)) continue;
                if (level.getBlockEntity(at) instanceof AtomMachine other && other.isVault()
                        && other.port(machine.kind).equals(pos)) {
                    if (vault != null && vault != other) return null;
                    vault = other;
                }
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!level.hasChunkAt(next)) return null;
                if (level.getBlockState(next).is(AtomBlocks.CONDUIT.get()) && seen.add(next)) {
                    if (seen.size() > LIMIT) return null;
                    pending.add(next);
                }
            }
        }
        return vault != null && vault.online() ? vault : null;
    }
}
