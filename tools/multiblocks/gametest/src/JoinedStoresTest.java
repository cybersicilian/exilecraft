package com.cybersicilian.exile_core.multiblock.form;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Form around a live, already connected single store. Neighboring block
 * placements, direct transport, and existing Create caches must agree. */
@GameTestHolder("exile_drawing")
@PrefixGameTestTemplate(false)
public final class JoinedStoresTest {
    @GameTest(template="empty",batch="drawing_16",timeoutTicks=300)
    public static void preserveBoundaries(GameTestHelper h) {
        var level=h.getLevel();
        var rig=new AtlasFixture(level);
        var base=h.absolutePos(new BlockPos(3,4,4));
        rig.prepare(ResourceLocation.parse("exile_core:biogas_digester"),1,base);
        var feed=rig.preparedPart("hatch");
        var tank=rig.preparedPart("dome");
        var side=feed.north();
        var attachment=feed.above();
        var upper=tank.above();
        var items=Capabilities.ItemHandler.BLOCK;
        try {
            level.setBlock(feed,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.EAST),FormService.QUIET);
            h.assertTrue(partner(level,side)!=ChestType.SINGLE,"control placement cannot form a double chest");
            var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:andesite_funnel"));
            level.setBlock(attachment,block.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.UP),FormService.QUIET);
            var funnel=(FunnelBlockEntity)level.getBlockEntity(attachment);
            var cache=funnel.getBehaviour(InvManipulationBehaviour.TYPE);
            cache.findNewCapability();
            var seed=new ItemStack(Items.WHEAT_SEEDS,2);
            h.assertTrue(cache.hasInventory() && cache.insert(seed.copy()).isEmpty()
                    && cache.getInventory().getStackInSlot(0).getCount()==2,"unclaimed funnel");
            rig.form(h.makeMockPlayer(GameType.SURVIVAL));
            var m=rig.machine();
            h.assertTrue(KeptStores.claimed(level,feed) && KeptStores.claimed(level,tank),"missing claims");
            h.assertTrue(!cache.hasInventory() && cache.extract().isEmpty() && cache.insert(seed.copy()).getCount()==2,
                    "already attached funnel kept its target");
            cache.tick();
            h.assertTrue(!cache.hasInventory() && level.getCapability(items,feed,Direction.UP)==null,"live funnel bypass");
            h.assertTrue(partner(level,side)==ChestType.SINGLE,"claimed chest linked to new half");
            var input=MachineAccess.handler(m,FrameSocket.Role.INPUT,items);
            h.assertTrue(input.insertItem(0,seed.copy(),true).getCount()==1 && input.insertItem(0,seed.copy(),false).getCount()==1,
                    "one paid transfer through the one-item entry");
            var inside=KeptStores.access(m,items,feed);
            h.assertTrue(inside!=null && inside.getStackInSlot(0).getCount()==3,"single owned payment");
            level.setBlock(upper,level.getBlockState(tank).getBlock().defaultBlockState(),FormService.QUIET);
            var top=(FluidTankBlockEntity)level.getBlockEntity(upper);
            var dome=(FluidTankBlockEntity)level.getBlockEntity(tank);
            ConnectivityHandler.formMulti(top);
            h.assertTrue(separate(dome,top),"claimed tank joined from neighbor");
            ConnectivityHandler.formMulti(dome);
            h.assertTrue(separate(dome,top),"claimed tank joined from controller");
            AtlasConnections.verify(m,1,0);
            rig.disassemble();
            h.assertTrue(!KeptStores.claimed(level,feed) && !KeptStores.claimed(level,tank),"claims survived unformation");
            cache.tick();
            h.assertTrue(cache.hasInventory() && cache.getInventory().getStackInSlot(0).getCount()==3,
                    "funnel did not recover");
            h.assertTrue(partner(level,side)!=ChestType.SINGLE,"chest did not recover");
            ConnectivityHandler.formMulti(dome);
            h.assertTrue(dome.getHeight()==2 && !top.isController(),"tanks did not recover");
            System.out.println("M3845-DRAWING preserveBoundaries");
        } finally {
            for (var p:new BlockPos[]{attachment,upper}) level.setBlock(p,Blocks.AIR.defaultBlockState(),FormService.QUIET);
            rig.clear(true);
        }
        h.succeed();
    }

    private static boolean separate(FluidTankBlockEntity a, FluidTankBlockEntity b) {
        return a.isController() && b.isController() && a.getHeight()==1 && b.getHeight()==1;
    }

    private static ChestType partner(ServerLevel level,BlockPos at) {
        var place=new DirectionalPlaceContext(level,at,Direction.WEST,new ItemStack(Items.CHEST),Direction.UP);
        return Blocks.CHEST.getStateForPlacement(place).getValue(ChestBlock.TYPE);
    }
}
