package com.cybersicilian.exile_core.multiblock.form;

import com.crist.celestech.procesado.ProcesadoBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** Stop mid-cycle without power, fill the product tank, then pull both gases
 * through the same mounted drain. Read the original tanks at every step. */
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class ElectrolyzerTest {
    private static final int END=2100;
    private static String fluid(FluidStack f) {
        return f.isEmpty()?"":BuiltInRegistries.FLUID.getKey(f.getFluid()).toString();
    }

    @GameTest(template="empty",batch="i_pem",timeoutTicks=2300)
    public static void electrolysis(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(4,3,4));
        var level=h.getLevel();
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:pem_electrolyzer")).orElseThrow();
        var state=block.defaultBlockState();
        level.setBlock(pos,state,2);
        block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        var be=(ProcesadoBE)level.getBlockEntity(pos);
        be.comprobarEstructura();
        h.assertTrue(be.isFormado(),"Unformed electrolyzer");
        var machine=new NativeJobFixture(h,pos,0);
        var supply=machine.tank(Role.FLUID);
        var drain=machine.tank(Role.DRAIN);
        var power=machine.power;
        h.assertTrue(supply!=null && drain!=null && supply.getTanks()==3 && drain.getTanks()==3,"Missing tanks");
        var batch=new FluidStack(Fluids.WATER,1000);
        h.assertTrue(drain.fill(batch,SIMULATE)==0 && supply.fill(new FluidStack(Fluids.LAVA,1000),SIMULATE)==0,
                "Wrong tank accepted water or lava");
        int[] delivered={0,0,0,0};
        for (int i=1;i<=END;i++) {
            int t=i;
            h.runAfterDelay(t,()->{
                NativeSightTest.wet(h,machine.faces.get(Role.PANEL),t,be);
                if (t==2) {
                    h.assertTrue(be.receta()!=null,"Missing water recipe");
                    var gases=be.receta().fluidosSalida();
                    System.out.println("M3845-GASES "+gases);
                    h.assertTrue(gases.size()==2 && be.hidrogeno().isFluidValid(gases.getFirst())
                            && be.oxigeno().isFluidValid(gases.getLast()),"Exilecraft recipe and tanks disagree "+gases);
                }
                int powerIn=0,waterIn=0;
                if (t==1 || t>40 && delivered[0]<38000) {
                    int offer=t==1?200:Math.min(4000,38000-delivered[0]);
                    int quote=power.receiveEnergy(offer,true);
                    powerIn=power.receiveEnergy(offer,false);
                    h.assertTrue(powerIn==quote && powerIn>=0 && powerIn<=offer,"Transgressed power limit");
                    delivered[0]+=powerIn;
                }
                if (delivered[1]<9000) {
                    var water=batch.copyWithAmount(Math.min(batch.getAmount(),9000-delivered[1]));
                    int before=be.agua().getFluidAmount();
                    int quote=supply.fill(water,SIMULATE);
                    h.assertTrue(before==be.agua().getFluidAmount(),"Quote filled a tank");
                    waterIn=supply.fill(water,EXECUTE);
                    h.assertTrue(waterIn==quote && quote<=750 && before+waterIn==be.agua().getFluidAmount()
                            && supply.drain(100,EXECUTE).isEmpty(),"Cannot isolate one inlet allowance");
                    if (waterIn>0) NativeSightTest.passage(h,machine.faces.get(Role.FLUID),null,water,waterIn);
                    delivered[1]+=waterIn;
                }
                FluidStack removed=FluidStack.EMPTY;
                if (t==1700 || t==1701 || t==1710 || t>=2000 && t<2020) {
                    var quote=drain.drain(1000,SIMULATE);
                    removed=drain.drain(1000,EXECUTE);
                    h.assertTrue(quote.getAmount()==removed.getAmount() && fluid(quote).equals(fluid(removed))
                            && removed.getAmount()<=750,"Invalid drain quote");
                    if (!removed.isEmpty()) {
                        int index=switch(fluid(removed)) {
                            case "chemlib:hydrogen_fluid" -> 2;
                            case "chemlib:oxygen_fluid" -> 3;
                            default -> throw new IllegalStateException("Wrong product "+removed);
                        };
                        NativeSightTest.passage(h,machine.faces.get(Role.DRAIN),null,removed,removed.getAmount());
                        delivered[index]+=removed.getAmount();
                        h.assertTrue(removed.getAmount()<750 || drain.drain(1000,EXECUTE).isEmpty(),"Drain limit counted twice");
                    }
                }
                int charge=be.energia().getEnergyStored();
                int water=be.agua().getFluidAmount(),gas=be.hidrogeno().getFluidAmount(),oxygen=be.oxigeno().getFluidAmount();
                System.out.println("M3845-PEM "+t+","+powerIn+","+waterIn+","+fluid(removed)+","+removed.getAmount()+","
                        +charge+","+water+","+gas+","+oxygen+","+be.progreso()+","+be.estado()+","+be.pausa()+","
                        +be.avanzando()+","+be.isFormado());
                h.assertTrue(be.isFormado() && water+gas+delivered[2]==delivered[1]
                        && 2*(oxygen+delivered[3])==gas+delivered[2] && charge>=0 && charge<=delivered[0],"Water or power lost at "+t);
                if (t==END) {
                    h.assertTrue(delivered[0]==38000 && charge==1800 && delivered[1]==9000 && delivered[2]==9000
                            && delivered[3]==4500 && water+gas+oxygen==0,"PEM balance "+java.util.Arrays.toString(delivered));
                    machine.dismantle();
                    h.assertTrue(supply.fill(batch,EXECUTE)==0 && drain.drain(1,EXECUTE).isEmpty(),"Stale tank handle");
                    level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
                    level.setBlock(pos.east(),Blocks.AIR.defaultBlockState(),2);
                    h.succeed();
                }
            });
        }
    }
}
