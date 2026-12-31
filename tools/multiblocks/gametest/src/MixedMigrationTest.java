package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rearth.oritech.block.entity.processing.PoweredFurnaceBlockEntity;
import rearth.oritech.init.BlockContent;

/** Isolated GameTest witness. The first JVM writes a deliberately mixed palette.
 * Each later JVM reads a byte-for-byte copy through the normal world loader. */
@GameTestHolder("exile_mixed")
@PrefixGameTestTemplate(false)
public final class MixedMigrationTest {
    private static final BlockPos A=new BlockPos(86,73,88), B=new BlockPos(91,73,88);
    private static final String LEGACY="oritech:legacy_controller_link";

    private static int index(BlockPos p) {
        // This fixture is entirely in chunk (5,5) and section 4.
        return (p.getY()-64)*256+(p.getZ()-80)*16+p.getX()-80;
    }

    private static void encode(ChunkDataEvent.Save event) {
        if (event.getChunk().getPos().x!=5 || event.getChunk().getPos().z!=5) return;
        var sections=event.getData().getList("sections",Tag.TAG_COMPOUND);
        for (int i=0;i<sections.size();i++) {
            var section=sections.getCompound(i);
            if (section.getByte("Y")!=4) continue;
            var states=section.getCompound("block_states");
            var palette=states.getList("palette",Tag.TAG_COMPOUND);
            if (palette.size()<17 || palette.size()>=32) return;
            var cells=new SimpleBitStorage(5,4096,states.getLongArray("data"));
            int used=cells.get(index(A.above()));
            if (used!=cells.get(index(B.above()))) return;
            var old=palette.getCompound(used).copy();
            var props=old.getCompound("Properties");
            if (!"true".equals(props.getString("core_used")) || !props.contains("port")) return;
            props.remove("port");
            int legacy=palette.size();
            palette.add(old);
            cells.set(index(A.above()),legacy);
            states.putLongArray("data",cells.getRaw());
            System.out.println("M3845-MIXED-WRITE bits=5 old="+legacy+" current="+used+
                    " local="+index(A.above())+","+index(B.above()));
        }
    }

    private static void build(GameTestHelper h) {
        var level=h.getLevel();
        // Cross the 4-bit palette boundary. Five-bit entries leave unused bits per word.
        Block[] samples={Blocks.STONE,Blocks.GRANITE,Blocks.DIORITE,Blocks.ANDESITE,
                Blocks.DEEPSLATE,Blocks.OAK_PLANKS,Blocks.BIRCH_PLANKS,Blocks.JUNGLE_PLANKS,
                Blocks.RED_WOOL,Blocks.WHITE_WOOL,Blocks.GREEN_WOOL,Blocks.BLUE_WOOL,
                Blocks.BLACK_WOOL,Blocks.GLASS,Blocks.BRICKS,Blocks.PRISMARINE};
        for (int i=0;i<samples.length;i++)
            level.setBlockAndUpdate(new BlockPos(80+i,68,81),samples[i].defaultBlockState());
        for (var pos:new BlockPos[]{A,B}) {
            h.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir(),"fixture occupied");
            level.setBlockAndUpdate(pos,BlockContent.POWERED_FURNACE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(pos.above(),BlockContent.MACHINE_CORE_2.defaultBlockState());
            var furnace=(PoweredFurnaceBlockEntity)level.getBlockEntity(pos);
            h.assertTrue(furnace.initMultiblock(level.getBlockState(pos)),"formation");
            furnace.inventory.setItem(1,new ItemStack(Items.IRON_INGOT,pos.equals(A)?3:7));
            furnace.getEnergyStorage().insertIgnoringLimit(pos.equals(A)?1701:3019,false);
            furnace.setChanged();
        }
        NeoForge.EVENT_BUS.addListener(MixedMigrationTest::encode);
    }

    private static void inspect(GameTestHelper h,BlockPos pos,boolean legacy,int expected) {
        var level=h.getLevel();
        var furnace=(PoweredFurnaceBlockEntity)level.getBlockEntity(pos);
        var core=pos.above();
        h.assertTrue(furnace!=null && furnace.getConnectedCores().contains(core)
                && furnace.getCoreQuality()==2,"lost controller "+pos);
        var item=furnace.inventory.getItem(1);
        h.assertTrue(item.is(Items.IRON_INGOT) && item.getCount()==(pos.equals(A)?3:7),"stock moved "+pos);
        h.assertTrue(furnace.getEnergyStorage().getAmount()==expected,"energy moved "+pos);
        var be=level.getBlockEntity(core);
        h.assertTrue(be!=null && be.saveWithoutMetadata(level.registryAccess()).getBoolean(LEGACY)==legacy,
                "wrong migration marker "+pos);
        for (var side:Direction.values()) {
            var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,core,side);
            var slots=level.getCapability(Capabilities.ItemHandler.BLOCK,core,side);
            if (legacy) h.assertTrue(power!=null && slots!=null && power.receiveEnergy(1,true)==1
                    && slots.extractItem(1,64,true).getCount()==3,"unusable legacy port "+side);
            else h.assertTrue(power==null && slots==null,"plain core granted access "+side);
        }
        System.out.println("M3845-MIXED-CORE "+pos.getX()+","+legacy+","+expected+","+item.getCount()+",6");
    }

    @GameTest(template="empty",batch="mixed_disk",timeoutTicks=200)
    public static void sameSection(GameTestHelper h) {
        var phase=System.getProperty("exile.test.phase","");
        boolean write=phase.equals("write"),first=phase.equals("first");
        h.assertTrue(write || first || phase.equals("second"),"missing phase");
        var level=h.getLevel();
        var anchor=h.absolutePos(BlockPos.ZERO);
        h.assertTrue(anchor.distSqr(A)>1024 && h.absolutePos(A.subtract(anchor)).equals(A),"test overlap");
        Arena.forceLoad(h,A.subtract(anchor),B.subtract(anchor));
        if (write) build(h);
        h.runAfterDelay(32,()->{
            inspect(h,A,!write,phase.equals("second")?1702:1701);
            inspect(h,B,false,3019);
            var at=A.above();
            if (first) {
                var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,at,Direction.NORTH);
                h.assertTrue(power!=null && power.receiveEnergy(1,false)==1,"real increment");
                level.getBlockEntity(at).setChanged();
                level.getBlockEntity(A).setChanged();
            } else if (!write) {
                var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,at,Direction.NORTH);
                var wrench=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.parse("oritech:wrench"));
                var actor=h.makeMockPlayer(GameType.SURVIVAL);
                var stack=new ItemStack(wrench);
                actor.setItemInHand(InteractionHand.MAIN_HAND,stack);
                level.getBlockState(at).useItemOn(stack,level,actor,InteractionHand.MAIN_HAND,
                        new BlockHitResult(at.getCenter(),Direction.UP,at,false));
                h.assertTrue(power.receiveEnergy(1,true)==0 && level.getCapability(
                        Capabilities.EnergyStorage.BLOCK,at,Direction.NORTH)==null,"wrench retained old service");
                System.out.println("M3845-MIXED-DETACH OK");
            }
            level.setChunkForced(5,5,false);
            System.out.println("M3845-MIXED "+phase+" OK");
            h.succeed();
        });
    }
}
