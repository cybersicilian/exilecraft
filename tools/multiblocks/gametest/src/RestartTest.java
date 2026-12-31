package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Deliberately outside the template cleared by GameTest. Run only in two fresh test directories.
 * The second JVM must recover the chunk and SavedData from an unchanged copy of the first world. */
@GameTestHolder("exile_reboot")
@PrefixGameTestTemplate(false)
public final class RestartTest {
    private static final BlockPos C=new BlockPos(88,74,88);
    private static final BlockPos A=C.offset(-2,0,1), B=C.offset(-1,0,1);
    private static final BlockPos IN=C.offset(1,0,1), OUT=C.offset(2,0,1);
    private static final BlockPos STAGED=C.east(4), ORPHAN=C.east(256);
    private static final Direction S=Direction.SOUTH;

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:"+name)).orElseThrow();
    }

    private static void place(ServerLevel level,BlockPos pos,Block block) {
        level.setBlock(pos,block.defaultBlockState(),FormService.QUIET);
    }

    private static void build(GameTestHelper h) {
        var level=h.getLevel();
        h.assertTrue(level.getBlockState(C).isAir(),"not a new test world");
        place(level,C,Blocks.STONECUTTER);
        place(level,C.north(),block("saw_arbor"));
        place(level,C.south(),Blocks.STRIPPED_SPRUCE_LOG);
        for (int x=1;x<=2;x++) {
            place(level,C.west(x),block("sawhorse"));
            place(level,C.east(x),block("oak_crafting_stump"));
        }
        var frame=block("steel_machine_frame");
        for (var pos:new BlockPos[]{A,B,IN,OUT}) place(level,pos,frame);
        var actor=h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(FormService.strike(level,C,actor,FormGameTest.hammer())==FormService.Outcome.FORMED,"mill refused");
        var m=(FormedMasterBlockEntity)level.getBlockEntity(C);
        h.assertTrue(FrameSocket.mount(m,A,S,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS))
                && FrameSocket.mount(m,B,S,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRONZE))
                && FrameSocket.mount(m,IN,S,FacadeItem.stack(Role.INPUT,PanelGrade.COBALT))
                && FrameSocket.mount(m,OUT,S,FacadeItem.stack(Role.OUTPUT,PanelGrade.BRASS))
                && FrameSocket.mount(m,A,Direction.WEST,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)),"mounting");
        var charge=Capabilities.EnergyStorage.BLOCK;
        h.assertTrue(level.getCapability(charge,A,S).receiveEnergy(850,false)==800
                && level.getCapability(charge,B,S).receiveEnergy(400,false)==400,"supply");
        h.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK,IN,S)
                .insertItem(0,new ItemStack(Items.STRIPPED_OAK_LOG,3),false).isEmpty(),"initial logs");
        MachineSettings.set(m,MachineSettings.RUN,1);
        level.setBlock(STAGED,frame.defaultBlockState().setValue(MachineFrame.STAGED,true),FormService.QUIET);
        var loose=(FormedPartBlockEntity)level.getBlockEntity(STAGED);
        loose.set(STAGED,frame.defaultBlockState(),null);
        loose.rack().replace(S,FacadeItem.stack(Role.INPUT,PanelGrade.BRONZE));
        loose.setChanged();
        level.setChunkForced(21,5,true);
        level.getChunkAt(ORPHAN);
        for (int x=-6;x<=6;x++) for (int z=-6;z<=6;z++)
            place(level,ORPHAN.offset(x,-1,z),Blocks.STONE);
        level.setBlock(ORPHAN,frame.defaultBlockState().setValue(MachineFrame.BOUND,true),FormService.QUIET);
        var part=(FormedPartBlockEntity)level.getBlockEntity(ORPHAN);
        part.set(ORPHAN.above(5),frame.defaultBlockState(),null);
        part.rack().replace(S,FacadeItem.stack(Role.RECEIVER,PanelGrade.COBALT));
        part.setChanged();
        m.changed();
    }

    private static boolean pending(ServerLevel level) {
        var tag=PendingUnforms.get(level).save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
        return java.util.Arrays.equals(tag.getLongArray("cells"),
                new long[]{ORPHAN.asLong(),ORPHAN.above(5).asLong()});
    }

    private static void arm(GameTestHelper h,int time) {
        var level=h.getLevel();
        if (level.isLoaded(ORPHAN)) {
            h.assertTrue(time<350,"second region still loaded");
            h.runAfterDelay(2,()->arm(h,time+2));
            return;
        }
        PendingUnforms.get(level).defer(ORPHAN,ORPHAN.above(5));
        h.assertTrue(pending(level),"pending record absent");
        h.assertTrue(!level.isLoaded(ORPHAN),"defer reloaded the distant chunk");
        System.out.println("M3845-BOOT save OK");
        h.succeed();
    }

    private static void sample(GameTestHelper h,FormedMasterBlockEntity m,String phase,int t) {
        var level=h.getLevel();
        var cap=Capabilities.EnergyStorage.BLOCK;
        var first=level.getCapability(cap,A,S);
        var second=level.getCapability(cap,B,S);
        h.assertTrue(first!=null && second!=null && first.getEnergyStored()==second.getEnergyStored(),"split buffer");
        var stock=FormedStock.read(m.data(),"mill",12,level.registryAccess());
        int charge=first.getEnergyStored();
        h.assertTrue(charge==stock.count()*400 && stock.made()==6*(3-stock.count()),"failed conservation");
        System.out.println("M3845-RESTART "+phase+","+t+","+level.getGameTime()+","+C.asLong()+","
                +charge+","+stock.count()+","+stock.made()+","+new FormedHost(m).state().kind().name()+","
                +(MachineSettings.running(m)?1:0)+","+m.data().getLong("next"));
    }

    // Entities may have been added but not be visible in the ticking set yet.
    // Observe the actual spawn and verify its stored stack again after shutdown.
    private static int spawned;
    private static final java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> ON_DROP=e->{
        if (!e.loadedFromDisk() && e.getEntity() instanceof ItemEntity drop && drop.blockPosition().distSqr(ORPHAN)<=4
                && drop.getItem().is(FacadeItem.stack(Role.RECEIVER,PanelGrade.COBALT).getItem())) spawned+=drop.getItem().getCount();
    };

    @GameTest(template="empty",batch="handoff",timeoutTicks=420)
    public static void twoBoots(GameTestHelper h) {
        String phase=System.getProperty("exile.test.phase","");
        boolean write=phase.equals("save");
        h.assertTrue(write || phase.equals("resume"),"expected a dedicated restart run");
        var level=h.getLevel();
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(C)>1024 && h.absolutePos(BlockPos.ZERO).distSqr(ORPHAN)>1024,
                "fixture intersects test structure");
        if (!write) {
            h.assertTrue(!level.isLoaded(ORPHAN) && pending(level),"not pending before reload");
            spawned=0;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ON_DROP);
            level.setChunkForced(21,5,true);
            level.getChunkAt(ORPHAN);
        }
        level.setChunkForced(5,5,true);
        level.getChunkAt(C);
        if (write) build(h);
        h.assertTrue(level.getBlockEntity(C) instanceof FormedMasterBlockEntity,"saved chunk missing");
        var m=(FormedMasterBlockEntity)level.getBlockEntity(C);
        h.assertTrue(m.frameOffsets().size()==4 && !MachineSettings.running(m),"paused master lost");
        var loose=(FormedPartBlockEntity)level.getBlockEntity(STAGED);
        h.assertTrue(loose!=null && MachineFrame.staged(loose.getBlockState()) && loose.rack().role(S)==Role.INPUT
                && loose.rack().module(S).grade()==PanelGrade.BRONZE && level.getCapability(Capabilities.ItemHandler.BLOCK,STAGED,S)==null,"staging");
        h.assertTrue(((FormedPartBlockEntity)level.getBlockEntity(A)).rack().role(Direction.WEST)==Role.PANEL,
                "lost second face");
        var stock=FormedStock.read(m.data(),"mill",12,level.registryAccess());
        h.assertTrue(stock.count()==3 && stock.made()==0,"premature work or lost stock");
        sample(h,m,phase,0);
        int end=write?12:250;
        for (int i=1;i<=end;i++) {
            int t=i;
            h.runAfterDelay(t,()->{
                if (!write && t==15) {
                    h.assertTrue(!pending(level) && spawned==1,"refund lost or duplicated on load: "+spawned);
                    MachineSettings.set(m,MachineSettings.RUN,0);
                }
                sample(h,m,phase,t);
                if (t!=end) return;
                if (!write) {
                    var out=level.getCapability(Capabilities.ItemHandler.BLOCK,OUT,S);
                    h.assertTrue(out!=null && out.getStackInSlot(0).getCount()==18,"restarted production");
                    h.assertTrue(level.getBlockEntity(ORPHAN)==null && level.getBlockState(ORPHAN).is(block("steel_machine_frame")),
                            "deferred part still attached");
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(ON_DROP);
                    h.assertTrue(spawned==1,"refund duplicated after recovery");
                }
                level.setChunkForced(5,5,false);
                level.setChunkForced(21,5,false);
                if (write) {
                    h.runAfterDelay(3,()->arm(h,3));
                    return;
                }
                System.out.println("M3845-BOOT "+phase+" OK");
                h.succeed();
            });
        }
    }
}
