package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Same machines tested through two arrangements, including a short charge
 * of reagent, a real stopped cycle and recovery. Every tick is observed after
 * the block entities run. Only actual capability calls can supply the machines. */
@GameTestHolder("exile_wet")
@PrefixGameTestTemplate(false)
public final class WetLineTest {
    private record Run(String name,String bed,int slots,String tank,String input,String fluid,String output,
                       int take,int mb,int fe,int make,int jobs,int period) {}
    private static final List<Run> RECIPES=List.of(
        new Run("gas_wash_plant","wash",9,"gas","minecraft:raw_iron","chemlib:oxygen_fluid",
                "minecraft:iron_ingot",1,250,2000,3,3,100),
        new Run("dissolving_plant","dissolve",6,"acid","superbwarfare:scheelite","chemlib:hydrochloric_acid_fluid",
                "chemlib:tungsten_dust",1,250,4000,1,3,100),
        new Run("sintering_furnace","sinter",6,"argon","superbwarfare:raw_cemented_carbide_powder",
                "chemlib:argon_fluid","superbwarfare:cemented_carbide_ingot",2,100,48000,2,2,600));

    @GameTest(template="empty",batch="wet",timeoutTicks=1700)
    public static void processing(GameTestHelper h) {
        // Wilderness places the random test grid outside its world border.
        // Use a loaded volume in the actual world so vanilla ticks each controller.
        var base=new BlockPos(70,196,70);
        var at=base.subtract(h.absolutePos(BlockPos.ZERO));
        h.assertTrue(base.equals(h.absolutePos(at)),"Expected unrotated empty template");
        h.assertTrue(h.getLevel().getWorldBorder().isWithinBounds(base)
                && h.getLevel().getWorldBorder().isWithinBounds(base.offset(44,19,29)),"Outside the ticking world at "+base+" "+h.getLevel().getWorldBorder().getCenterX());
        Arena.whenLoaded(h,at.offset(-3,-2,-3),at.offset(44,19,29),()->{
            var lines=new ArrayList<Line>();
            for (var run:RECIPES) for (int grade=1;grade<=2;grade++) {
                var offset=base.offset(14*RECIPES.indexOf(run),0,13*(grade-1));
                lines.add(new Line(h,run,grade,offset));
            }
            h.runAfterDelay(1,new Runnable() {
                int tick=0;
                @Override public void run() {
                    tick++;
                    for (var line:lines) {
                        if (tick>line.end) continue;
                        line.observe(tick);
                        if (tick==line.end) line.finish();
                    }
                    if (tick==1235) h.succeed(); else h.runAfterDelay(1,this);
                }
            });
        });
    }

    private record Port(BlockPos at,Direction side) {}
    private static final class Line {
        final GameTestHelper h;
        final AtlasFixture rig;
        final FormedMasterBlockEntity m;
        final Run r;
        final String label;
        final long start;
        final int end;
        final IEnergyStorage receiver;
        final IItemHandler inlet, outlet;
        final IFluidHandler tank;
        int fe,mb,fed,shipped,batches;
        long event;

        Line(GameTestHelper h,Run r,int grade,BlockPos at) {
            this.h=h;
            this.r=r;
            label=r.name+"_"+grade;
            end=r.period==600?1235:335;
            var level=h.getLevel();
            rig=new AtlasFixture(level);
            rig.prepare(ResourceLocation.parse("exile_core:"+r.name),grade,at);
            rig.form(h.makeMockPlayer(GameType.SURVIVAL));
            m=rig.machine();
            start=level.getGameTime();
            var controller=m.getBlockPos();
            check(m.getBlockState().getValue(FormedMasterBlock.TICKING) && level.shouldTickBlocksAt(controller)
                    && level.getWorldBorder().isWithinBounds(controller),"Inactive block or chunk");
            var a=port(Role.INPUT);
            var b=port(Role.OUTPUT);
            var c=port(Role.FLUID);
            var d=port(Role.RECEIVER);
            inlet=level.getCapability(Capabilities.ItemHandler.BLOCK,a.at,a.side);
            outlet=level.getCapability(Capabilities.ItemHandler.BLOCK,b.at,b.side);
            tank=level.getCapability(Capabilities.FluidHandler.BLOCK,c.at,c.side);
            receiver=level.getCapability(Capabilities.EnergyStorage.BLOCK,d.at,d.side);
            check(inlet!=null && outlet!=null && tank!=null && receiver!=null,"Disconnected port "+a+" "+b+" "+c+" "+d);
            check(tank.fill(new FluidStack(Fluids.WATER,1000),IFluidHandler.FluidAction.EXECUTE)==0,"Wrong fluid");
            check(m.data().getLong("next")==start+r.period,"Initial schedule");
            System.out.println("M3845-WET-CONFIG "+label+","+start+","+m.getBlockPos().asLong());
        }

