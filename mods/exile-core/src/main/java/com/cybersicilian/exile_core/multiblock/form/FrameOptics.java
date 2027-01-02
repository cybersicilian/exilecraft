package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.BeamAperture;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.compat.laser.DirectBeams;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role.OPTICAL;

/** A paid lens on a structural frame feeds the original optical store.
 * No side exposes a second charge buffer or converts light to grid FE. */
public final class FrameOptics {
    private FrameOptics() {}

    private static final String REQUIRE_LENS = "opticalPorts";

    static void onFormation(FormedMasterBlockEntity master) {
        if (!DirectBeams.lensesAvailable() || master.frameOffsets().isEmpty()) return;
        var plan = FramePlans.fitted(master);
        if (plan != null && plan.ports().containsKey("optical"))
            master.data().putBoolean(REQUIRE_LENS, true);
    }

    /** Older layouts keep controller aiming unless a receiver has been fitted.
     * A newly built optical drawing must use a lens even after its removal. */
    public static boolean controllerOpen(FormedMasterBlockEntity master) {
        if (!(master.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || master.isRemoved() || master.unforming() || !level.isLoaded(master.controllerPos())
                || level.getBlockEntity(master.controllerPos()) != master) return false;
        if (!DirectBeams.lensesAvailable() || master.frameOffsets().isEmpty()) return true;
        if (master.data().getBoolean(REQUIRE_LENS)) return false;
        for (var offset : master.frameOffsets()) {
            var at = master.controllerPos().offset(offset);
            if (!level.hasChunkAt(at) || mounted(level.getBlockEntity(at))) return false;
        }
        return true;
    }

    /** Avoid mining a working frame as soon as its lens is removed.
     * Loose frames and other machines retain their usual block action. */
    public static boolean protects(@Nullable BlockEntity target) {
        if (mounted(target)) return true;
        if (!(target instanceof FormedPartBlockEntity part) || part.isRemoved()
                || !(part.getLevel() instanceof ServerLevel level)
                || !(part.getBlockState().getBlock() instanceof MachineFrame) || !part.getBlockState().getValue(MachineFrame.BOUND)) return false;
        var master = FormedParts.loadedMaster(level, part.getBlockPos());
        if (master.isEmpty()) return true; // the controller's chunk is unavailable
        var host = master.get();
        if (host.data().getBoolean(REQUIRE_LENS)) return true;
        var plan = FramePlans.fitted(host);
        return plan != null && plan.ports().containsKey("optical");
    }

    public static boolean mounted(@Nullable BlockEntity target) {
        if (!(target instanceof FormedPartBlockEntity part) || !part.fitted() || part.isRemoved()
                || !(part.getBlockState().getBlock() instanceof MachineFrame)
                || MachineFrame.staged(part.getBlockState())) return false;
        for (var side : part.rack().faces()) if (part.rack().role(side) == OPTICAL) return true;
        return false;
    }

    static boolean routed(FramePort port) {
        var master = port.link().master();
        return DirectBeams.lensesAvailable() && port.role() == OPTICAL && port.target().equals(master.controllerPos())
                && FormedBeams.capacity(master.definition()) > 0
                && DirectBeams.powered(master.getBlockState());
    }

    /** Invoked only by a funded and unobstructed optical delivery on the server.
     * Check the actual face after the last turn and resolve every hit afresh. */
    public static int receive(BlockEntity target, Vec3 from, int offered) {
        if (!(target.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || offered <= 0 || !mounted(target) || DirectBeams.source() == null) return 0;
        var at = target.getBlockPos();
        if (!level.hasChunkAt(at) || level.getBlockEntity(at) != target) return 0;
        var d = from.subtract(at.getCenter());
        for (var side : Direction.Plane.HORIZONTAL) {
            if (!BeamAperture.accepts(d.x, d.y, d.z, side.getStepX(), side.getStepZ())) continue;
            var route = FramePort.resolve(level, at, side, OPTICAL, OPTICAL);
            if (route == null || !route.open() || !routed(route)) return 0;
            var master = route.link().master();
            var rates = route.rates();
            long capacity = FormedBeams.intakeLimit(master);
            if (capacity <= 0 || BeamCharge.get(master) >= capacity) return 0;
            int grant = BeamAperture.credit(offered, BeamCharge.get(master), capacity,
                    rates.optical(), rates.policy().reserve());
            if (grant <= 0) return 0;
            rates.delivering = true;
            try {
                int used = Math.toIntExact(BeamCharge.fill(master, grant, capacity));
                if (used > 0) rates.charged(used);
                return used;
            } finally {
                rates.delivering = false;
            }
        }
        return 0;
    }
}
