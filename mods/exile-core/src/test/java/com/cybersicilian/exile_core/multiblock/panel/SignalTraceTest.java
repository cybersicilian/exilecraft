package com.cybersicilian.exile_core.multiblock.panel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Port;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Access;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

final class SignalTraceTest {
    private final SignalTrace trace=new SignalTrace();

    private PanelSignals sample(long tick,double level,double charge,String cause,String fluid) {
        var tank=new Point("tank",level,8000,0,"mb",fluid);
        var cell=new Point("charge",charge,80000,0,"fe","battery");
        var state=new MachinePanel.State(MachinePanel.Kind.IDLE,Component.translatable(cause,tick),null,null);
        return trace.observe(new SignalTrace.Sample(tick,6000+tick,state,new PanelSignals(List.of(tank,cell),List.of())));
    }

    @Test void observeRealIntervalsAndDiscardDiscontinuities() {
        var first=sample(10,300,2000,"hold","water");
        assertNull(first.get("flow"));
        assertNull(first.get("balance"));
        assertEquals(1,first.changes().size());
        var second=sample(15,280,2100,"hold","water");
        assertEquals(-4,second.get("flow").value());
        assertEquals(20,second.get("balance").value());
        assertEquals(1,second.changes().size());
        var third=sample(15,285,2100,"active","water");
        assertEquals(2,third.changes().size());
        assertEquals(6015,third.changes().getLast().dayTime());
        assertEquals(2,sample(20,290,2100,"active","water").get("flow").value());
        var fresh=sample(21,700,2100,"active","argon");
        assertNull(fresh.get("flow"));
        assertEquals(0,fresh.get("balance").value());
        assertNull(sample(300,710,2200,"active","argon").get("balance"));
        var restart=sample(1,500,30,"restart","argon");
        assertEquals(1,restart.changes().size());
        assertNull(restart.get("balance"));
    }

    @Test void tapeIsBoundedAndBadInputsAreRejected() {
        for (int i=0;i<40;i++) sample(i,i,i,"state."+i,"water");
        var tape=sample(40,1,1,"rest","water").changes();
        assertEquals(PanelSignals.MAX_CHANGES,tape.size());
        assertEquals(41-PanelSignals.MAX_CHANGES,tape.getFirst().tick());
        var p=new Point("extra.steam",1,2,3,"bar","steam");
        assertThrows(IllegalArgumentException.class,()->new PanelSignals(List.of(p,p),List.of()));
        assertThrows(IllegalArgumentException.class,()->new Point("tank",Double.NaN,1,0,"",""));
        assertThrows(IllegalArgumentException.class,()->new Point("tank",0,-1,0,"",""));
    }

    @Test void demandAndLocalStrengthHaveDistinctReadoutsAndOneInterlock() {
        for (int level=0;level<=15;level++) for (boolean demand:List.of(false,true)) {
            var signal=new MachineSettings.Signal(level,demand);
            for (int mode=0;mode<=2;mode++) {
                boolean active=demand || level>0;
                boolean accepted=mode==0 || (mode==1 ? active : !active);
                var gate=MachineSensors.signalGate(signal,mode);
                assertEquals(accepted,gate.value()>=gate.threshold());
                assertEquals(accepted,MachineSettings.Signal.accepts(mode,active));
                assertEquals(level,signal.strength());
                assertEquals("gate.signal",gate.key());
                var expectedLabel = mode != 0 && demand && level == 0
                        ? "exile_core.panel.control.request" : "exile_core.machine.dial.signal";
                assertEquals(expectedLabel, gate.label());
            }
        }
    }

    @Test void fittedHatchesShareOnlyAnUnambiguousMatchingNativeResource() {
        for (var link:List.of(Link.ITEM_IN,Link.ITEM_OUT,Link.POWER_IN,Link.POWER_OUT,Link.FLUID_IN)) {
            var cell=BlockPos.ZERO;
            var nativePort=new Port(link,cell,"store",Access.DIRECT,null);
            var different=new Port(link,cell.above(),"other",Access.DIRECT,null);
            var wrongKind=new Port(Link.DIAL,cell.below(),"store",Access.DIRECT,null);
            var offline=new Port(link,cell,"store",Access.UNLOADED,null);
            var hatch=new Port(link,cell.north(),"store",Access.FITTED,Direction.NORTH);
            var next=new Port(link,cell.east(),"store",Access.FITTED,Direction.EAST);
            var ports=List.of(different,wrongKind,nativePort,hatch,next);
            assertEquals(2,hatch.resourceIndex(ports));
            assertEquals(2,next.resourceIndex(ports));
            assertEquals(2,nativePort.resourceIndex(ports));
            assertEquals(-1,hatch.resourceIndex(List.of(different,wrongKind,offline,hatch)));
            assertEquals(-1,hatch.resourceIndex(List.of(nativePort,next)));
            assertEquals(-1,hatch.resourceIndex(List.of(nativePort,hatch,
                    new Port(link,cell.west(),"store",Access.DIRECT,null))));
            assertFalse(new Port(Link.CHUTE,cell,"store",Access.FITTED,Direction.SOUTH).sharedHatch());
        }
    }
}