        Port port(Role role) {
            for (var offset:m.frameOffsets()) {
                var at=m.getBlockPos().offset(offset);
                if (m.level().getBlockEntity(at) instanceof FormedPartBlockEntity part && part.fitted()) {
                    for (var side:part.rack().faces()) if (part.rack().role(side)==role) return new Port(at,side);
                }
            }
            throw new IllegalStateException("Missing "+role+" on "+label);
        }
        void check(boolean condition,String msg) { h.assertTrue(condition,label+" "+msg); }

        void supply(int t) {
            if (t==185 || t==231) MachineSettings.set(m,MachineSettings.RUN,t==185?1:0);
            int left=r.jobs*r.fe-fe;
            if (left>0) {
                int quote=receiver.receiveEnergy(left,true);
                int n=receiver.receiveEnergy(left,false);
                check(n==quote && n>0,"Power "+quote+" / "+n);
                fe+=n;
            }
            int owing=r.take*r.jobs-fed;
            if (owing>0) {
                var stack=new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(r.input)).orElseThrow(),owing);
                int quote=owing-inlet.insertItem(0,stack,true).getCount();
                int n=owing-inlet.insertItem(0,stack,false).getCount();
                check(n==quote && n>0,"Input "+r.input+" "+quote+" / "+n);
                fed+=n;
            }
            int need=(t<r.period+40?1:r.jobs)*r.mb-mb;
            if (need>0) {
                var reagent=new FluidStack(BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(r.fluid)).orElseThrow(),need);
                int quote=tank.fill(reagent,IFluidHandler.FluidAction.SIMULATE);
                int n=tank.fill(reagent,IFluidHandler.FluidAction.EXECUTE);
                check(n==quote && n>0,"Fluid "+r.fluid+" "+quote+" / "+n);
                mb+=n;
            }
            if (t>=r.period+24) {
                int quote=outlet.extractItem(0,64,true).getCount();
                var out=outlet.extractItem(0,64,false);
                check(quote==out.getCount() && (out.isEmpty() || out.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.output)))),"Output "+out);
                shipped+=out.getCount();
            }
        }

        void observe(int tick) {
            check(m.level().getGameTime()-start==tick,"Tick gap");
            var registry=m.level().registryAccess();
            var job=ProcessWork.Job.read(m.data(),registry);
            if (job.start()>event) {
                check(job.start()==tick+start && job.period()==r.period && job.inputs().size()==1
                        && job.outputs().size()==1 && job.reagents().size()==1 && job.products().isEmpty(),"Inaccurate work payload "+job);
                event=job.start();
                var in=job.inputs().getFirst();
                var out=job.outputs().getFirst();
                var fluid=job.reagents().getFirst();
                int number=in.units()/r.take;
                check(number>0 && r.take*number==in.units() && out.units()==r.make*number
                        && fluid.getAmount()==r.mb*number && in.sample().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.input)))
                        && out.sample().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.output)))
                        && fluid.getFluid()==BuiltInRegistries.FLUID.get(ResourceLocation.parse(r.fluid)),"Wrong visible cargo "+job);
                var copy=ProcessWork.Job.read(m.getUpdateTag(registry).getCompound("data"),registry);
                check(copy.start()==event && copy.reagents().getFirst().getAmount()==fluid.getAmount()
                        && copy.outputs().getFirst().units()==out.units(),"Incomplete client payload");
                System.out.println("M3845-WET-COMMIT "+label+","+tick+","+in.units()+","+fluid.getAmount()+","+out.units());
                batches+=number;
            }
            supply(tick);
            var stock=FormedStock.read(m.data(),r.bed,r.slots,registry);
            int stored=FormedFluidFaces.Tank.held(m,r.tank).getAmount();
            int power=FormedEnergyFaces.Charge.stored(m,"charge");
            check(fed==stock.count()+batches*r.take && shipped+stock.made()==batches*r.make
                    && mb==stored+batches*r.mb && fe==power+batches*r.fe,"Conservation at "+tick);
            System.out.println("M3845-WET-TICK "+label+","+tick+","+fed+","+mb+","+fe+","+stock.count()+","+stored+","+power+","
                    +stock.made()+","+shipped+","+batches+","+new FormedHost(m).state().kind().name()+","+m.data().getLong("next"));
        }
        void finish() {
            check(batches==r.jobs && shipped==batches*r.make,"Incomplete work "+batches+" / "+shipped);
            rig.verify();
            rig.clear(true);
            check(receiver.receiveEnergy(1,false)==0 && inlet.getSlots()==0,"Live handle after dismantling");
            System.out.println("M3845-WET-END "+label);
        }
    }
}
