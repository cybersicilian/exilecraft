package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile_core.wiring.SignalCircuit;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import static com.cybersicilian.exile.rules.wiring.SignalValue.*;

/** Reporting only. No transfer, remote menu action, forced chunk or ticking second machine.
 * One read per field and watched side in an instrumentation period. */
final class ServiceReadings {
    static final SignalProgram DEFAULT=new SignalProgram(SignalProgram.Op.READ,"@level","","","level",
            SignalProgram.Target.CHANNEL);
    private final ServerLevel level;
    private final ServicePosts.Contact link;
    private final NativeFrames.Layout layout;
    private final Map<String,SignalValue> values=new HashMap<>();

    ServiceReadings(ServerLevel level,ServicePosts.Contact link,NativeFrames.Layout layout) {
        this.level=level;
        this.link=link;
        this.layout=layout;
    }

    static ServicePosts.Contact source(ServerLevel level,FormedPartBlockEntity part,Direction face,SignalPlate plate) {
        var layout=NativeFrames.get(part.nativeDesign());
        if (layout==null || !layout.service() || plate==null || plate.invalid() || !StationSignal.supported(plate.program)
                || !MachineFrame.staged(part.getBlockState())) return null;
        var root=part.masterPos();
        var at=part.getBlockPos();
        if (!level.hasChunkAt(root) || !level.shouldTickBlocksAt(root) || !layout.allows(at.subtract(root),face,FrameSocket.Role.SIGNAL)
                || !layout.fits(level,root)) return null;
        var link=ServicePosts.link(level,root,layout);
        if (link==null || !level.shouldTickBlocksAt(link.port())) return null;
        return link;
    }

    static SignalCircuit.Source tap(ServerLevel level,FormedPartBlockEntity part,Direction face,SignalPlate plate) {
        // A run input is a sink. Never return it to its own incoming circuit.
        if (plate==null || plate.program.target()!=SignalProgram.Target.CHANNEL) return null;
        var link=source(level,part,face,plate);
        if (link==null) return null;
        boolean raw=plate.program.op()==SignalProgram.Op.READ && plate.program.a().startsWith("@");
        var field=raw?plate.program.a():face.getName();
        // A service post sees one sided handler, even with both directions fitted.
        // Route aliases on the same store and channel must not add the stock twice.
        if (field.startsWith("@stock/") || field.startsWith("@input/")) field="@output/"+field.substring(7);
        if (field.startsWith("@drain/")) field="@fluid/"+field.substring(7);
        return new SignalCircuit.Source(raw?link.port():part.getBlockPos(),field,
                plate.program.output(),plate.value(level.getGameTime()));
    }

    SignalValue read(String key) { return values.computeIfAbsent(key,this::measure); }

    private SignalValue measure(String key) {
        var target=link.target();
        if (key.equals("@connected")) return flag(true);
        var supply=StationSupply.find(level,target,layout,FrameSocket.Role.RECEIVER);
        if (supply==null) return MISSING;
        return switch (key) {
            case "@level" -> scalar(15L*supply.getEnergyStored()/supply.getMaxEnergyStored());
            case "@charge" -> of(supply.getEnergyStored()*EnergyUnits.JOULES_PER_FE,"J");
            case "@capacity" -> of(supply.getMaxEnergyStored()*EnergyUnits.JOULES_PER_FE,"J");
            case "@percent" -> fixed(SignalProgram.scale(supply.getEnergyStored(),100_000L,supply.getMaxEnergyStored()),"%");
            case "@fluid/minecraft:water" -> {
                var water=StationSupply.find(level,target,layout,FrameSocket.Role.FLUID);
                yield water==null?MISSING:of(water.water(),"mB");
            }
            case "@service" -> {
                // The value is the last action, not a live native safety output.
                var panel=StationSupply.find(level,target,layout,FrameSocket.Role.PANEL);
                long age=panel==null?-1:level.getGameTime()-panel.lastUse;
                yield age<0 || age>=100 || !panel.currentSample() ? MISSING:scalar(panel.sample);
            }
            default -> MISSING;
        };
    }
}
