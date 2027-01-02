package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Target;
import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile_core.wiring.WireSignals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** A paid station can withhold its own service. It has no control of the observed machine. */
final class StationSignal {
    private StationSignal() {}

    static boolean supported(SignalProgram p) {
        return p.target()==Target.CHANNEL || p.target()==Target.RUN
                && p.op()==SignalProgram.Op.READ && p.a().equals("@wire") && p.b().isEmpty() && p.c().isEmpty();
    }

    static SignalValue read(ServerLevel level,BlockPos at,Direction face) {
        var strength=WireSignals.measure(level,at,face);
        return strength.isPresent()?SignalValue.scalar(strength.getAsInt()):SignalValue.MISSING;
    }

    /** Check the actual fitted faces at payment time. Never reuse a cached high across an edit or load.
     * Unprogrammed and output-only stations retain their previous behavior. */
    static boolean permits(ServerLevel level,BlockPos root,NativeFrames.Layout layout) {
        if (!layout.service() || !level.getServer().isSameThread() || !level.hasChunkAt(root)
                || !level.shouldTickBlocksAt(root) || !layout.fits(level,root)) return false;
        for (var offset:layout.sockets()) {
            var at=root.offset(offset);
            if (!level.hasChunkAt(at)) return false;
            if (!MachineFrame.staged(level.getBlockState(at))) continue;
            if (!(level.getBlockEntity(at) instanceof FormedPartBlockEntity part) || part.isRemoved()
                    || !root.equals(part.masterPos()) || !layout.key().equals(part.nativeDesign())) return false;
            for (var face:part.rack().faces()) {
                if (part.rack().role(face)!=Role.SIGNAL) continue;
                var plate=part.rack().signal(face);
                if (plate==null || plate.invalid() || !supported(plate.program)) return false;
                if (plate.program.target()==Target.CHANNEL) continue;
                if (!part.fitted() || !level.shouldTickBlocksAt(at) || !layout.allows(offset,face,Role.SIGNAL)
                        || !WireSignals.drives(level,at,face)) return false;
            }
        }
        return true;
    }
}
