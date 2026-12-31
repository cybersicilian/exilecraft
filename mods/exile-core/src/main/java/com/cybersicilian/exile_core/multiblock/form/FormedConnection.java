package com.cybersicilian.exile_core.multiblock.form;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** A capability may be retained by a cable. Never let it modify an old master, load chunks or use a replaced process. */
record FormedConnection(FormedMasterBlockEntity master, ServerLevel level, BlockPos pos, FormedBehaviour behaviour,
                        String part) {
    @Nullable static FormedConnection at(@Nullable Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return null;
        var m = FormedParts.loadedMaster(server, pos).orElse(null);
        if (m == null) return null;
        var behaviour = FormBehaviours.of(m.definition()).orElse(null);
        if (behaviour == null) return null;
        var offset = pos.subtract(m.controllerPos());
        var cell = m.knownLayout().flatMap(l -> l.partAt(offset.getX(), offset.getY(), offset.getZ())).orElse(null);
        if (cell == null || cell.part().isEmpty()) return null;
        return new FormedConnection(m, server, pos.immutable(), behaviour, cell.part());
    }

    static boolean external(@Nullable Level level,BlockPos pos) {
        var link=at(level,pos);
        if (link==null) return false;
        var master=link.master();
        if (master.frameOffsets().isEmpty()) return true;
        // Alternate native names (for example, both basin and spout)
        // must not become an unmetered back door on a newly fitted build.
        if (master.sealedStores()) return false;
        var plan=FramePlans.get(master.definition(),master.spec());
        return plan!=null && !plan.ports().containsValue(link.part());
    }

    boolean open() {
        return !master.isRemoved() && !master.unforming() && level.isLoaded(master.controllerPos())
                && FormedParts.loadedMaster(level, pos).orElse(null) == master
                && FormBehaviours.of(master.definition()).orElse(null) == behaviour;
    }
}
