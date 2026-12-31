package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.power.fusion.FusionReactor;
import com.cybersicilian.exile_core.world.capture.SpringHouse;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

@GameTestHolder("exile_drawing")
@PrefixGameTestTemplate(false)
public final class DeliveryTest {
    @GameTest(template="empty",batch="drawing_17",timeoutTicks=600)
    public static void automaticOutputs(GameTestHelper h) {
        var base=new BlockPos(70,152,70);
        var at=base.subtract(h.absolutePos(BlockPos.ZERO));
        Arena.whenLoaded(h,at.offset(-3,-4,-3),at.offset(31,106,25),()->{
            for (int mode=1;mode<=2;mode++) {
                run(h,mode,true,base.east(13*(mode-1)));
                run(h,mode,false,base.east(13*(mode-1)).south(12));
            }
            System.out.println("M3845-DRAWING automaticOutputs");
            h.succeed();
        });
    }

    private static void run(GameTestHelper h,int variant,boolean power,BlockPos base) {
        var level=h.getLevel();
        var rig=new AtlasFixture(level);
        var role=power?Role.GENERATOR:Role.DRAIN;
        var id=power?FusionReactor.ID:SpringHouse.ID;
        var center=power?base.offset(2,0,4):base.offset(1,0,1);
        int interval=power?10:100;
        // Fire the production pass at its actual schedule, in a loaded chunk.
        base=base.above(Math.floorMod(-level.getGameTime()-center.asLong(),interval));
        var placed=new ArrayList<BlockPos>();
        try {
            rig.prepare(id,variant,base);
            var former=rig.preparedPart(power?"power_port":"spout");
            rig.form(h.makeMockPlayer(GameType.SURVIVAL));
            var m=rig.machine();
            h.assertTrue(Math.floorMod(level.getGameTime()+m.controllerPos().asLong(),interval)==0,"pass boundary");
            var legacy=power?former.east():former.south();
            place(h,level,power,legacy,placed);
            var ends=new ArrayList<MachineAccess>();
            for (var offset:m.frameOffsets()) {
                var pos=m.controllerPos().offset(offset);
                var part=(FormedPartBlockEntity)level.getBlockEntity(pos);
                if (!part.fitted()) continue;
                for (var face:part.rack().faces()) if (part.rack().role(face)==role) {
                    place(h,level,power,pos.relative(face),placed);
                    ends.add(new MachineAccess(pos,face));
                }
            }
            h.assertTrue(ends.size()==2,"both expansion routes");
            if (power) {
                BeamCharge.fill(m,FusionReactor.igniteFe(),FusionReactor.igniteFe());
                var fuel=new FusionReactor.Fuel() {
                    int left=1;
                    public int held(){ return left; }
                    public int draw(int n){ int got=Math.min(left,n); left-=got; return got; }
                };
                h.assertTrue(FusionReactor.ignite(m,fuel) && FusionReactor.burn(m,10,fuel)>0 && fuel.held()==0,"burn");
            } else {
                var tank=SpringHouse.tank(m);
                h.assertTrue(FormedFluidFaces.Tank.put(m,tank.key(),tank.capacity(),
                        new FluidStack(Fluids.WATER,tank.capacity()))==tank.capacity(),"fill the basin");
                h.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK,m.getBlockPos(),null)==null,
                        "the alternate basin bypassed the drain");
            }
            if (power) MachineSettings.set(m,MachineSettings.RUN,1);
            MachineSettings.set(m,MachineSettings.EJECT,1);
            var machine=FormBehaviours.of(id).orElseThrow();
            machine.serverTick(m);
            h.assertTrue(placed.stream().allMatch(p -> stored(level,power,p)==0),"stopped delivery");
            MachineSettings.set(m,MachineSettings.EJECT,0);
            for (var e:ends) {
                if (power) {
                    var cable=level.getCapability(Capabilities.EnergyStorage.BLOCK,e.at(),e.side());
                    int allowed=cable.extractEnergy(100000,true);
                    h.assertTrue(allowed>125 && cable.extractEnergy(allowed-125,false)==allowed-125,"cable pull "+allowed);
                } else {
                    var pipe=level.getCapability(Capabilities.FluidHandler.BLOCK,e.at(),e.side());
                    int allowed=pipe.drain(100000,SIMULATE).getAmount();
                    h.assertTrue(allowed>125 && pipe.drain(allowed-125,EXECUTE).getAmount()==allowed-125,"pipe pull "+allowed);
                }
            }
            if (!power) {
                var tank=SpringHouse.tank(m);
                FormedFluidFaces.Tank.put(m,tank.key(),tank.capacity(),new FluidStack(Fluids.WATER,tank.capacity()));
            }
            long before=stock(m,power);
            machine.serverTick(m);
            h.assertTrue(stored(level,power,legacy)==0,"old port sent from inside the structure");
            for (var e:ends) {
                var to=e.at().relative(e.side());
                h.assertTrue(stored(level,power,to)==125,"shared outgoing allowance "+id+" "+stored(level,power,to));
            }
            h.assertTrue(before-stock(m,power)==250,"active payment");
            if (!power) {
                var flows=ProcessWork.Passage.all(m.data(),level.registryAccess(),ProcessWork.OUTFLOW);
                h.assertTrue(flows.size()==2 && flows.stream().allMatch(flow -> flow.liquid().getAmount()==250*variant
                        && flow.liquid().getFluid()==Fluids.WATER && ends.stream().anyMatch(e ->
                        e.at().equals(m.controllerPos().offset(flow.offset())) && e.side()==flow.side())),
                        "both physical spouts and their actual same-tick quantities");
            }
            if (power) FusionReactor.INSTANCE.serverTick(m); else h.assertTrue(FrameDelivery.liquid(SpringHouse.tank(m),250)==0,"repeated pour");
            h.assertTrue(before-stock(m,power)==250,"repeated payment");
            rig.verify();
            System.out.println("M3845-DELIVERY "+id+" "+variant+" "+before+" "+stock(m,power)+" 125 125 0");
        } finally {
            for (var pos:placed) level.setBlock(pos,Blocks.AIR.defaultBlockState(),FormService.QUIET);
            rig.clear(true);
        }
    }

    private static long stock(FormedMasterBlockEntity m,boolean power) {
        return power?FusionReactor.energy(m):SpringHouse.tank(m).getFluidInTank(0).getAmount();
    }
    private static long stored(ServerLevel level,boolean power,BlockPos pos) {
        return power?level.getCapability(Capabilities.EnergyStorage.BLOCK,pos,net.minecraft.core.Direction.DOWN).getEnergyStored()
                :level.getCapability(Capabilities.FluidHandler.BLOCK,pos,null).getFluidInTank(0).getAmount();
    }
    private static void place(GameTestHelper h,ServerLevel level,boolean power,BlockPos pos,ArrayList<BlockPos> placed) {
        h.assertTrue(level.getBlockState(pos).isAir(),"occupied neighbor "+pos);
        var key=ResourceLocation.parse(power?"exile_core:electric_heater":"create:fluid_tank");
        var sink=BuiltInRegistries.BLOCK.getOptional(key).orElseThrow();
        level.setBlock(pos,sink.defaultBlockState(),FormService.QUIET);
        placed.add(pos);
        h.assertTrue(stored(level,power,pos)==0,"new sink");
    }
}
