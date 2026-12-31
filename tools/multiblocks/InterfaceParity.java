import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.wiring.PowerTransfer;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import io.github.stainlessstasis.manifold.rules.PowerUnits;
import net.neoforged.neoforge.energy.EnergyStorage;
import rearth.oritech.api.laser.BeamEnergy;

/** Compare the actual transfer primitive and NeoForge stores with the Manifold clock.
 * The same bounded cases are replayed by exile-sim in interface_parity.rs. */
public final class InterfaceParity {
    static java.io.PrintStream trace;
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static int transfer(int a, int b, int room, int left, int right) {
        var line = new FactoryLine("two receivers", 0);
        int[] amount = {a,b,100-room};
        var target = new EnergyStorage(100,100,100,amount[2]);
        for (int i=0; i<3; i++) line.stores.add(new FactoryLine.Store("s"+i,"FE",amount[i],100,false));
        int[] rates = {left,right};
        var sources = new EnergyStorage[]{new EnergyStorage(100,100,100,a), new EnergyStorage(100,100,100,b)};
        for (int i=0; i<2; i++) {
            var stage = new FactoryLine.Stage("port"+i,"power");
            stage.takes.add(new FactoryLine.Flow(i,rates[i]));
            stage.gives.add(new FactoryLine.Flow(2,rates[i]));
            line.stages.add(stage);
        }
        boolean demand=false;
        for (int tick=0; tick<6; tick++) {
            if (tick==2) {
                int removed=target.extractEnergy(13,false);
                line.stores.get(2).amount-=removed;
            }
            line.step(1);
            for (int i=0; i<2; i++) {
                int n=PowerTransfer.pull(sources[i],target,rates[i]);
                check(Math.abs(n-line.stages.get(i).running*rates[i]) < 1e-8);
                check(Math.abs(sources[i].getEnergyStored()-line.stores.get(i).amount) < 1e-8);
            }
            check(Math.abs(target.getEnergyStored()-line.stores.get(2).amount) < 1e-8);
            var signal=new com.cybersicilian.exile.rules.wiring.ChargeSignal(
                    target.getEnergyStored()*EnergyUnits.JOULES_PER_FE,100*EnergyUnits.JOULES_PER_FE,1);
            if (tick%5==0) demand=signal.demand(demand,20,80);
            trace.printf(java.util.Locale.ROOT,"%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",a,b,room,left,right,tick,demand?1:0,
                sources[0].getEnergyStored(),sources[1].getEnergyStored(),target.getEnergyStored());
        }
        return target.getEnergyStored();
    }
    public static void main(String[] args) throws java.io.IOException {
        trace = new java.io.PrintStream(args[0]);
        check(EnergyUnits.JOULES_PER_FE == PowerUnits.JOULES_PER_FE);
        check(EnergyUnits.WATTS_PER_FE_PER_TICK == PowerUnits.WATTS_PER_FE_PER_TICK);
        check(EnergyUnits.JOULES_PER_FE == rearth.oritech.util.EnergyUnits.JOULES_PER_FE);
        check(EnergyUnits.WATTS_PER_FE_PER_TICK == rearth.oritech.util.EnergyUnits.WATTS_PER_FE_PER_TICK);
        check(LaserPower.RECEIVER_PERCENT==75 && LaserPower.MAX_MIRROR_HOPS==8);
        check(LaserPower.spatialBeamFe(LaserPower.LARGEST_SPATIAL_AE)==LaserPower.SPATIAL_CHARGE_FE);
        for (long n=0;n<4096;n++) {
            for (long x:new long[]{n,Long.MAX_VALUE-n})
                check(LaserPower.received(x)==BeamEnergy.output(x,LaserPower.RECEIVER_PERCENT));
        }
        check(LaserPower.buffer(Long.MAX_VALUE)==Long.MAX_VALUE && LaserPower.beamWorkTicks(Long.MAX_VALUE)==1);
        check(LaserPower.accept(Long.MAX_VALUE,1,Long.MIN_VALUE)==0);
        for (int a:new int[]{0,3,100}) for (int b:new int[]{0,17,100})
            for (int room:new int[]{0,1,37,100}) for (int left:new int[]{0,7,50})
                for (int right:new int[]{0,13,60}) transfer(a,b,room,left,right);
        var source=new EnergyStorage(500,500,500,500);
        var sink=new EnergyStorage(100,100,100,63);
        check(PowerTransfer.pull(source,sink,500)==37);
        check(PowerTransfer.pull(source,sink,500)==0);
        check(source.getEnergyStored()==463 && sink.getEnergyStored()==100);
        trace.close();
        if (trace.checkError()) throw new java.io.IOException("Trace write failed");
    }
}
