package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Use the real block interaction on a live formed controller. This fixture
 * runs in the isolated registry batch and never modifies a shared world. */
final class NativeFrameTest {
    private static ServerPlayer actor;
    private static final String ONLY=System.getProperty("exile.qa.native","");
    private NativeFrameTest() {}

    static void join(GameTestHelper h) {
        actor=MockPlayers.join(h,"RailInstaller");
        actor.getInventory().selected=8;
    }
    static void leave() {
        MockPlayers.leave(actor);
        actor=null;
    }

    record Face(BlockPos at,Direction side,Role role) {
        static Face of(BlockPos centre,InterfacePlan.Mount mount,int turn) {
            var a=mount.at(turn);
            var s=mount.normal(turn);
            return new Face(centre.offset(a.x(),a.y(),a.z()),Direction.fromDelta(s.x(),0,s.z()),
                    Role.valueOf(mount.role().toUpperCase(Locale.ROOT)));
        }
        void use(ServerLevel level,ItemStack stack) {
            actor.setPos(at.relative(side,2).getCenter());
            actor.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=new BlockHitResult(at.getCenter().relative(side,.5),side,at,false);
            level.getBlockState(at).useItemOn(actor.getMainHandItem(),level,actor,InteractionHand.MAIN_HAND,hit);
        }
        boolean connected(ServerLevel level) {
            return switch(role) {
                case INPUT,OUTPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK,at,side)!=null;
                case RECEIVER,GENERATOR -> level.getCapability(Capabilities.EnergyStorage.BLOCK,at,side)!=null;
                case FLUID,DRAIN -> level.getCapability(Capabilities.FluidHandler.BLOCK,at,side)!=null;
                case PANEL -> true;
                default -> false;
            };
        }
    }

    static void build(GameTestHelper h,BlockPos centre,String id,String plan,String orientation) {
        if (id.equals("celestech:matter_injector") || id.equals("celestech:water_pump")) return;
        if (ONLY.equals("pilot") && !List.of("powered_furnace_block","resonant_pulverizer","banco_6",
                "plataforma_lanzamiento","laser_arm_block","unstable_container").contains(plan)) return;
        int yaw=List.of("north","east","south","west").indexOf(orientation);
        String key=id+"/"+plan+"/"+(yaw<0?orientation:"horizontal")+"/"+Math.max(0,yaw);
        var layout=NativeFrames.get(key);
        var level=h.getLevel();
        var controller=level.getBlockEntity(centre);
        h.assertTrue(layout!=null && layout.owner(controller),"Unavailable native frame design "+key);
        for (var p:layout.frames())
            h.assertTrue(level.hasChunkAt(centre.offset(p)) && level.isEmptyBlock(centre.offset(p)),"Frame obstructs original "+key+" "+p);
        for (int variant=0;variant<=1;variant++) {
            actor.getInventory().clearContent();
            var frame=layout.drawing().plan();
            var material=variant==0?frame.grades().getFirst():frame.grades().getLast();
            var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:"+material+"_machine_frame"));
            var paid=new ArrayList<Face>();
            try {
                for (var p:layout.frames()) level.setBlock(centre.offset(p),block.defaultBlockState(),2);
                h.assertTrue(layout.fits(level,centre),"Unfit native base "+key);
                AtlasTransfer capture=null;
                int total=0, fittings=0;
                for (int round=0;round<2;round++) {
                    paid.clear();
                    var mounts=frame.arrangements().get((variant+round)%2);
                    var probe=Face.of(centre,mounts.getFirst(),layout.turn());
                    var spare=layout.frames().stream().map(centre::offset).filter(p->mounts.stream()
                            .noneMatch(m->Face.of(centre,m,layout.turn()).at().equals(p))).min(Comparator.naturalOrder()).orElseThrow();
                    level.setBlock(spare,Blocks.STONE.defaultBlockState(),2);
                    var sample=FacadeItem.stack(Role.PANEL,PanelGrade.BRASS);
                    probe.use(level,sample);
                    h.assertTrue(!sample.isEmpty() && !MachineFrame.staged(level.getBlockState(probe.at())),"Non-frame accepted "+key);
                    level.setBlock(spare,block.defaultBlockState(),2);
                    var obstruction=probe.at.relative(probe.side);
                    h.assertTrue(level.isEmptyBlock(obstruction),"Occupied approach "+key);
                    level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),2);
                    probe.use(level,sample);
                    h.assertTrue(!sample.isEmpty() && !MachineFrame.staged(level.getBlockState(probe.at())),"Blocked face "+key);
                    level.setBlock(obstruction,Blocks.AIR.defaultBlockState(),2);
                    int rated=0;
                    var links=new ArrayList<NativeAccess>();
                    for (var mount:mounts) {
                        var at=Face.of(centre,mount,layout.turn());
                        var stack=FacadeItem.stack(at.role,at.role.rated() && variant==1?PanelGrade.BRONZE:PanelGrade.BRASS);
                        at.use(level,stack);
                        h.assertTrue(stack.isEmpty() && level.getBlockState(at.at).is(block)
                                && MachineFrame.staged(level.getBlockState(at.at)),"Unpaid or lost mount "+key+" "+at);
                        var part=(FormedPartBlockEntity)level.getBlockEntity(at.at);
                        var link=NativeAccess.link(part,at.side);
                        h.assertTrue(link!=null && link.owner()==controller && link.role()==at.role,"Missing link "+key+" "+at);
                        links.add(link);
                        paid.add(at);
                        h.assertTrue(at.connected(level),"Missing capability "+key+" "+at);
                        if (at.role.rated()) rated++;
                    }
                    h.assertTrue(NativeProbe.sample(level,controller,layout.drawing(),probe.side())!=null,
                            "Native presentation failure "+key+" "+probe.side());
                    var repeated=FacadeItem.stack(probe.role,PanelGrade.BRASS);
                    probe.use(level,repeated);
                    h.assertTrue(!repeated.isEmpty() && links.getFirst().open(),"Duplicate payment "+key);
                    if (round==0) capture=new AtlasTransfer(level,centre,layout);
                    else capture.finish(variant+1);
                    total+=paid.size();
                    fittings+=rated;
                    level.setBlock(spare,Blocks.AIR.defaultBlockState(),2);
                    for (var link:links) h.assertFalse(link.open(),"Handle remained active with gap "+key);
                    level.setBlock(spare,block.defaultBlockState(),2);
                    for (var link:links) h.assertTrue(link.open(),"Connection not restored "+key);
                    for (var f:paid) f.use(level,FormGameTest.hammer());
                    for (var f:paid) h.assertTrue(level.getBlockState(f.at).is(block)
                            && !MachineFrame.staged(level.getBlockState(f.at)),"Removal consumed frame "+key+" "+f);
                    for (var link:links) h.assertFalse(link.open(),"Stale handle after removal "+key);
                    h.assertTrue(level.getBlockEntity(centre)==controller && layout.owner(controller),"Original owner lost "+key);
                }
                System.out.println("M3845-RAILS "+key+" "+(variant+1)+" "+material+" "+layout.frames().size()+" "+total+" "+fittings);
            } finally {
                for (var p:layout.frames()) level.setBlock(centre.offset(p),Blocks.AIR.defaultBlockState(),2);
            }
        }
    }
}
