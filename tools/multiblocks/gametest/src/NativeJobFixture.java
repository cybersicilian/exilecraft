package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Fund a job through its physical connections. Keep the controller and
 * original native parts untouched. Reject stale transactions on removal. */
final class NativeJobFixture {
    private final GameTestHelper h;
    private final NativeFrames.Layout design;
    private final BlockPos centre;
    final Map<Role,NativeFrameTest.Face> faces=new EnumMap<>(Role.class);
    final IEnergyStorage power;
    private final IItemHandler feed,drain;

    NativeJobFixture(GameTestHelper h,BlockPos centre,int route) {
        this.h=h;
        this.centre=centre;
        var level=h.getLevel();
        var owner=level.getBlockEntity(centre);
        var choices=NativeFrames.layouts().values().stream().filter(d->d.owner(owner)).toList();
        h.assertTrue(choices.size()==1,"Wrong native host "+choices.size());
        design=choices.getFirst();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        for (var offset:design.frames()) {
            var pos=centre.offset(offset);
            h.assertTrue(level.isEmptyBlock(pos),"Native member overwritten at "+offset);
            level.setBlock(pos,frame.defaultBlockState(),2);
        }
        NativeFrameTest.join(h);
        try {
            for (var entry:design.drawing().plan().arrangements().get(route)) {
                var at=NativeFrameTest.Face.of(centre,entry,design.turn());
                var paid=FacadeItem.stack(at.role(),at.role().rated()?PanelGrade.COBALT:PanelGrade.BRASS);
                at.use(level,paid);
                h.assertTrue(paid.isEmpty() && at.connected(level),"No paid endpoint "+entry);
                faces.putIfAbsent(at.role(),at);
            }
        } finally {
            NativeFrameTest.leave();
        }
        var inlet=faces.get(Role.INPUT);
        var outlet=faces.get(Role.OUTPUT);
        var cable=faces.get(Role.RECEIVER);
        feed=level.getCapability(Capabilities.ItemHandler.BLOCK,inlet.at(),inlet.side());
        drain=level.getCapability(Capabilities.ItemHandler.BLOCK,outlet.at(),outlet.side());
        power=level.getCapability(Capabilities.EnergyStorage.BLOCK,cable.at(),cable.side());
        h.assertTrue(feed!=null && drain!=null && power!=null && power.canReceive(),"Native sockets closed");
        if (!faces.containsKey(Role.FLUID)) System.out.println("M3845-ROUTE "+design.key()+" "+route+" "+inlet.side()+" "+outlet.side()+" "+cable.side());
    }

    /** Quote and pay on a loaded server tick. Keep the empty machine paused
     * until the entire original comparison charge has been delivered. */
    void supply(int target,Item source,Runnable start) {
        int[] paid={0};
        for (int i=1;i<=80;i++) {
            int tick=i;
            h.runAfterDelay(tick,()->{
                if (paid[0]<target) {
                    int left=target-paid[0];
                    int quote=power.receiveEnergy(left,true);
                    int before=power.getEnergyStored();
                    int accepted=power.receiveEnergy(left,false);
                    h.assertTrue(quote==accepted && accepted<=7500 && accepted>=0
                            && power.getEnergyStored()-before==accepted,"Charge mismatch "+tick+" "+quote+" "+accepted);
                    paid[0]+=accepted;
                    System.out.println("M3845-NATIVE-FE "+design.key()+" "+tick+" "+quote+" "+accepted+" "+paid[0]);
                }
                if (tick!=80) return;
                h.assertTrue(paid[0]==target && power.getEnergyStored()==target,"Native FE stalled at "+paid[0]);
                var offered=new ItemStack(source);
                h.assertTrue(drain.insertItem(0,offered,true).getCount()==1 && feed.extractItem(0,1,true).isEmpty(),
                        "Bypassed one-way panel");
                h.assertTrue(feed.insertItem(0,offered,true).isEmpty() && feed.getStackInSlot(0).isEmpty()
                        && feed.insertItem(0,offered,false).isEmpty() && feed.getStackInSlot(0).is(source),
                        "Native inlet refused "+source);
                NativeSightTest.passage(h,faces.get(Role.INPUT),source,null,1);
                start.run();
            });
        }
    }

    net.neoforged.neoforge.fluids.capability.IFluidHandler tank(Role role) {
        var f=faces.get(role);
        return h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, f.at(),f.side());
    }

    void dismantle() {
        for (var offset:design.frames()) h.getLevel().setBlock(centre.offset(offset),Blocks.AIR.defaultBlockState(),2);
    }

    void collect(Item product) {
        int paid=0;
        for (int i=0;i<drain.getSlots();i++) {
            var quote=drain.extractItem(i,64,true);
            if (quote.isEmpty()) continue;
            h.assertTrue(quote.is(product),"Unexpected native output "+quote);
            var result=drain.extractItem(i,64,false);
            h.assertTrue(ItemStack.matches(quote,result),"Output changed after simulation");
            paid+=result.getCount();
        }
        h.assertTrue(paid==1,"Output hatch supplied "+paid);
        NativeSightTest.passage(h,faces.get(Role.OUTPUT),product,null,1);
        int charge=power.getEnergyStored();
        dismantle();
        h.assertTrue(power.receiveEnergy(1,false)==0 && feed.insertItem(0,new ItemStack(product),false).is(product)
                && drain.extractItem(0,1,false).isEmpty(),"Native controller retained a removed endpoint");
        System.out.println("M3845-NATIVE-TAKEN "+design.key()+" "+paid+" "+charge);
    }
}
