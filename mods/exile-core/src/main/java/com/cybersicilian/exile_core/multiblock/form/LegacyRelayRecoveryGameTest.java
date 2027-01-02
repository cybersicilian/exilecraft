package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A saved pre-rack relay remains paid until recovered, including on later frame grades. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LegacyRelayRecoveryGameTest {
    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="saved_sockets")
    public static void relayRecoveryDoesNotRespawn(GameTestHelper h) {
        var world=h.getLevel();
        var registries=world.registryAccess();
        for (int i=0;i<MachineFrame.GRADES.length;i++) {
            var pos=h.absolutePos(new BlockPos(i+1,1,1));
            var original=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(
                    "exile_core:"+MachineFrame.GRADES[i]+"_machine_frame")).defaultBlockState();
            var state=FormRegistry.SOCKET.get().defaultBlockState()
                    .setValue(FrameSocket.ROLE,FrameSocket.Role.RELAY)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH);
            world.setBlock(pos,state,Block.UPDATE_CLIENTS);
            var part=(FormedPartBlockEntity)world.getBlockEntity(pos);
            part.set(pos.above(),original,null);
            var rack=FaceRack.read(part,new CompoundTag(),registries);
            h.assertTrue(rack.role(Direction.NORTH)==FrameSocket.Role.RELAY
                    && rack.paidBeforeChange(Direction.NORTH,FrameSocket.Role.RELAY),"relay not retained");
            var saved=new CompoundTag();
            rack.write(saved,registries,false);
            rack=FaceRack.read(part,saved,registries);
            var returned=FacadeItem.recovered(rack.item(Direction.NORTH));
            h.assertTrue(returned.is(FacadeItem.stack(FrameSocket.Role.PANEL,PanelGrade.BRASS).getItem())
                    && returned.getCount()==1,"relay conversion changed");
            rack.replace(Direction.NORTH,ItemStack.EMPTY);
            var stripped=new CompoundTag();
            rack.write(stripped,registries,false);
            rack=FaceRack.read(part,stripped,registries);
            h.assertTrue(rack.item(Direction.NORTH).isEmpty()
                    && !rack.paidBeforeChange(Direction.NORTH,FrameSocket.Role.RELAY),"relay respawned");
        }
        h.succeed();
    }
}
