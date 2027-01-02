package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.ArrayList;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FrameDesignGameTest {
    private static ResourceLocation id(String name) { return ResourceLocation.parse("exile_core:"+name); }
    private static Block frame(String name) {
        return BuiltInRegistries.BLOCK.getOptional(id(name+"_machine_frame")).orElseThrow();
    }

    @GameTest(template="empty",batch="exile_designs")
    public static void designTable(GameTestHelper h) {
        var bad=new ArrayList<String>();
        int total=0, core=0;
        for (var entry:FormTable.INSTANCE.all().entrySet()) {
            var key=entry.getKey();
            var spec=entry.getValue();
            var plan=FramePlans.get(key,spec);
            if (plan==null) {
                if (key.getNamespace().equals("exile_core")) bad.add(key.toString());
                continue;
            }
            var base=MultiblockTable.INSTANCE.get(key).orElseThrow();
            var pattern=FramePlans.alternative(base,spec).pattern();
            var layout=new FormLayout(pattern,0,spec);
            h.assertTrue(plan.matches(FramePlans.eligible(base)),"material drift "+key);
            h.assertTrue(layout.kept().equals(new FormLayout(base.pattern(),0,spec).kept()),"moved retained blocks "+key);
            for (var service:plan.ports().entrySet())
                h.assertTrue(!layout.cellsOf(service.getValue()).isEmpty(),"missing "+service+" on "+key);
            h.assertTrue(!pattern.cellsOf(plan.frame().charAt(0),0).isEmpty(),"no frame "+key);
            h.assertTrue(FrameBenefits.structural(key)==FrameDrawings.alternative(base).isPresent(),
                    "offer disagrees with structural policy "+key);
            System.out.println("M3845-DESIGN "+key+" "+(FrameBenefits.structural(key)?"OFFER":"LEGACY"));
            total++;
            if (key.getNamespace().equals("exile_core")) core++;
        }
        // Two Core processes consume Frontier-only resources. FormTable deliberately omits them without Frontier.
        int expected=net.neoforged.fml.ModList.get().isLoaded("exile_frontier")?74:72;
        h.assertTrue(core==expected && bad.isEmpty(),"expected core designs, loaded "+total+" missing "+bad);
        System.out.println("EXILE_FRAME_DESIGNS "+total);
        h.succeed();
    }

    @GameTest(template="empty",batch="exile_riddle",timeoutTicks=150)
    public static void primitive(GameTestHelper h) {
        var f=FormGameTest.build(h,id("gravel_riddle"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        for (int x:new int[]{-1,1}) h.setBlock(c.offset(x,0,0),frame("primitive"));
        h.setBlock(c.below(),Blocks.DIRT);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())!=FormService.Outcome.FORMED,"dirt accepted as timber");
        h.setBlock(c.below(),Blocks.BIRCH_LOG);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"valid log refused");
        var master=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var west=h.absolutePos(c.west());
        var east=h.absolutePos(c.east());
        h.assertTrue(FrameSocket.mount(master,west,Direction.WEST,FacadeItem.stack(Role.INPUT,PanelGrade.COBALT)),"inlet");
        h.assertTrue(FrameSocket.mount(master,east,Direction.EAST,FacadeItem.stack(Role.OUTPUT,PanelGrade.BRASS)),"outlet");
        h.assertTrue(FrameSocket.mount(master,east,Direction.SOUTH,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)),"panel");
        h.assertTrue(!FrameSocket.mount(master,east,Direction.NORTH,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS)),"free FE port");
        var cap=Capabilities.ItemHandler.BLOCK;
        var in=level.getCapability(cap,west,Direction.WEST);
        var out=level.getCapability(cap,east,Direction.EAST);
        h.assertTrue(in!=null && out!=null,"missing stock handlers");
        h.assertTrue(in.insertItem(0,new ItemStack(Items.GRAVEL,3),true).isEmpty()
                && in.getStackInSlot(0).isEmpty(),"probe modified stock");
        h.assertTrue(in.insertItem(0,new ItemStack(Items.GRAVEL,3),false).isEmpty(),"failed insert");
        h.runAfterDelay(51,()->{
            h.assertTrue(in.getStackInSlot(0).getCount()==3 && out.getStackInSlot(0).isEmpty(),"unpowered work");
            var actor=MockPlayers.join(h,"RiddleOperator");
            try {
                var side=Direction.SOUTH;
                var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
                actor.setItemInHand(hand,ItemStack.EMPTY);
                actor.setPos(west.south(2).getCenter());
                var hit=new net.minecraft.world.phys.BlockHitResult(west.getCenter().relative(side,.5),side,west,false);
                h.assertTrue(FrameSocket.mount(master,west,side,FacadeItem.stack(Role.CRANK,PanelGrade.PRIMITIVE)),"crank refused");
                level.getBlockState(west).useItemOn(ItemStack.EMPTY,level,actor,hand,hit);
                h.assertTrue(in.getStackInSlot(0).isEmpty(),"payment retained after turn");
                h.assertTrue(in.insertItem(0,new ItemStack(Items.GRAVEL,3),false).isEmpty(),"refill");
                level.getBlockState(west).useItemOn(ItemStack.EMPTY,level,actor,hand,hit);
                h.assertTrue(in.getStackInSlot(0).getCount()==3,"recovery bypassed");
                h.assertTrue(FrameSocket.mount(master,west,side,ItemStack.EMPTY),"lost crank");
                h.assertTrue(master.originalAt(west.subtract(master.controllerPos())).is(frame("primitive")),"lost frame");
            } finally {
                MockPlayers.leave(actor);
            }
            h.assertTrue(out.extractItem(0,9,false).is(Items.FLINT) && out.getStackInSlot(0).isEmpty(),"yield mismatch");
            h.assertTrue(master.originalAt(BlockPos.ZERO.below()).is(Blocks.BIRCH_LOG),"substitution lost");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="exile_catalytic")
    public static void twoTanks(GameTestHelper h) {
        var c=new BlockPos(4,2,3);
        var level=h.getLevel();
        Block[][] stock={{Blocks.COPPER_BLOCK,BuiltInRegistries.BLOCK.get(id("sample_prism")),Blocks.IRON_BLOCK},
                {Blocks.REDSTONE_BLOCK,Blocks.HOPPER,BuiltInRegistries.BLOCK.get(id("catalyst_window"))}};
        for (int x=-1;x<=1;x++) {
            h.setBlock(c.offset(x,-1,0),frame("bronze"));
            for (int y=0;y<=1;y++) h.setBlock(c.offset(x,y,0),stock[y][x+1]);
        }
        var hammer=FormGameTest.hammer();
        h.setBlock(c.below(),frame("primitive"));
        h.assertTrue(FormGameTest.strikeAt(h,c,hammer)!=FormService.Outcome.FORMED,"undergrade footing fell back");
        h.setBlock(c.below(),Blocks.AIR);
        h.assertTrue(FormGameTest.strikeAt(h,c,hammer)!=FormService.Outcome.FORMED,"incomplete footing fell back");
        h.setBlock(c.below(),frame("bronze"));
        h.assertTrue(FormGameTest.strikeAt(h,c,hammer)==FormService.Outcome.FORMED,"plant refused");
        var master=(FormedMasterBlockEntity)h.getBlockEntity(c);
        h.assertTrue(master.frameOffsets().size()==3 && master.layout().bounds().minY()==-1,"formed legacy layout");
        var mid=h.absolutePos(c.below());
        var west=mid.west();
        var east=mid.east();
        h.assertTrue(FrameSocket.mount(master,mid,Direction.SOUTH,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)),"panel");
        h.assertTrue(FrameSocket.mount(master,west,Direction.WEST,FacadeItem.stack(Role.INPUT,PanelGrade.BRASS)),"feed");
        h.assertTrue(FrameSocket.mount(master,east,Direction.EAST,FacadeItem.stack(Role.OUTPUT,PanelGrade.BRONZE)),"out");
        h.assertTrue(FrameSocket.mount(master,mid,Direction.NORTH,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRONZE)),"receiver");
        h.assertTrue(FrameSocket.mount(master,west,Direction.NORTH,FacadeItem.stack(Role.FLUID,PanelGrade.BRASS)),"fluid");
        h.assertTrue(FrameSocket.mount(master,west,Direction.SOUTH,FacadeItem.stack(Role.DRAIN,PanelGrade.BRASS)),"drain");
        h.assertTrue(FrameSocket.mount(master,east,Direction.NORTH,FacadeItem.stack(Role.METER,PanelGrade.BRASS)),"meter");
        var fluid=Capabilities.FluidHandler.BLOCK;
        var tank=level.getCapability(fluid,west,Direction.NORTH);
        var drain=level.getCapability(fluid,west,Direction.SOUTH);
        h.assertTrue(tank!=null && drain!=null,"missing fluid port");
        h.assertTrue(!drain.isFluidValid(0,new net.neoforged.neoforge.fluids.FluidStack(
                net.minecraft.world.level.material.Fluids.WATER,1000)),"output accepts water");
        h.assertTrue(FrameTelemetry.connections(master).size()==5,"missing connection "+FrameTelemetry.connections(master));
        var save=master.saveWithId(level.registryAccess());
        master.loadWithComponents(save,level.registryAccess());
        h.assertTrue(master.layout().bounds().minY()==-1 && FrameTelemetry.connections(master).size()==5,"lost course on reload");
        h.succeed();
    }

    @GameTest(template="empty",batch="exile_grade")
    public static void loadGrade(GameTestHelper h) {
        var f=FormGameTest.build(h,id("machine_shop"),FormGameTest.hammer());
        var c=f.controller();
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame("steel"));
        var corner=c.offset(-2,0,1);
        h.setBlock(corner,frame("bronze"));
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())!=FormService.Outcome.FORMED,"undergrade frame admitted");
        h.setBlock(corner,frame("cobalt"));
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"structural upgrade refused");
        h.assertTrue(h.getBlockState(corner).is(frame("cobalt")),"frame replaced");
        h.succeed();
    }
}
