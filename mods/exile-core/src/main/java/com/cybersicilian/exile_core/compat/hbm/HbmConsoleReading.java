package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.multiblock.form.RbmkStation.Report;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Native read surface only. Loaded after the optional HBM dependency is present. */
public final class HbmConsoleReading {
    private HbmConsoleReading() {}

    public static boolean connected(ServerLevel level, BlockPos root, Direction outward) {
        return find(level, root, outward) != null;
    }

    private static com.hbm.ntm.rbmk.RbmkReactor find(ServerLevel level, BlockPos root, Direction outward) {
        BlockPos console = root.relative(outward.getOpposite());
        var reactor = com.hbm.ntm.rbmk.RbmkReactors.near(level, console, 0).orElse(null);
        if (reactor == null || !reactor.console().equals(console)) return null;
        BlockPos centre = reactor.centre();
        int dx = console.getX() - centre.getX();
        int dz = console.getZ() - centre.getZ();
        // Even grids can shift the reported centre by one cell under rotation.
        if (console.getY() != centre.getY()
                || dx * outward.getStepX() + dz * outward.getStepZ() <= 0
                || Math.abs(dx * outward.getStepZ() - dz * outward.getStepX())
                        > (reactor.width() % 2 == 0 ? 1 : 0)) return null;
        return reactor;
    }

    public static Report report(ServerLevel level, BlockPos root, Direction outward) {
        var reactor = find(level, root, outward);
        if (reactor == null) return null;
        var last = reactor.last();
        BlockPos console = reactor.console();
        var status = reactor.status();
        boolean attention = status == com.hbm.ntm.rbmk.RbmkReactor.Status.TOO_BIG
                || status == com.hbm.ntm.rbmk.RbmkReactor.Status.SCRAMMED
                || status == com.hbm.ntm.rbmk.RbmkReactor.Status.MELTED
                || last.hottest() > reactor.heatLimit() * 0.8;
        String text = (attention ? "⚠ " : "")+"RBMK  •  "+status.name().replace('_',' ')+
                "  •  "+reactor.width()+" × "+reactor.depth()+"  •  "+console.toShortString()
                +"\nPeak "+Math.round(last.hottest())+" / "+Math.round(reactor.heatLimit())+" °C"
                +"  •  Flux "+last.flux()+"  •  Rods "+(reactor.rods()<0?"unavailable":Math.round(100*reactor.rods())+"%")
                +"\nBoiler heat "+reactor.boilerHeat()+"  •  Condensate "+reactor.condensate()+" mB"
                +"\nUse the native console for control and shutdown.";
        return new Report(text, attention ? 15 : 0);
    }
}
