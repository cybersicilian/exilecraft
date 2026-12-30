package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import com.cybersicilian.exile_core.wiring.Wiring;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Each paid grade opens one additional lane. Native ports retain their own shared governor.
 * Per-resource windows survive same-tick reconfiguration and repeated capability lookup. */
final class FrameRates implements LivePorts.Limits {
    private final TransferWindow items=new TransferWindow(), energy=new TransferWindow(), fluid=new TransferWindow();
    private final FormedPartBlockEntity part;
    private final int units;
    private long pulse=Long.MIN_VALUE;

    FrameRates(FormedPartBlockEntity part,int units) { this.part=part; this.units=units; }
    private long tick() { return part.getLevel().getGameTime(); }
    private static int rate(int units) { return Wiring.RATE * units / 4; }
    static String rating(FrameSocket.Role role, int units) {
        return switch (role) {
            case INPUT, OUTPUT -> "  "+units+" /t";
            case FLUID -> "  "+(units*250)+" mB/t";
            case GENERATOR, RECEIVER -> "  "+EnergyUnits.watts(rate(units));
            default -> "";
        };
    }

    private void commit(TransferWindow window,int n) {
        long now=tick();
        window.commit(now,n);
        if (now<pulse || !(part.getLevel() instanceof ServerLevel level)) return;
        pulse=now+8;
        var state=part.getBlockState();
        var face=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var at=part.getBlockPos();
        boolean out=state.getValue(FrameSocket.ROLE)==FrameSocket.Role.OUTPUT
                || state.getValue(FrameSocket.ROLE)==FrameSocket.Role.GENERATOR;
        double gap=out?.53:.8, step=out?.04:-.04;
        level.sendParticles(window==energy ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD,
                at.getX()+.5+gap*face.getStepX(),at.getY()+.5,at.getZ()+.5+gap*face.getStepZ(),
                0,step*face.getStepX(),0,step*face.getStepZ(),1);
    }

    public int insertion(IItemHandler h,int slot) { return extraction(); }
    public int extraction() { return items.remaining(tick(),units,Integer.MAX_VALUE); }
    public void inserted(IItemHandler h,int slot,int n) { commit(items,n); }
    public void extracted(int n) { commit(items,n); }
    public int power(IEnergyStorage h) { return discharge(); }
    public int discharge() { return energy.remaining(tick(),rate(units),Integer.MAX_VALUE); }
    public void charged(int n) { commit(energy,n); }
    public void discharged(int n) { commit(energy,n); }
    public int fluid(IFluidHandler h) { return fluid.remaining(tick(),250*units,Integer.MAX_VALUE); }
    public void filled(int n) { commit(fluid,n); }
}
